package com.pixxelight.satmeasure.domain.referral

import java.net.URLDecoder
import java.util.Locale

sealed class WithdrawalValidationResult {
    data class Valid(val coins: Int, val rupees: Int) : WithdrawalValidationResult()
    data class Invalid(val reason: String) : WithdrawalValidationResult()
}

/**
 * Pure Kotlin domain helpers for referral code parsing, coin-to-INR math,
 * UPI/bank validation, and country eligibility — fully unit-testable on JVM.
 */
object ReferralPolicy {

    private val CODE_REGEX = Regex("^[A-Z0-9]{4,16}$")
    private val UPI_REGEX = Regex("^[a-z0-9._-]{2,256}@[a-z]{2,64}$")
    private val BANK_ACCOUNT_REGEX = Regex("^[0-9]{9,18}$")
    private val IFSC_REGEX = Regex("^[A-Z]{4}0[A-Z0-9]{6}$")

    fun normalizeCode(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.trim()
            .uppercase(Locale.US)
            .replace(Regex("[^A-Z0-9]"), "")
            .take(16)
    }

    fun isValidReferralCode(raw: String?): Boolean {
        val code = normalizeCode(raw)
        return CODE_REGEX.matches(code)
    }

    /**
     * Parses Play Store Install Referrer payloads such as:
     * - `ref_PP4K8M2N_1798872900`
     * - `ref_PP4K8M2N`
     * - `utm_source=share&ref=PP4K8M2N&openedAt=1798872900`
     */
    fun parseInstallReferrer(rawReferrer: String?): ParsedInstallReferrer? {
        if (rawReferrer.isNullOrBlank()) return null
        val decoded = runCatching { URLDecoder.decode(rawReferrer, "UTF-8") }
            .getOrDefault(rawReferrer)
            .trim()
        if (decoded.isBlank()) return null

        // Pattern 1: ref_<CODE> or ref_<CODE>_<epochSec>
        val directMatch = Regex("""(?:^|[&?])ref_([A-Za-z0-9]{4,16})(?:_([0-9]{9,13}))?""")
            .find(decoded)
        if (directMatch != null) {
            val code = normalizeCode(directMatch.groupValues[1])
            if (isValidReferralCode(code)) {
                val tsRaw = directMatch.groupValues.getOrNull(2)?.toLongOrNull()
                val tsMillis = tsRaw?.let { if (it < 10_000_000_000L) it * 1000L else it }
                return ParsedInstallReferrer(code = code, linkOpenedAtMillis = tsMillis)
            }
        }

        // Pattern 2: query-style ref=<CODE>
        val kvPairs = decoded.split('&').mapNotNull { part ->
            val idx = part.indexOf('=')
            if (idx <= 0) null else part.substring(0, idx).lowercase(Locale.US) to part.substring(idx + 1)
        }.toMap()

        val kvCode = normalizeCode(kvPairs["ref"] ?: kvPairs["referral"] ?: kvPairs["code"])
        if (isValidReferralCode(kvCode)) {
            val tsRaw = kvPairs["openedat"]?.toLongOrNull()
            val tsMillis = tsRaw?.let { if (it < 10_000_000_000L) it * 1000L else it }
            return ParsedInstallReferrer(code = kvCode, linkOpenedAtMillis = tsMillis)
        }

        return null
    }

    /**
     * Parses deep link path `/r/PP4K8M2N` (and optional `openedAt` query param).
     */
    fun parseReferralPath(path: String?, openedAtQuery: String? = null): ParsedInstallReferrer? {
        if (path.isNullOrBlank()) return null
        val trimmed = path.trim().trimStart('/')
        if (!trimmed.startsWith("r/", ignoreCase = true)) return null
        val segment = trimmed.substring(2).substringBefore('/')
        val code = normalizeCode(segment)
        if (!isValidReferralCode(code)) return null
        val tsRaw = openedAtQuery?.trim()?.toLongOrNull()
        val tsMillis = tsRaw?.let { if (it < 10_000_000_000L) it * 1000L else it }
        return ParsedInstallReferrer(code = code, linkOpenedAtMillis = tsMillis)
    }

    fun coinsToRupees(coins: Int, coinsPerRupee: Int): Int {
        val safeRate = coinsPerRupee.coerceAtLeast(1)
        return (coins.coerceAtLeast(0)) / safeRate
    }

    fun formatRupeeValue(coins: Int, coinsPerRupee: Int): String {
        val safeRate = coinsPerRupee.coerceAtLeast(1)
        val safeCoins = coins.coerceAtLeast(0)
        return if (safeCoins % safeRate == 0) {
            "₹${safeCoins / safeRate}"
        } else {
            val exact = safeCoins.toDouble() / safeRate.toDouble()
            String.format(Locale.US, "₹%.1f", exact)
        }
    }

    fun isValidUpiId(upiId: String): Boolean {
        return UPI_REGEX.matches(upiId.trim().lowercase(Locale.US))
    }

    fun isValidBankDetails(accountName: String, accountNumber: String, ifsc: String): Boolean {
        val cleanName = accountName.trim()
        val cleanAcc = accountNumber.replace(Regex("\\s+"), "")
        val cleanIfsc = ifsc.trim().uppercase(Locale.US)
        return cleanName.length >= 2 &&
            BANK_ACCOUNT_REGEX.matches(cleanAcc) &&
            IFSC_REGEX.matches(cleanIfsc)
    }

    fun canWithdrawInCountry(countryCode: String, allowedCountries: List<String>): Boolean {
        val normalized = countryCode.trim().uppercase(Locale.US)
        if (allowedCountries.isEmpty()) return true
        if (normalized.length != 2) return false
        return allowedCountries.any { it.equals(normalized, ignoreCase = true) }
    }

    fun validateWithdrawal(
        requestedCoins: Int,
        availableBalance: Int,
        config: ReferralConfig,
        countryCode: String,
        method: String,
        upiId: String,
        bankAccountName: String,
        bankAccountNumber: String,
        bankIfsc: String
    ): WithdrawalValidationResult {
        if (!config.withdrawalsEnabled) {
            return WithdrawalValidationResult.Invalid("Cash withdrawals are currently paused.")
        }
        if (!canWithdrawInCountry(countryCode, config.withdrawalCountries)) {
            return WithdrawalValidationResult.Invalid(
                "Cash-out is available in India only. Use your Pixxel Coins for PinPlot Pro."
            )
        }
        if (requestedCoins < config.minWithdrawCoins) {
            val minRs = coinsToRupees(config.minWithdrawCoins, config.coinsPerRupee)
            return WithdrawalValidationResult.Invalid(
                "Minimum withdrawal is ${config.minWithdrawCoins} coins (₹$minRs)."
            )
        }
        if (requestedCoins > availableBalance) {
            return WithdrawalValidationResult.Invalid("Not enough Pixxel Coins available.")
        }
        val rupees = coinsToRupees(requestedCoins, config.coinsPerRupee)
        val alignedCoins = rupees * config.coinsPerRupee.coerceAtLeast(1)
        if (rupees <= 0 || alignedCoins < config.minWithdrawCoins) {
            return WithdrawalValidationResult.Invalid("Enter a valid coin amount.")
        }
        when (method.uppercase(Locale.US)) {
            "UPI" -> {
                if (!isValidUpiId(upiId)) {
                    return WithdrawalValidationResult.Invalid("Enter a valid UPI ID (e.g. name@upi).")
                }
            }
            "BANK" -> {
                if (!isValidBankDetails(bankAccountName, bankAccountNumber, bankIfsc)) {
                    return WithdrawalValidationResult.Invalid(
                        "Enter a valid account holder name, 9-18 digit account number, and 11-char IFSC."
                    )
                }
            }
            else -> return WithdrawalValidationResult.Invalid("Unsupported payout method.")
        }
        return WithdrawalValidationResult.Valid(coins = alignedCoins, rupees = rupees)
    }
}
