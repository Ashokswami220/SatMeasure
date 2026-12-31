package com.pixxelight.satmeasure.ui.paywall

import com.pixxelight.satmeasure.data.remote.RemoteAnnouncementConfig
import com.pixxelight.satmeasure.data.remote.RemoteDiscountsConfig
import com.pixxelight.satmeasure.utils.LocalAutoDiscountOffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaywallDiscountResolverTest {

    @Test
    fun noRemoteAndNoLocal_disablesAllDiscounts() {
        val result = PaywallDiscountResolver.resolve(
            remoteDiscounts = RemoteDiscountsConfig(),
            localAutoDiscount = null
        )

        assertFalse(result.isAnyActive)
        assertFalse(result.flags.monthly)
        assertFalse(result.flags.yearly)
        assertFalse(result.flags.lifetime)
        assertNull(result.badgeText)
    }

    @Test
    fun remoteLifetimeOnly_doesNotLeakToMonthlyOrYearly() {
        val result = PaywallDiscountResolver.resolve(
            remoteDiscounts = RemoteDiscountsConfig(
                monthly = false,
                yearly = false,
                lifetime = true,
                discountPercent = 25
            ),
            localAutoDiscount = null
        )

        assertTrue(result.isAnyActive)
        assertFalse(result.flags.monthly)
        assertFalse(result.flags.yearly)
        assertTrue(result.flags.lifetime)
        assertEquals("25% OFF", result.badgeText)
        assertEquals("Lifetime · 25% OFF", result.bannerTitle)
    }

    @Test
    fun remoteMonthlyAndYearly_onlyDiscountsSelectedTwo() {
        val result = PaywallDiscountResolver.resolve(
            remoteDiscounts = RemoteDiscountsConfig(
                monthly = true,
                yearly = true,
                lifetime = false,
                discountPercent = 25
            ),
            localAutoDiscount = null
        )

        assertTrue(result.isAnyActive)
        assertTrue(result.flags.monthly)
        assertTrue(result.flags.yearly)
        assertFalse(result.flags.lifetime)
        assertEquals("Monthly & Yearly · 25% OFF", result.bannerTitle)
    }

    @Test
    fun remoteAllThree_enablesAllThree() {
        val result = PaywallDiscountResolver.resolve(
            remoteDiscounts = RemoteDiscountsConfig(
                monthly = true,
                yearly = true,
                lifetime = true,
                discountPercent = 25
            ),
            localAutoDiscount = null
        )

        assertTrue(result.flags.monthly)
        assertTrue(result.flags.yearly)
        assertTrue(result.flags.lifetime)
        assertEquals("Special Premium Offer", result.bannerTitle)
    }

    @Test
    fun remoteDiscounts_takePriorityOverLocalAutoDiscount() {
        val local = LocalAutoDiscountOffer(
            plan = PaywallPlanOption.MONTHLY,
            discountPercent = 25,
            offeringId = "auto_discount_monthly",
            title = "Local Monthly",
            subtitle = "25% OFF"
        )
        val result = PaywallDiscountResolver.resolve(
            remoteDiscounts = RemoteDiscountsConfig(
                monthly = false,
                yearly = false,
                lifetime = true,
                discountPercent = 25
            ),
            localAutoDiscount = local
        )

        assertFalse(result.flags.monthly)
        assertFalse(result.flags.yearly)
        assertTrue(result.flags.lifetime)
        assertNull(result.preferredOfferingId)
    }

    @Test
    fun localAutoDiscount_usedWhenRemoteDiscountsOff_strictlySinglePlan() {
        val local = LocalAutoDiscountOffer(
            plan = PaywallPlanOption.YEARLY,
            discountPercent = 25,
            offeringId = "auto_discount_yearly",
            title = "Yearly Deal",
            subtitle = "25% OFF · Save more"
        )
        val result = PaywallDiscountResolver.resolve(
            remoteDiscounts = RemoteDiscountsConfig(monthly = false, yearly = false, lifetime = false),
            localAutoDiscount = local
        )

        assertTrue(result.isAnyActive)
        assertFalse(result.flags.monthly)
        assertTrue(result.flags.yearly)
        assertFalse(result.flags.lifetime)
        assertEquals("auto_discount_yearly", result.preferredOfferingId)
        assertEquals("Yearly Deal", result.bannerTitle)
    }

    @Test
    fun staleAnnouncementAlone_doesNotActivateDiscountWhenDiscountsDocIsOff() {
        val staleBanner = RemoteAnnouncementConfig(
            active = true,
            title = "Old Sale",
            discountEnabled = true,
            discountPlan = "ALL",
            discountPercent = 25
        )
        val result = PaywallDiscountResolver.resolve(
            remoteDiscounts = RemoteDiscountsConfig(monthly = false, yearly = false, lifetime = false),
            localAutoDiscount = null,
            remoteAnnouncement = staleBanner
        )

        assertFalse(result.isAnyActive)
        assertFalse(result.flags.monthly)
        assertFalse(result.flags.yearly)
        assertFalse(result.flags.lifetime)
    }
}
