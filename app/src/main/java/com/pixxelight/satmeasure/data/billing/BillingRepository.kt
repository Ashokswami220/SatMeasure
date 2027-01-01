package com.pixxelight.satmeasure.data.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.pixxelight.satmeasure.BuildConfig
import com.pixxelight.satmeasure.data.auth.AuthRepository
import com.pixxelight.satmeasure.data.auth.firestoreUserKey
import com.pixxelight.satmeasure.domain.model.SubscriptionPlan
import com.pixxelight.satmeasure.ui.paywall.PaywallPlanOption
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PackageType
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.getCustomerInfoWith
import com.revenuecat.purchases.getOfferingsWith
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import com.revenuecat.purchases.logInWith
import com.revenuecat.purchases.logOutWith
import com.revenuecat.purchases.purchaseWith
import com.revenuecat.purchases.restorePurchasesWith
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

data class BillingEntitlementState(
    val isProActive: Boolean = false,
    val plan: SubscriptionPlan = SubscriptionPlan.FREE,
    val expiresAtMillis: Long? = null,
    val activeProductId: String? = null,
    val willRenew: Boolean = false,
    val managementUrl: String? = null,
    val hasLoaded: Boolean = false
)

data class PlanDiscountFlags(
    val monthly: Boolean = false,
    val yearly: Boolean = false,
    val lifetime: Boolean = false
) {
    val anyActive: Boolean
        get() = monthly || yearly || lifetime

    fun isDiscounted(plan: PaywallPlanOption): Boolean = when (plan) {
        PaywallPlanOption.MONTHLY -> monthly
        PaywallPlanOption.YEARLY -> yearly
        PaywallPlanOption.LIFETIME -> lifetime
    }
}

data class BillingOfferingsState(
    val isLoading: Boolean = false,
    val yearlyPackage: Package? = null,
    val monthlyPackage: Package? = null,
    val lifetimePackage: Package? = null,
    val regularYearlyPrice: String? = null,
    val regularMonthlyPrice: String? = null,
    val regularLifetimePrice: String? = null,
    val errorMessage: String? = null
) {
    val hasAnyPackage: Boolean
        get() = yearlyPackage != null || monthlyPackage != null || lifetimePackage != null
}

sealed class BillingActionResult {
    data class Success(val isProActive: Boolean) : BillingActionResult()
    object Cancelled : BillingActionResult()
    data class Error(val message: String) : BillingActionResult()
}

/**
 * Wraps the RevenueCat Android SDK on top of Google Play Billing.
 * Keeps RevenueCat's `appUserID` synced with the signed-in user's readable Firestore key
 * (`email.lowercase()`) so the server-side RevenueCat webhook updates `users/{email}` directly.
 */
@Singleton
class BillingRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val authRepository: AuthRepository
) {
    companion object {
        private const val TAG = "BillingRepository"
        const val ENTITLEMENT_PRO = "pro"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isConfigured = AtomicBoolean(false)

    private val _billingEntitlement = MutableStateFlow(BillingEntitlementState())
    val billingEntitlement: StateFlow<BillingEntitlementState> = _billingEntitlement.asStateFlow()

    private val _offerings = MutableStateFlow(BillingOfferingsState())
    val offerings: StateFlow<BillingOfferingsState> = _offerings.asStateFlow()

    private val customerInfoListener = UpdatedCustomerInfoListener { customerInfo ->
        updateEntitlementFromCustomerInfo(customerInfo)
    }

    fun initialize() {
        val apiKey = BuildConfig.REVENUECAT_API_KEY
        if (apiKey.isBlank()) {
            Log.w(TAG, "REVENUECAT_API_KEY is blank; skipping Purchases.configure")
            return
        }
        if (!isConfigured.compareAndSet(false, true)) return

        try {
            Purchases.logLevel = if (BuildConfig.DEBUG) LogLevel.DEBUG else LogLevel.WARN
            val initialUserKey = authRepository.currentFirestoreUserKey
            val configBuilder = PurchasesConfiguration.Builder(context, apiKey)
            if (!initialUserKey.isNullOrBlank()) {
                configBuilder.appUserID(initialUserKey)
            }
            Purchases.configure(configBuilder.build())
            Purchases.sharedInstance.updatedCustomerInfoListener = customerInfoListener

            observeAuthAndSyncUser()
            refreshOfferings()
            syncCustomerInfo()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to configure RevenueCat: ${e.message}", e)
            isConfigured.set(false)
        }
    }

    private fun observeAuthAndSyncUser() {
        scope.launch {
            authRepository.currentUserFlow.collectLatest { user ->
                if (!isConfigured.get()) return@collectLatest
                if (user != null) {
                    val userKey = user.firestoreUserKey()
                    loginToRevenueCat(
                        userKey = userKey,
                        email = user.email,
                        displayName = user.displayName,
                        firebaseUid = user.uid
                    )
                } else {
                    _billingEntitlement.value = BillingEntitlementState()
                    logoutFromRevenueCatIfNeeded()
                }
            }
        }
    }

    suspend fun ensureUserSynced(): Boolean {
        if (!isConfigured.get()) initialize()
        if (!isConfigured.get()) return false
        val user = authRepository.currentUser ?: return false
        return loginToRevenueCat(
            userKey = user.firestoreUserKey(),
            email = user.email,
            displayName = user.displayName,
            firebaseUid = user.uid
        )
    }

    private suspend fun loginToRevenueCat(
        userKey: String,
        email: String?,
        displayName: String?,
        firebaseUid: String
    ): Boolean = suspendCancellableCoroutine { cont ->
        try {
            Purchases.sharedInstance.logInWith(
                appUserID = userKey,
                onError = { error ->
                    Log.w(TAG, "RevenueCat logIn failed: ${error.message}")
                    _billingEntitlement.value = _billingEntitlement.value.copy(hasLoaded = true)
                    if (cont.isActive) cont.resume(false)
                },
                onSuccess = { customerInfo, _ ->
                    email?.takeIf { it.isNotBlank() }?.let { Purchases.sharedInstance.setEmail(it) }
                    displayName?.takeIf { it.isNotBlank() }?.let {
                        Purchases.sharedInstance.setDisplayName(it)
                    }
                    Purchases.sharedInstance.setAttributes(
                        mapOf("firebase_uid" to firebaseUid)
                    )
                    updateEntitlementFromCustomerInfo(customerInfo)
                    if (cont.isActive) cont.resume(true)
                }
            )
        } catch (e: Exception) {
            Log.w(TAG, "RevenueCat logIn exception: ${e.message}")
            if (cont.isActive) cont.resume(false)
        }
    }

    private fun logoutFromRevenueCatIfNeeded() {
        try {
            if (!Purchases.sharedInstance.isAnonymous) {
                Purchases.sharedInstance.logOutWith(
                    onError = { err -> Log.w(TAG, "RevenueCat logOut error: ${err.message}") },
                    onSuccess = { _ -> _billingEntitlement.value = BillingEntitlementState() }
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "RevenueCat logOut exception: ${e.message}")
        }
    }

    fun syncCustomerInfo() {
        if (!isConfigured.get()) return
        try {
            Purchases.sharedInstance.getCustomerInfoWith(
                onError = { err ->
                    Log.w(TAG, "getCustomerInfo error: ${err.message}")
                    _billingEntitlement.value = _billingEntitlement.value.copy(hasLoaded = true)
                },
                onSuccess = { info -> updateEntitlementFromCustomerInfo(info) }
            )
        } catch (e: Exception) {
            Log.w(TAG, "getCustomerInfo exception: ${e.message}")
            _billingEntitlement.value = _billingEntitlement.value.copy(hasLoaded = true)
        }
    }

    @Volatile
    private var activeDiscountFlags: PlanDiscountFlags = PlanDiscountFlags()

    @Volatile
    private var activePreferredOfferingId: String? = null

    fun refreshOfferings(
        discountFlags: PlanDiscountFlags = activeDiscountFlags,
        preferredOfferingId: String? = activePreferredOfferingId
    ) {
        activeDiscountFlags = discountFlags
        activePreferredOfferingId = preferredOfferingId?.trim()?.takeIf { it.isNotEmpty() }
        if (!isConfigured.get()) initialize()
        if (!isConfigured.get()) return

        _offerings.value = _offerings.value.copy(isLoading = true, errorMessage = null)
        try {
            Purchases.sharedInstance.getOfferingsWith(
                onError = { error ->
                    Log.w(TAG, "getOfferings error: ${error.message}")
                    _offerings.value = _offerings.value.copy(
                        isLoading = false,
                        errorMessage = error.message
                    )
                },
                onSuccess = { offerings ->
                    _offerings.value = mapOfferings(
                        offerings = offerings,
                        discountFlags = activeDiscountFlags,
                        preferredOfferingId = activePreferredOfferingId
                    )
                }
            )
        } catch (e: Exception) {
            Log.w(TAG, "getOfferings exception: ${e.message}")
            _offerings.value = _offerings.value.copy(
                isLoading = false,
                errorMessage = e.localizedMessage
            )
        }
    }

    suspend fun purchase(
        activity: Activity,
        planOption: PaywallPlanOption,
        discountFlags: PlanDiscountFlags = activeDiscountFlags,
        preferredOfferingId: String? = activePreferredOfferingId
    ): BillingActionResult {
        val targetOffering = preferredOfferingId?.trim()?.takeIf { it.isNotEmpty() }
        val configChanged =
            discountFlags != activeDiscountFlags || targetOffering != activePreferredOfferingId
        activeDiscountFlags = discountFlags
        activePreferredOfferingId = targetOffering
        if (!isConfigured.get()) initialize()
        if (!isConfigured.get()) {
            return BillingActionResult.Error("Billing is not configured yet.")
        }

        // Ensure RevenueCat has the current Google account attached before starting checkout
        ensureUserSynced()

        // Ensure offerings are loaded & reflect the latest per-plan discount flags
        var pkg = if (configChanged) null else findPackage(planOption)
        if (pkg == null) {
            val loaded = fetchOfferingsSync()
            if (loaded != null) {
                _offerings.value = mapOfferings(
                    offerings = loaded,
                    discountFlags = activeDiscountFlags,
                    preferredOfferingId = activePreferredOfferingId
                )
                pkg = findPackage(planOption)
            }
        }

        if (pkg == null) {
            return BillingActionResult.Error(
                "Plans are not yet available in store. Please try again shortly."
            )
        }

        return suspendCancellableCoroutine { cont ->
            try {
                val params = PurchaseParams.Builder(activity, pkg).build()
                Purchases.sharedInstance.purchaseWith(
                    purchaseParams = params,
                    onError = { error, userCancelled ->
                        if (cont.isActive) {
                            if (userCancelled) {
                                cont.resume(BillingActionResult.Cancelled)
                            } else {
                                cont.resume(BillingActionResult.Error(error.message))
                            }
                        }
                    },
                    onSuccess = { _, customerInfo ->
                        val active = updateEntitlementFromCustomerInfo(customerInfo)
                        if (cont.isActive) {
                            cont.resume(BillingActionResult.Success(active))
                        }
                    }
                )
            } catch (e: Exception) {
                if (cont.isActive) {
                    cont.resume(BillingActionResult.Error(e.localizedMessage ?: "Purchase failed"))
                }
            }
        }
    }

    suspend fun restorePurchases(): BillingActionResult {
        if (!isConfigured.get()) initialize()
        if (!isConfigured.get()) {
            return BillingActionResult.Error("Billing is not configured yet.")
        }
        ensureUserSynced()

        return suspendCancellableCoroutine { cont ->
            try {
                Purchases.sharedInstance.restorePurchasesWith(
                    onError = { error ->
                        if (cont.isActive) {
                            cont.resume(BillingActionResult.Error(error.message))
                        }
                    },
                    onSuccess = { customerInfo ->
                        val active = updateEntitlementFromCustomerInfo(customerInfo)
                        if (cont.isActive) {
                            cont.resume(BillingActionResult.Success(active))
                        }
                    }
                )
            } catch (e: Exception) {
                if (cont.isActive) {
                    cont.resume(BillingActionResult.Error(e.localizedMessage ?: "Restore failed"))
                }
            }
        }
    }

    private suspend fun fetchOfferingsSync(): Offerings? = suspendCancellableCoroutine { cont ->
        try {
            Purchases.sharedInstance.getOfferingsWith(
                onError = { if (cont.isActive) cont.resume(null) },
                onSuccess = { offerings -> if (cont.isActive) cont.resume(offerings) }
            )
        } catch (_: Exception) {
            if (cont.isActive) cont.resume(null)
        }
    }

    private fun findPackage(planOption: PaywallPlanOption): Package? {
        val current = _offerings.value
        return when (planOption) {
            PaywallPlanOption.YEARLY -> current.yearlyPackage
            PaywallPlanOption.MONTHLY -> current.monthlyPackage
            PaywallPlanOption.LIFETIME -> current.lifetimePackage
        }
    }

    private fun extractPackages(offering: Offering?): Triple<Package?, Package?, Package?> {
        val packages = offering?.availablePackages.orEmpty()

        val yearly = offering?.annual
            ?: packages.firstOrNull { it.packageType == PackageType.ANNUAL }
            ?: packages.firstOrNull {
                val id = it.product.id.lowercase()
                id.contains("year") || id.contains("annual")
            }

        val monthly = offering?.monthly
            ?: packages.firstOrNull { it.packageType == PackageType.MONTHLY }
            ?: packages.firstOrNull { it.product.id.lowercase().contains("month") }

        val lifetime = offering?.lifetime
            ?: packages.firstOrNull { it.packageType == PackageType.LIFETIME }
            ?: packages.firstOrNull { it.product.id.lowercase().contains("lifetime") }

        return Triple(yearly, monthly, lifetime)
    }

    /**
     * Resolves each plan's Play Store package independently so ANY combination of discounted
     * plans (Monthly, Yearly, Lifetime — 0, 1, 2, or all 3) uses the exact matching RevenueCat
     * offering (`auto_discount_monthly`, `auto_discount_yearly`, `auto_discount_lifetime`) while
     * non-discounted plans always stay on the regular `default` offering.
     */
    private fun mapOfferings(
        offerings: Offerings,
        discountFlags: PlanDiscountFlags = PlanDiscountFlags(),
        preferredOfferingId: String? = null
    ): BillingOfferingsState {
        val regularOffering = offerings.current
            ?: offerings.all["default"]
            ?: offerings.all.values.firstOrNull()
        val (regYearly, regMonthly, regLifetime) = extractPackages(regularOffering)

        val preferredOffering = preferredOfferingId
            ?.takeIf { it.isNotBlank() }
            ?.let { id -> offerings.all[id] }

        val monthlyPkg = if (discountFlags.monthly) {
            extractPackages(offerings.all["auto_discount_monthly"]).second
                ?: extractPackages(preferredOffering).second
                ?: regMonthly
        } else {
            regMonthly
        }

        val yearlyPkg = if (discountFlags.yearly) {
            extractPackages(offerings.all["auto_discount_yearly"]).first
                ?: extractPackages(preferredOffering).first
                ?: regYearly
        } else {
            regYearly
        }

        val lifetimePkg = if (discountFlags.lifetime) {
            extractPackages(offerings.all["auto_discount_lifetime"]).third
                ?: extractPackages(preferredOffering).third
                ?: regLifetime
        } else {
            regLifetime
        }

        return BillingOfferingsState(
            isLoading = false,
            yearlyPackage = yearlyPkg,
            monthlyPackage = monthlyPkg,
            lifetimePackage = lifetimePkg,
            regularYearlyPrice = regYearly?.product?.price?.formatted,
            regularMonthlyPrice = regMonthly?.product?.price?.formatted,
            regularLifetimePrice = regLifetime?.product?.price?.formatted,
            errorMessage = null
        )
    }

    private fun updateEntitlementFromCustomerInfo(customerInfo: CustomerInfo): Boolean {
        val proEntitlement = customerInfo.entitlements[ENTITLEMENT_PRO]
            ?: customerInfo.entitlements.active.values.firstOrNull()

        val isActive = proEntitlement?.isActive == true
        val productId = proEntitlement?.productIdentifier
        val expiresAtMillis = proEntitlement?.expirationDate?.time
        val willRenew = proEntitlement?.willRenew == true
        val managementUrl = customerInfo.managementURL?.toString()

        val plan = when {
            !isActive -> SubscriptionPlan.FREE
            expiresAtMillis == null || productId?.contains("lifetime", ignoreCase = true) == true ->
                SubscriptionPlan.LIFETIME

            else -> SubscriptionPlan.PRO
        }

        _billingEntitlement.value = BillingEntitlementState(
            isProActive = isActive,
            plan = plan,
            expiresAtMillis = expiresAtMillis,
            activeProductId = productId,
            willRenew = willRenew,
            managementUrl = managementUrl,
            hasLoaded = true
        )
        return isActive
    }
}
