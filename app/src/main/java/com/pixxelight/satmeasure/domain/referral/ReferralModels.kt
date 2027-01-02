package com.pixxelight.satmeasure.domain.referral

data class ProCatalogOption(
    val id: String,
    val label: String,
    val days: Int,
    val coins: Int,
    val enabled: Boolean = true
)

data class ReferralConfig(
    val enabled: Boolean = true,
    val coinsPerRupee: Int = 10,
    val referrerReward: Int = 50,
    val inviteeReward: Int = 50,
    val holdHours: Int = 24,
    val monthlyCapPerUser: Int = 20,
    val minAccountAgeDays: Int = 7,
    val minWithdrawCoins: Int = 1000,
    val withdrawalsEnabled: Boolean = false,
    val withdrawalCountries: List<String> = listOf("IN"),
    val referralCountries: List<String> = emptyList(),
    val payoutWindowText: String = "within 3-5 business days",
    val proCatalog: List<ProCatalogOption> = defaultProCatalog()
) {
    companion object {
        fun defaultProCatalog(): List<ProCatalogOption> = listOf(
            ProCatalogOption(id = "pro_7d", label = "7 Days Pro", days = 7, coins = 100, enabled = true),
            ProCatalogOption(id = "pro_30d", label = "30 Days Pro", days = 30, coins = 300, enabled = true),
            ProCatalogOption(id = "pro_365d", label = "1 Year Pro", days = 365, coins = 2500, enabled = true)
        )
    }
}

data class CoinWalletSummary(
    val balance: Int = 0,
    val held: Int = 0,
    val pendingCoins: Int = 0,
    val lifetimeEarned: Int = 0,
    val lifetimeRedeemedPro: Int = 0,
    val lifetimeWithdrawnCoins: Int = 0,
    val lifetimeWithdrawnRupees: Int = 0,
    val referralCount: Int = 0,
    val pendingReferralCount: Int = 0
)

data class CoinLedgerEntry(
    val id: String = "",
    val type: String = "",
    val amount: Int = 0,
    val balanceAfter: Int = 0,
    val reason: String = "",
    val refId: String = "",
    val createdAtMillis: Long = 0L
)

data class ReferralItem(
    val id: String = "",
    val referrerKey: String = "",
    val referrerCode: String = "",
    val inviteeKey: String = "",
    val inviteeEmail: String = "",
    val inviteeName: String = "",
    val source: String = "",
    val status: String = "",
    val rejectionReason: String = "",
    val referrerRewardCoins: Int = 0,
    val inviteeRewardCoins: Int = 0,
    val linkOpenedAtMillis: Long? = null,
    val installedAtMillis: Long? = null,
    val signedInAtMillis: Long? = null,
    val firstPlotSavedAtMillis: Long? = null,
    val holdEndsAtMillis: Long? = null,
    val creditedAtMillis: Long? = null,
    val createdAtMillis: Long = 0L
)

data class PayoutRequestItem(
    val id: String = "",
    val coins: Int = 0,
    val rupees: Int = 0,
    val method: String = "UPI",
    val upiId: String = "",
    val bankAccountName: String = "",
    val bankAccountNumber: String = "",
    val bankIfsc: String = "",
    val status: String = "REQUESTED",
    val utr: String = "",
    val adminNote: String = "",
    val createdAtMillis: Long = 0L,
    val resolvedAtMillis: Long? = null
)

data class ReferralProfileInfo(
    val userKey: String = "",
    val referralCode: String = "",
    val shareUrl: String = "",
    val referredByCode: String = "",
    val hasReferralRecord: Boolean = false,
    val ownReferralStatus: String = "",
    val country: String = ""
)

data class ParsedInstallReferrer(
    val code: String,
    val linkOpenedAtMillis: Long? = null
)
