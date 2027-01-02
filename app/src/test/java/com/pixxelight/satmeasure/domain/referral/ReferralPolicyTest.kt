package com.pixxelight.satmeasure.domain.referral

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReferralPolicyTest {

    @Test
    fun parseInstallReferrer_parsesCodeAndEpochTimestamp() {
        val parsed = ReferralPolicy.parseInstallReferrer("ref_PP4K8M2N_1798872900")
        assertNotNull(parsed)
        assertEquals("PP4K8M2N", parsed?.code)
        assertEquals(1798872900_000L, parsed?.linkOpenedAtMillis)
    }

    @Test
    fun parseInstallReferrer_parsesCodeWithoutTimestampAndUrlEncoded() {
        val simple = ReferralPolicy.parseInstallReferrer("ref_pp99ab22")
        assertEquals("PP99AB22", simple?.code)
        assertNull(simple?.linkOpenedAtMillis)

        val encoded = ReferralPolicy.parseInstallReferrer("utm_source%3Dshare%26ref%3DPP77XY88")
        assertEquals("PP77XY88", encoded?.code)
    }

    @Test
    fun parseInstallReferrer_returnsNullForOrganicReferrer() {
        assertNull(ReferralPolicy.parseInstallReferrer("utm_source=google-play&utm_medium=organic"))
        assertNull(ReferralPolicy.parseInstallReferrer(""))
        assertNull(ReferralPolicy.parseInstallReferrer(null))
    }

    @Test
    fun parseReferralPath_parsesDeepLinkCodeAndTimestamp() {
        val parsed = ReferralPolicy.parseReferralPath("/r/pp4k8m2n", "1798872900")
        assertNotNull(parsed)
        assertEquals("PP4K8M2N", parsed?.code)
        assertEquals(1798872900_000L, parsed?.linkOpenedAtMillis)

        assertNull(ReferralPolicy.parseReferralPath("/share/abc123", null))
        assertNull(ReferralPolicy.parseReferralPath("/r/ab", null))
    }

    @Test
    fun coinToRupeeConversions_followAdminRate() {
        assertEquals(5, ReferralPolicy.coinsToRupees(50, 10))
        assertEquals(100, ReferralPolicy.coinsToRupees(1000, 10))
        assertEquals("₹5", ReferralPolicy.formatRupeeValue(50, 10))
        assertEquals("₹2.5", ReferralPolicy.formatRupeeValue(25, 10))
        assertEquals(10, ReferralPolicy.coinsToRupees(50, 5))
    }

    @Test
    fun upiAndBankValidation_rejectsMalformedAndAcceptsValid() {
        assertTrue(ReferralPolicy.isValidUpiId("ashok.swami@okhdfcbank"))
        assertFalse(ReferralPolicy.isValidUpiId("not-a-upi"))
        assertFalse(ReferralPolicy.isValidUpiId("user@123"))

        assertTrue(ReferralPolicy.isValidBankDetails("Ashok Swami", "123456789012", "HDFC0001234"))
        assertFalse(ReferralPolicy.isValidBankDetails("A", "123456789012", "HDFC0001234"))
        assertFalse(ReferralPolicy.isValidBankDetails("Ashok", "12345", "HDFC0001234"))
        assertFalse(ReferralPolicy.isValidBankDetails("Ashok", "123456789012", "HDFC1001234"))
    }

    @Test
    fun withdrawalValidation_enforcesIndiaOnlyAndMinimumThreshold() {
        val enabledConfig = ReferralConfig(
            withdrawalsEnabled = true,
            minWithdrawCoins = 1000,
            coinsPerRupee = 10,
            withdrawalCountries = listOf("IN")
        )

        val outsideIndia = ReferralPolicy.validateWithdrawal(
            requestedCoins = 1000,
            availableBalance = 1500,
            config = enabledConfig,
            countryCode = "US",
            method = "UPI",
            upiId = "test@upi",
            bankAccountName = "",
            bankAccountNumber = "",
            bankIfsc = ""
        )
        assertTrue(outsideIndia is WithdrawalValidationResult.Invalid)

        val belowMin = ReferralPolicy.validateWithdrawal(
            requestedCoins = 500,
            availableBalance = 1500,
            config = enabledConfig,
            countryCode = "IN",
            method = "UPI",
            upiId = "test@upi",
            bankAccountName = "",
            bankAccountNumber = "",
            bankIfsc = ""
        )
        assertTrue(belowMin is WithdrawalValidationResult.Invalid)

        val validUpi = ReferralPolicy.validateWithdrawal(
            requestedCoins = 1055,
            availableBalance = 1500,
            config = enabledConfig,
            countryCode = "IN",
            method = "UPI",
            upiId = "ashok@okicici",
            bankAccountName = "",
            bankAccountNumber = "",
            bankIfsc = ""
        )
        assertEquals(WithdrawalValidationResult.Valid(coins = 1050, rupees = 105), validUpi)
    }
}
