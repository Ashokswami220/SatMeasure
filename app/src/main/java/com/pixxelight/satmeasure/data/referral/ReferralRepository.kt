package com.pixxelight.satmeasure.data.referral

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.messaging.FirebaseMessaging
import com.pixxelight.satmeasure.data.auth.AuthRepository
import com.pixxelight.satmeasure.data.auth.firestoreUserKey
import com.pixxelight.satmeasure.domain.referral.CoinLedgerEntry
import com.pixxelight.satmeasure.domain.referral.CoinWalletSummary
import com.pixxelight.satmeasure.domain.referral.PayoutRequestItem
import com.pixxelight.satmeasure.domain.referral.ProCatalogOption
import com.pixxelight.satmeasure.domain.referral.ReferralConfig
import com.pixxelight.satmeasure.domain.referral.ReferralItem
import com.pixxelight.satmeasure.domain.referral.ReferralProfileInfo
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

data class ClaimReferralResult(
    val success: Boolean,
    val status: String = "",
    val rejectionReason: String = "",
    val message: String = ""
)

data class RedeemProResult(
    val success: Boolean,
    val label: String = "",
    val daysGranted: Int = 0,
    val coinsSpent: Int = 0,
    val newBalance: Int = 0
)

data class WithdrawalSubmitResult(
    val success: Boolean,
    val requestId: String = "",
    val coins: Int = 0,
    val rupees: Int = 0
)

@Singleton
class ReferralRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val functions: FirebaseFunctions,
    private val authRepository: AuthRepository,
    private val installReferrerCapture: InstallReferrerCapture
) {
    companion object {
        private const val TAG = "ReferralRepository"
    }

    fun observeReferralConfig(): Flow<ReferralConfig> = callbackFlow {
        trySend(ReferralConfig())
        val reg = firestore.collection("appConfig").document("referral")
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                runCatching { parseConfig(snap) }
                    .onSuccess { trySend(it) }
                    .onFailure { Log.w(TAG, "Config parse failed: ${it.message}") }
            }
        awaitClose { reg.remove() }
    }

    fun observeWallet(userKey: String): Flow<CoinWalletSummary> = callbackFlow {
        trySend(CoinWalletSummary())
        val reg = firestore.collection("users").document(userKey)
            .collection("wallet").document("summary")
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null || !snap.exists()) return@addSnapshotListener
                trySend(
                    CoinWalletSummary(
                        balance = (snap.get("balance") as? Number)?.toInt() ?: 0,
                        held = (snap.get("held") as? Number)?.toInt() ?: 0,
                        pendingCoins = (snap.get("pendingCoins") as? Number)?.toInt() ?: 0,
                        lifetimeEarned = (snap.get("lifetimeEarned") as? Number)?.toInt() ?: 0,
                        lifetimeRedeemedPro = (snap.get("lifetimeRedeemedPro") as? Number)?.toInt() ?: 0,
                        lifetimeWithdrawnCoins = (snap.get("lifetimeWithdrawnCoins") as? Number)?.toInt() ?: 0,
                        lifetimeWithdrawnRupees = (snap.get("lifetimeWithdrawnRupees") as? Number)?.toInt() ?: 0,
                        referralCount = (snap.get("referralCount") as? Number)?.toInt() ?: 0,
                        pendingReferralCount = (snap.get("pendingReferralCount") as? Number)?.toInt() ?: 0
                    )
                )
            }
        awaitClose { reg.remove() }
    }

    fun observeLedger(userKey: String): Flow<List<CoinLedgerEntry>> = callbackFlow {
        trySend(emptyList())
        val reg = firestore.collection("users").document(userKey)
            .collection("coinLedger")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                val items = snap.documents.map { d ->
                    CoinLedgerEntry(
                        id = d.id,
                        type = d.getString("type").orEmpty(),
                        amount = (d.get("amount") as? Number)?.toInt() ?: 0,
                        balanceAfter = (d.get("balanceAfter") as? Number)?.toInt() ?: 0,
                        reason = d.getString("reason").orEmpty(),
                        refId = d.getString("refId").orEmpty(),
                        createdAtMillis = toMillis(d.get("createdAt")) ?: 0L
                    )
                }
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    fun observeOutgoingReferrals(userKey: String): Flow<List<ReferralItem>> = callbackFlow {
        trySend(emptyList())
        val reg = firestore.collection("referrals")
            .whereEqualTo("referrerKey", userKey)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                trySend(snap.documents.map { parseReferral(it) })
            }
        awaitClose { reg.remove() }
    }

    fun observeOwnReferralRecord(userKey: String): Flow<ReferralItem?> = callbackFlow {
        trySend(null)
        val reg = firestore.collection("referrals").document(userKey)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                trySend(if (snap.exists()) parseReferral(snap) else null)
            }
        awaitClose { reg.remove() }
    }

    fun observePayoutRequests(userKey: String): Flow<List<PayoutRequestItem>> = callbackFlow {
        trySend(emptyList())
        val reg = firestore.collection("payoutRequests")
            .whereEqualTo("userKey", userKey)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(30)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                val list = snap.documents.map { d ->
                    PayoutRequestItem(
                        id = d.id,
                        coins = (d.get("coins") as? Number)?.toInt() ?: 0,
                        rupees = (d.get("rupees") as? Number)?.toInt() ?: 0,
                        method = d.getString("method").orEmpty().ifBlank { "UPI" },
                        upiId = d.getString("upiId").orEmpty(),
                        bankAccountName = d.getString("bankAccountName").orEmpty(),
                        bankAccountNumber = d.getString("bankAccountNumber").orEmpty(),
                        bankIfsc = d.getString("bankIfsc").orEmpty(),
                        status = d.getString("status").orEmpty().ifBlank { "REQUESTED" },
                        utr = d.getString("utr").orEmpty(),
                        adminNote = d.getString("adminNote").orEmpty(),
                        createdAtMillis = toMillis(d.get("createdAt")) ?: 0L,
                        resolvedAtMillis = toMillis(d.get("resolvedAt"))
                    )
                }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun getOrCreateProfile(): Result<ReferralProfileInfo> {
        return try {
            val payload = mapOf(
                "deviceHash" to installReferrerCapture.computeDeviceHash(),
                "clientCountry" to installReferrerCapture.fallbackLocaleCountry()
            )
            val result = functions
                .getHttpsCallable("getOrCreateReferralProfile")
                .call(payload)
                .await()
            @Suppress("UNCHECKED_CAST")
            val data = result.getData() as? Map<String, Any?> ?: emptyMap()
            syncFcmTokenQuietly()
            Result.success(
                ReferralProfileInfo(
                    userKey = data["userKey"] as? String ?: "",
                    referralCode = data["referralCode"] as? String ?: "",
                    shareUrl = data["shareUrl"] as? String ?: "",
                    referredByCode = data["referredByCode"] as? String ?: "",
                    hasReferralRecord = data["hasReferralRecord"] as? Boolean ?: false,
                    ownReferralStatus = data["ownReferralStatus"] as? String ?: "",
                    country = (data["country"] as? String).orEmpty()
                        .ifBlank { installReferrerCapture.fallbackLocaleCountry() }
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun claimReferralCode(
        code: String,
        source: String = "MANUAL_CODE",
        linkOpenedAtMillis: Long? = null,
        installedAtMillis: Long? = null
    ): Result<ClaimReferralResult> {
        return try {
            val payload = hashMapOf<String, Any>(
                "code" to code.trim(),
                "source" to source,
                "deviceHash" to installReferrerCapture.computeDeviceHash(),
                "playIntegrityStatus" to "DEVICE_HASH_VERIFIED",
                "clientCountry" to installReferrerCapture.fallbackLocaleCountry()
            )
            if (linkOpenedAtMillis != null && linkOpenedAtMillis > 0L) {
                payload["linkOpenedAtMs"] = linkOpenedAtMillis
            }
            if (installedAtMillis != null && installedAtMillis > 0L) {
                payload["installedAtMs"] = installedAtMillis
            }

            val result = functions
                .getHttpsCallable("claimReferral")
                .call(payload)
                .await()
            @Suppress("UNCHECKED_CAST")
            val data = result.getData() as? Map<String, Any?> ?: emptyMap()
            val success = data["success"] as? Boolean ?: false
            val status = data["status"] as? String ?: ""
            val rejectionReason = data["rejectionReason"] as? String ?: ""
            val message = data["message"] as? String ?: ""

            if (success || status == "REJECTED" || (data["alreadyClaimed"] as? Boolean == true)) {
                installReferrerCapture.clearPendingAttribution(markClaimed = true)
            }

            Result.success(
                ClaimReferralResult(
                    success = success,
                    status = status,
                    rejectionReason = rejectionReason,
                    message = message
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Automatically claims any captured Play Install Referrer or `/r/CODE` deep-link code
     * once the user is signed in with Google.
     */
    suspend fun tryAutoClaimPendingIfSignedIn(): ClaimReferralResult? {
        if (authRepository.currentUser == null) return null
        val pending = installReferrerCapture.getPendingAttribution() ?: return null
        return claimReferralCode(
            code = pending.code,
            source = pending.source,
            linkOpenedAtMillis = pending.linkOpenedAtMillis,
            installedAtMillis = pending.installedAtMillis
        ).getOrNull()
    }

    suspend fun redeemCoinsForPro(itemId: String): Result<RedeemProResult> {
        return try {
            val result = functions
                .getHttpsCallable("redeemCoinsForPro")
                .call(mapOf("itemId" to itemId))
                .await()
            @Suppress("UNCHECKED_CAST")
            val data = result.getData() as? Map<String, Any?> ?: emptyMap()
            Result.success(
                RedeemProResult(
                    success = data["success"] as? Boolean ?: true,
                    label = data["label"] as? String ?: "",
                    daysGranted = (data["daysGranted"] as? Number)?.toInt() ?: 0,
                    coinsSpent = (data["coinsSpent"] as? Number)?.toInt() ?: 0,
                    newBalance = (data["newBalance"] as? Number)?.toInt() ?: 0
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun requestWithdrawal(
        coins: Int,
        method: String,
        upiId: String = "",
        bankAccountName: String = "",
        bankAccountNumber: String = "",
        bankIfsc: String = ""
    ): Result<WithdrawalSubmitResult> {
        return try {
            val payload = hashMapOf<String, Any>(
                "coins" to coins,
                "method" to method,
                "upiId" to upiId.trim(),
                "bankAccountName" to bankAccountName.trim(),
                "bankAccountNumber" to bankAccountNumber.trim(),
                "bankIfsc" to bankIfsc.trim().uppercase(),
                "deviceHash" to installReferrerCapture.computeDeviceHash(),
                "clientCountry" to installReferrerCapture.fallbackLocaleCountry()
            )
            val result = functions
                .getHttpsCallable("requestCoinWithdrawal")
                .call(payload)
                .await()
            @Suppress("UNCHECKED_CAST")
            val data = result.getData() as? Map<String, Any?> ?: emptyMap()
            Result.success(
                WithdrawalSubmitResult(
                    success = data["success"] as? Boolean ?: true,
                    requestId = data["requestId"] as? String ?: "",
                    coins = (data["coins"] as? Number)?.toInt() ?: coins,
                    rupees = (data["rupees"] as? Number)?.toInt() ?: 0
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun syncFcmTokenQuietly() {
        val userKey = authRepository.currentUser?.firestoreUserKey() ?: return
        runCatching {
            val token = FirebaseMessaging.getInstance().token.await()
            if (!token.isNullOrBlank()) {
                firestore.collection("users").document(userKey)
                    .set(mapOf("fcmToken" to token), com.google.firebase.firestore.SetOptions.merge())
                    .await()
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseConfig(snap: DocumentSnapshot): ReferralConfig {
        if (!snap.exists()) return ReferralConfig()
        val rawCatalog = snap.get("proCatalog") as? List<Map<String, Any?>>
        val catalog = rawCatalog?.mapNotNull { item ->
            val id = item["id"] as? String ?: return@mapNotNull null
            val label = item["label"] as? String ?: return@mapNotNull null
            val days = (item["days"] as? Number)?.toInt() ?: return@mapNotNull null
            val coins = (item["coins"] as? Number)?.toInt() ?: return@mapNotNull null
            val enabled = (item["enabled"] as? Boolean) != false
            ProCatalogOption(id = id, label = label, days = days, coins = coins, enabled = enabled)
        }?.takeIf { it.isNotEmpty() } ?: ReferralConfig.defaultProCatalog()

        val withdrawalCountries = (snap.get("withdrawalCountries") as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.uppercase() }
            ?.filter { it.length == 2 }
            ?.takeIf { it.isNotEmpty() }
            ?: listOf("IN")

        val referralCountries = (snap.get("referralCountries") as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.uppercase() }
            ?.filter { it.length == 2 }
            ?: emptyList()

        return ReferralConfig(
            enabled = snap.getBoolean("enabled") != false,
            coinsPerRupee = ((snap.get("coinsPerRupee") as? Number)?.toInt() ?: 10).coerceAtLeast(1),
            referrerReward = ((snap.get("referrerReward") as? Number)?.toInt() ?: 50).coerceAtLeast(0),
            inviteeReward = ((snap.get("inviteeReward") as? Number)?.toInt() ?: 50).coerceAtLeast(0),
            holdHours = ((snap.get("holdHours") as? Number)?.toInt() ?: 24).coerceAtLeast(0),
            monthlyCapPerUser = ((snap.get("monthlyCapPerUser") as? Number)?.toInt() ?: 20).coerceAtLeast(1),
            minAccountAgeDays = ((snap.get("minAccountAgeDays") as? Number)?.toInt() ?: 7).coerceAtLeast(0),
            minWithdrawCoins = ((snap.get("minWithdrawCoins") as? Number)?.toInt() ?: 1000).coerceAtLeast(10),
            withdrawalsEnabled = snap.getBoolean("withdrawalsEnabled") == true,
            withdrawalCountries = withdrawalCountries,
            referralCountries = referralCountries,
            payoutWindowText = snap.getString("payoutWindowText")?.takeIf { it.isNotBlank() }
                ?: "within 3-5 business days",
            proCatalog = catalog
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseReferral(doc: DocumentSnapshot): ReferralItem {
        val steps = doc.get("steps") as? Map<String, Any?> ?: emptyMap()
        return ReferralItem(
            id = doc.id,
            referrerKey = doc.getString("referrerKey").orEmpty(),
            referrerCode = doc.getString("referrerCode").orEmpty(),
            inviteeKey = doc.getString("inviteeKey").orEmpty(),
            inviteeEmail = doc.getString("inviteeEmail").orEmpty(),
            inviteeName = doc.getString("inviteeName").orEmpty(),
            source = doc.getString("source").orEmpty(),
            status = doc.getString("status").orEmpty(),
            rejectionReason = doc.getString("rejectionReason").orEmpty(),
            referrerRewardCoins = (doc.get("referrerRewardCoins") as? Number)?.toInt() ?: 0,
            inviteeRewardCoins = (doc.get("inviteeRewardCoins") as? Number)?.toInt() ?: 0,
            linkOpenedAtMillis = toMillis(steps["linkOpenedAt"]),
            installedAtMillis = toMillis(steps["installedAt"]),
            signedInAtMillis = toMillis(steps["signedInAt"]),
            firstPlotSavedAtMillis = toMillis(steps["firstPlotSavedAt"]),
            holdEndsAtMillis = toMillis(steps["holdEndsAt"]),
            creditedAtMillis = toMillis(steps["creditedAt"]),
            createdAtMillis = toMillis(doc.get("createdAt")) ?: 0L
        )
    }

    private fun toMillis(raw: Any?): Long? = when (raw) {
        is Timestamp -> raw.toDate().time
        is Number -> raw.toLong()
        else -> null
    }
}
