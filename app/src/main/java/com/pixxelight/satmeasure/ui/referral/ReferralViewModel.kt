package com.pixxelight.satmeasure.ui.referral

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pixxelight.satmeasure.data.auth.AuthRepository
import com.pixxelight.satmeasure.data.auth.firestoreUserKey
import com.pixxelight.satmeasure.data.billing.BillingRepository
import com.pixxelight.satmeasure.data.referral.InstallReferrerCapture
import com.pixxelight.satmeasure.data.referral.ReferralRepository
import com.pixxelight.satmeasure.domain.referral.CoinLedgerEntry
import com.pixxelight.satmeasure.domain.referral.CoinWalletSummary
import com.pixxelight.satmeasure.domain.referral.PayoutRequestItem
import com.pixxelight.satmeasure.domain.referral.ProCatalogOption
import com.pixxelight.satmeasure.domain.referral.ReferralConfig
import com.pixxelight.satmeasure.domain.referral.ReferralItem
import com.pixxelight.satmeasure.domain.referral.ReferralPolicy
import com.pixxelight.satmeasure.domain.referral.ReferralProfileInfo
import com.pixxelight.satmeasure.domain.referral.WithdrawalValidationResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReferralUiState(
    val isSignedIn: Boolean = false,
    val isLoadingProfile: Boolean = false,
    val isBusy: Boolean = false,
    val config: ReferralConfig = ReferralConfig(),
    val profile: ReferralProfileInfo = ReferralProfileInfo(),
    val wallet: CoinWalletSummary = CoinWalletSummary(),
    val outgoingReferrals: List<ReferralItem> = emptyList(),
    val ownReferral: ReferralItem? = null,
    val ledger: List<CoinLedgerEntry> = emptyList(),
    val payouts: List<PayoutRequestItem> = emptyList(),
    val detectedCountry: String = ""
) {
    val canWithdrawInUserCountry: Boolean
        get() = ReferralPolicy.canWithdrawInCountry(detectedCountry, config.withdrawalCountries)

    val hasPendingPayout: Boolean
        get() = payouts.any { it.status == "REQUESTED" }

    val shouldShowManualCodeBox: Boolean
        get() = isSignedIn &&
            config.enabled &&
            ownReferral == null &&
            !profile.hasReferralRecord &&
            profile.referredByCode.isBlank()
}

sealed class ReferralUiEvent {
    data class Toast(val message: String, val isError: Boolean = false) : ReferralUiEvent()
    data class ProUnlocked(val label: String, val daysGranted: Int) : ReferralUiEvent()
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReferralViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val referralRepository: ReferralRepository,
    private val billingRepository: BillingRepository,
    private val installReferrerCapture: InstallReferrerCapture
) : ViewModel() {

    private val _profile = MutableStateFlow(ReferralProfileInfo())
    private val _isLoadingProfile = MutableStateFlow(false)
    private val _isBusy = MutableStateFlow(false)
    private val _events = MutableSharedFlow<ReferralUiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<ReferralUiEvent> = _events.asSharedFlow()

    private val configFlow = referralRepository.observeReferralConfig()

    private val walletFlow = authRepository.currentUserFlow.flatMapLatest { user ->
        if (user == null) flowOf(CoinWalletSummary())
        else referralRepository.observeWallet(user.firestoreUserKey())
    }

    private val ledgerFlow = authRepository.currentUserFlow.flatMapLatest { user ->
        if (user == null) flowOf(emptyList())
        else referralRepository.observeLedger(user.firestoreUserKey())
    }

    private val outgoingFlow = authRepository.currentUserFlow.flatMapLatest { user ->
        if (user == null) flowOf(emptyList())
        else referralRepository.observeOutgoingReferrals(user.firestoreUserKey())
    }

    private val ownReferralFlow = authRepository.currentUserFlow.flatMapLatest { user ->
        if (user == null) flowOf(null)
        else referralRepository.observeOwnReferralRecord(user.firestoreUserKey())
    }

    private val payoutsFlow = authRepository.currentUserFlow.flatMapLatest { user ->
        if (user == null) flowOf(emptyList())
        else referralRepository.observePayoutRequests(user.firestoreUserKey())
    }

    private val liveDataFlow = combine(
        walletFlow,
        outgoingFlow,
        ownReferralFlow,
        ledgerFlow,
        payoutsFlow
    ) { wallet, outgoing, ownRef, ledger, payouts ->
        LiveReferralBundle(wallet, outgoing, ownRef, ledger, payouts)
    }

    val uiState: StateFlow<ReferralUiState> = combine(
        authRepository.currentUserFlow,
        configFlow,
        _profile,
        _isLoadingProfile,
        _isBusy,
        liveDataFlow
    ) { values ->
        val user = values[0] as com.google.firebase.auth.FirebaseUser?
        val config = values[1] as ReferralConfig
        val profile = values[2] as ReferralProfileInfo
        val loadingProfile = values[3] as Boolean
        val busy = values[4] as Boolean
        val bundle = values[5] as LiveReferralBundle

        val country = profile.country.ifBlank { installReferrerCapture.fallbackLocaleCountry() }
        ReferralUiState(
            isSignedIn = user != null,
            isLoadingProfile = loadingProfile,
            isBusy = busy,
            config = config,
            profile = profile,
            wallet = bundle.wallet,
            outgoingReferrals = bundle.outgoing,
            ownReferral = bundle.ownReferral,
            ledger = bundle.ledger,
            payouts = bundle.payouts,
            detectedCountry = country
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReferralUiState(
            isSignedIn = authRepository.currentUser != null,
            detectedCountry = installReferrerCapture.fallbackLocaleCountry()
        )
    )

    init {
        viewModelScope.launch {
            authRepository.currentUserFlow.collectLatest { user ->
                if (user != null) {
                    refreshProfileAndAutoClaim()
                } else {
                    _profile.value = ReferralProfileInfo()
                }
            }
        }
    }

    fun refreshProfileAndAutoClaim() {
        if (authRepository.currentUser == null) return
        viewModelScope.launch {
            _isLoadingProfile.value = true
            referralRepository.getOrCreateProfile()
                .onSuccess { info -> _profile.value = info }
                .onFailure { err ->
                    _events.tryEmit(
                        ReferralUiEvent.Toast(
                            err.localizedMessage ?: "Could not load referral profile.",
                            isError = true
                        )
                    )
                }
            val autoOutcome = referralRepository.tryAutoClaimPendingIfSignedIn()
            if (autoOutcome != null && autoOutcome.message.isNotBlank()) {
                _events.tryEmit(
                    ReferralUiEvent.Toast(autoOutcome.message, isError = !autoOutcome.success)
                )
                referralRepository.getOrCreateProfile().onSuccess { _profile.value = it }
            }
            _isLoadingProfile.value = false
        }
    }

    fun applyManualCode(rawCode: String) {
        val normalized = ReferralPolicy.normalizeCode(rawCode)
        if (!ReferralPolicy.isValidReferralCode(normalized)) {
            _events.tryEmit(ReferralUiEvent.Toast("Enter a valid referral code.", isError = true))
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            referralRepository.claimReferralCode(code = normalized, source = "MANUAL_CODE")
                .onSuccess { res ->
                    _events.tryEmit(
                        ReferralUiEvent.Toast(
                            res.message.ifBlank {
                                if (res.success) "Referral code applied!" else "Could not apply code."
                            },
                            isError = !res.success
                        )
                    )
                    referralRepository.getOrCreateProfile().onSuccess { _profile.value = it }
                }
                .onFailure { err ->
                    _events.tryEmit(
                        ReferralUiEvent.Toast(
                            err.localizedMessage ?: "Could not apply referral code.",
                            isError = true
                        )
                    )
                }
            _isBusy.value = false
        }
    }

    fun redeemForPro(item: ProCatalogOption) {
        val current = uiState.value
        if (current.wallet.balance < item.coins) {
            _events.tryEmit(
                ReferralUiEvent.Toast(
                    "You need ${item.coins} Pixxel Coins (available: ${current.wallet.balance}).",
                    isError = true
                )
            )
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            referralRepository.redeemCoinsForPro(item.id)
                .onSuccess { res ->
                    billingRepository.syncCustomerInfo()
                    _events.tryEmit(ReferralUiEvent.ProUnlocked(res.label, res.daysGranted))
                }
                .onFailure { err ->
                    _events.tryEmit(
                        ReferralUiEvent.Toast(
                            err.localizedMessage ?: "Could not redeem Pro plan.",
                            isError = true
                        )
                    )
                }
            _isBusy.value = false
        }
    }

    fun submitWithdrawal(
        coinsText: String,
        method: String,
        upiId: String,
        bankAccountName: String,
        bankAccountNumber: String,
        bankIfsc: String,
        onSubmitted: () -> Unit
    ) {
        val state = uiState.value
        val requestedCoins = coinsText.trim().toIntOrNull() ?: 0
        when (
            val check = ReferralPolicy.validateWithdrawal(
                requestedCoins = requestedCoins,
                availableBalance = state.wallet.balance,
                config = state.config,
                countryCode = state.detectedCountry,
                method = method,
                upiId = upiId,
                bankAccountName = bankAccountName,
                bankAccountNumber = bankAccountNumber,
                bankIfsc = bankIfsc
            )
        ) {
            is WithdrawalValidationResult.Invalid -> {
                _events.tryEmit(ReferralUiEvent.Toast(check.reason, isError = true))
                return
            }
            is WithdrawalValidationResult.Valid -> {
                viewModelScope.launch {
                    _isBusy.value = true
                    referralRepository.requestWithdrawal(
                        coins = check.coins,
                        method = method,
                        upiId = upiId,
                        bankAccountName = bankAccountName,
                        bankAccountNumber = bankAccountNumber,
                        bankIfsc = bankIfsc
                    ).onSuccess { res ->
                        _events.tryEmit(
                            ReferralUiEvent.Toast(
                                "₹${res.rupees} withdrawal requested! Paid ${state.config.payoutWindowText}."
                            )
                        )
                        onSubmitted()
                    }.onFailure { err ->
                        _events.tryEmit(
                            ReferralUiEvent.Toast(
                                err.localizedMessage ?: "Withdrawal request failed.",
                                isError = true
                            )
                        )
                    }
                    _isBusy.value = false
                }
            }
        }
    }

    private data class LiveReferralBundle(
        val wallet: CoinWalletSummary,
        val outgoing: List<ReferralItem>,
        val ownReferral: ReferralItem?,
        val ledger: List<CoinLedgerEntry>,
        val payouts: List<PayoutRequestItem>
    )
}
