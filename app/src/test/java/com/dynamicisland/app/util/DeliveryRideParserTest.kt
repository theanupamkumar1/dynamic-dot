package com.dynamicisland.app.util

import com.dynamicisland.app.model.DeliveryRideKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeliveryRideParserTest {

    @Test
    fun activeFoodAndGroceryDeliveries_areDetectedAndParsedCorrectly() {
        assertTrue(
            DeliveryRideParser.isDeliveryOrRideNotification(
                pkg = "in.swiggy.android",
                channelId = "order_live_updates",
                category = "progress",
                isOngoing = true,
                hasProgress = true,
                title = "Order on the way",
                text = "Rohan picked up your order · Arriving in 7 mins",
                subText = "Biryani Blues"
            )
        )

        val parsed = DeliveryRideParser.parseDeliveryRide(
            pkg = "in.swiggy.android",
            appName = "Swiggy",
            rawTitle = "Order on the way",
            rawBody = "Rohan picked up your order · Arriving in 7 mins",
            rawSubText = "Biryani Blues",
            rawProgressPercent = 72
        )
        assertEquals(DeliveryRideKind.FOOD_DELIVERY, parsed.kind)
        assertEquals("7 min", parsed.etaText)
        assertEquals(2, parsed.currentStageIndex)
        assertEquals(72, parsed.progressPercent)
        assertFalse(parsed.isCompleted)

        // Swiggy/Zomato notifications mentioning "pickup" or "driver" must stay FOOD_DELIVERY
        val swiggyWithPickup = DeliveryRideParser.parseDeliveryRide(
            pkg = "in.swiggy.android",
            appName = "Swiggy",
            rawTitle = "Delivery partner at pickup",
            rawBody = "Driver is on the way with your order · Arriving in 12 mins",
            rawSubText = ""
        )
        assertEquals(DeliveryRideKind.FOOD_DELIVERY, swiggyWithPickup.kind)

        val zomatoWithPickup = DeliveryRideParser.parseDeliveryRide(
            pkg = "com.application.zomato",
            appName = "Zomato",
            rawTitle = "Order waiting for pickup",
            rawBody = "Arriving in 15 mins",
            rawSubText = ""
        )
        assertEquals(DeliveryRideKind.FOOD_DELIVERY, zomatoWithPickup.kind)

        // Swiggy Instamart or Blinkit must map to GROCERY_DELIVERY
        val grocery = DeliveryRideParser.parseDeliveryRide(
            pkg = "com.grofers.customerapp",
            appName = "Blinkit",
            rawTitle = "Packing your order",
            rawBody = "Arriving in 9 min",
            rawSubText = ""
        )
        assertEquals(DeliveryRideKind.GROCERY_DELIVERY, grocery.kind)
        assertEquals("9 min", grocery.etaText)
        assertEquals(1, grocery.currentStageIndex)
    }

    @Test
    fun cabRideNotifications_extractOtpPinPlateStageAndEta() {
        assertTrue(
            DeliveryRideParser.isDeliveryOrRideNotification(
                pkg = "com.ubercab",
                channelId = "trip_updates",
                category = null,
                isOngoing = true,
                hasProgress = false,
                title = "Ramesh is arriving in 3 mins",
                text = "White Dzire DL01AB1234 · PIN 4829",
                shortCriticalText = "3m"
            )
        )

        val parsed = DeliveryRideParser.parseDeliveryRide(
            pkg = "com.ubercab",
            appName = "Uber",
            rawTitle = "Ramesh is arriving in 3 mins",
            rawBody = "White Dzire DL01AB1234 · PIN 4829",
            rawSubText = "",
            shortCriticalText = "3m"
        )
        assertEquals(DeliveryRideKind.CAB_RIDE, parsed.kind)
        assertEquals("3 min", parsed.etaText)
        assertEquals("PIN 4829", parsed.otpOrCodeText)
        assertEquals(1, parsed.currentStageIndex)

        // When no PIN is present, extract license plate cleanly
        val plateOnly = DeliveryRideParser.parseDeliveryRide(
            pkg = "com.olacabs.customer",
            appName = "Ola",
            rawTitle = "Driver has arrived at pickup",
            rawBody = "KA05MJ4321 · Waiting at gate",
            rawSubText = ""
        )
        assertEquals(DeliveryRideKind.CAB_RIDE, plateOnly.kind)
        assertEquals("KA05MJ4321", plateOnly.otpOrCodeText)
        assertEquals("Arrived", plateOnly.etaText)
        assertEquals(2, plateOnly.currentStageIndex)
    }

    @Test
    fun promotionalSpamAndFileDownloads_neverMisclassifyAsDeliveryOrRide() {
        // Zomato / Swiggy promo notifications must NOT trigger DeliveryRideTask
        assertFalse(
            DeliveryRideParser.isDeliveryOrRideNotification(
                pkg = "com.application.zomato",
                channelId = "marketing_promos",
                category = "promo",
                isOngoing = false,
                hasProgress = false,
                title = "50% OFF on Biryani!",
                text = "Craving lunch? Use coupon ZOMATO50 now."
            )
        )
        assertFalse(
            DeliveryRideParser.isDeliveryOrRideNotification(
                pkg = "com.ubercab",
                channelId = "general",
                category = null,
                isOngoing = false,
                hasProgress = false,
                title = "Rate your previous trip",
                text = "How was your ride with Amit?"
            )
        )

        // Myntra / Flipkart / Amazon sale countdown & promo notifications must NEVER trigger DeliveryRideTask
        assertFalse(
            DeliveryRideParser.isDeliveryOrRideNotification(
                pkg = "com.myntra.android",
                channelId = "promo",
                category = null,
                isOngoing = true,
                hasProgress = true,
                title = "Hurry! Offer Ends In 👉 1:38:53",
                text = "Shop @ End Of Reason Sale"
            )
        )
        assertFalse(
            DeliveryRideParser.isDeliveryOrRideNotification(
                pkg = "com.flipkart.android",
                channelId = "offers",
                category = null,
                isOngoing = false,
                hasProgress = false,
                title = "Big Billion Days Deal!",
                text = "Min. 50% off on sneakers · Shop now"
            )
        )
        assertFalse(
            DeliveryRideParser.isDeliveryOrRideNotification(
                pkg = "com.grofers.customerapp",
                channelId = "promo",
                category = null,
                isOngoing = false,
                hasProgress = false,
                title = "Blinkit Weekend Steals",
                text = "Fresh mangoes starting at ₹99"
            )
        )

        // Generic file downloads / QuickShare stay ProgressTask
        assertFalse(
            DeliveryRideParser.isDeliveryOrRideNotification(
                pkg = "com.google.android.gms",
                channelId = "nearby_share",
                category = "progress",
                isOngoing = true,
                hasProgress = true,
                title = "Sharing via QuickShare",
                text = "32 MB/s · 45 MB of 90 MB"
            )
        )
    }

    @Test
    fun deliveredParcel_marksCompletedAt100Percent() {
        val parcel = DeliveryRideParser.parseDeliveryRide(
            pkg = "in.amazon.mshop.android.shopping",
            appName = "Amazon",
            rawTitle = "Package delivered",
            rawBody = "Has been delivered to reception",
            rawSubText = ""
        )
        assertEquals(DeliveryRideKind.PARCEL_DELIVERY, parcel.kind)
        assertEquals(3, parcel.currentStageIndex)
        assertEquals(100, parcel.progressPercent)
        assertTrue(parcel.isCompleted)
    }

    @Test
    fun uberPickupIn7Min_withSeparatedPinBoxes_isDetectedAndParsed() {
        val remoteTexts = listOf(
            "Pick up in 7 min",
            "Meet at 33, Ganpati Vihar",
            "RJ60US2789",
            "Black Hero HF Deluxe",
            "PIN for this trip",
            "3", "4", "8", "7"
        )
        assertTrue(
            DeliveryRideParser.isDeliveryOrRideNotification(
                pkg = "com.ubercab",
                channelId = "trip_updates",
                category = null,
                isOngoing = false,
                hasProgress = false,
                title = "Pick up in 7 min",
                text = "Meet at 33, Ganpati Vihar",
                extraTexts = remoteTexts
            )
        )
        val parsed = DeliveryRideParser.parseDeliveryRide(
            pkg = "com.ubercab",
            appName = "Uber",
            rawTitle = "Pick up in 7 min",
            rawBody = "Meet at 33, Ganpati Vihar",
            rawSubText = "",
            extraTexts = remoteTexts
        )
        assertEquals(DeliveryRideKind.CAB_RIDE, parsed.kind)
        assertEquals("7 min", parsed.etaText)
        assertEquals("PIN 3487", parsed.otpOrCodeText)
        assertEquals(1, parsed.currentStageIndex)
    }

    @Test
    fun uberSecondaryPinReminder_extractsPinCode() {
        assertTrue(
            DeliveryRideParser.isSecondaryPinReminder(
                title = "Use PIN 3487",
                text = "Give it to your driver at pick-up to start...",
                hasProgress = false
            )
        )
        assertEquals(
            "PIN 3487",
            DeliveryRideParser.extractPinCode("Use PIN 3487 Give it to your driver at pick-up")
        )
    }
}
