package com.dynamicisland.app.util

import com.dynamicisland.app.model.DeliveryRideKind

data class DeliveryRideParsedData(
    val kind: DeliveryRideKind,
    val title: String,
    val statusText: String,
    val etaText: String,
    val otpOrCodeText: String,
    val progressPercent: Int,
    val currentStageIndex: Int,
    val stageLabels: List<String>,
    val isCompleted: Boolean,
    val accentColorHex: Long
)

/**
 * Pure classification and parsing helpers for live Delivery (Swiggy, Zomato, Blinkit, Zepto,
 * Amazon, Flipkart) and Cab/Ride (Uber, Ola, Rapido, inDrive, Namma Yatri, Lyft) notifications.
 *
 * Intentionally rejects promotional offers, restaurant ads, and post-order rating prompts so
 * only active order / trip tracking notifications trigger a persistent [DeliveryRideTask].
 */
object DeliveryRideParser {

    private val cabRidePackages = setOf(
        "com.ubercab",
        "com.olacabs.customer",
        "com.rapido.passenger",
        "in.indrive",
        "sinet.startup.indriver",
        "in.juspay.nammayatri",
        "net.openkochi.yatri",
        "com.blusmart",
        "me.lyft.android",
        "com.cabify.rider",
        "com.grabtaxi.passenger",
        "com.gojek.app",
        "ee.mtakso.client",
        "com.bolt.client",
        "com.didi.passenger"
    )

    private val groceryPackages = setOf(
        "com.grofers.customerapp",
        "com.zeptoconsumerapp",
        "com.bigbasket.mobileapp",
        "com.dunzo.user",
        "in.swiggy.instamart",
        "com.flipkart.minutes",
        "com.instacart.client"
    )

    private val foodPackages = setOf(
        "in.swiggy.android",
        "com.application.zomato",
        "com.ubercab.eats",
        "com.dd.doordash",
        "com.dominos",
        "com.yum.pizzahut",
        "com.kfc.india",
        "com.mcdonalds.mobileapp",
        "com.magicpin.local",
        "com.eatclub",
        "com.deliveroo.orderapp",
        "com.grubhub.android",
        "com.global.foodpanda.android"
    )

    private val parcelPackages = setOf(
        "in.amazon.mshop.android.shopping",
        "com.amazon.mshop.android.shopping",
        "com.flipkart.android",
        "com.delhivery",
        "com.bluedart.android",
        "com.porter.android"
    )

    private val promoRejectRegex = Regex(
        """\b(\d+%\s*off|min\.?\s*\d+%\s*off|up\s*to\s*\d+%\s*off|flat\s*(?:₹|rs\.?|inr|\$)?\s*\d+\s*off|coupon|promo\s*code|discount|flash\s*sale|end\s+of\s+reason\s+sale|midnight\s+steals?|offer\s+ends?\s+in|ends?\s+in|hurry!?|shop\s*now|shop\s*@|grab\s*now|limited\s*time|deal\s+of\s+the\s+day|weekend\s+deal|mega\s+sale|cashback|win\s+₹|craving|hungry\?|miss\s+your|rate\s+your|how\s+was\s+your|review\s+your|refer\s+a\s+friend|order\s+now|book\s+(?:your\s+ride\s+)?now|recap|wrapped|check\s+it\s+out|complete\s+booking)\b""",
        RegexOption.IGNORE_CASE
    )

    private val liveStatusRegex = Regex(
        """\b(arriving|arrived|is\s+here|is\s+waiting|drop[\s-]*off|heading\s+to|on\s+the\s+way|on\s+way|out\s+for\s+delivery|preparing|cooking|baking|packing|packed|picked\s+up|picking\s+(?:up|you)|pick\s*up\s+in|meet\s+at|pin\s+for\s+this\s+trip|use\s+pin\s+\d{4}|in\s+progress|en\s*route|driver\s+is|captain\s+is|rider\s+is|valet|delivery\s+partner|order\s+confirmed|order\s+placed|order\s+accepted|trip\s+started|trip\s+in\s+progress|reached\s+pickup|at\s+pickup|waiting\s+at|delivered|dispatched|doorstep|minutes?\s+away|mins?\s+away|min\s+away)\b""",
        RegexOption.IGNORE_CASE
    )

    private val strongDeliveryOrRidePhraseRegex = Regex(
        """\b(out\s+for\s+delivery|order\s+on\s+the\s+way|order\s+arriving|delivery\s+partner|driver\s+arriving|captain\s+arriving|cab\s+arriving|ride\s+in\s+progress|trip\s+started|pick\s*up\s+in\s+\d+|pin\s+for\s+this\s+trip|use\s+pin\s+\d{4,6}|food\s+is\s+being\s+prepared|preparing\s+your\s+order)\b""",
        RegexOption.IGNORE_CASE
    )

    private val liveChannelRegex = Regex(
        """\b(live|track|tracking|order|delivery|ride|trip|status|active|ongoing|progress)\b""",
        RegexOption.IGNORE_CASE
    )

    private val downloadTextRegex = Regex(
        """\b(downloading|download|uploading|upload|quick\s*share|nearby\s*share|updating|installing|syncing|backup|backing\s+up|mb/s|kb/s|gb/s|\d+\s*(?:mb|gb|kb)\s+of\s+\d+)\b""",
        RegexOption.IGNORE_CASE
    )

    fun isDeliveryOrRidePackage(pkg: String): Boolean {
        val p = pkg.lowercase()
        return p in cabRidePackages ||
            p in groceryPackages ||
            p in foodPackages ||
            p in parcelPackages ||
            p.contains("ubercab") ||
            p.contains("olacabs") ||
            p.contains("rapido") ||
            p.contains("swiggy") ||
            (p.contains("zomato") && !p.contains("district")) ||
            p.contains("blinkit") ||
            p.contains("grofers") ||
            p.contains("zepto") ||
            p.contains("bigbasket") ||
            p.contains("doordash") ||
            p.contains("delhivery")
    }

    fun inferKind(pkg: String, combinedText: String): DeliveryRideKind {
        val p = pkg.lowercase()
        val lower = combinedText.lowercase()
        // 1. Package-first classification so food/grocery/parcel apps never get mislabeled
        // as CAB_RIDE just because their text mentions "pickup", "driver", or "auto".
        if (p == "com.ubercab.eats" || p.contains("ubereats")) return DeliveryRideKind.FOOD_DELIVERY
        if (lower.contains("instamart") || lower.contains("amazon now") ||
            p in groceryPackages ||
            p.contains("blinkit") || p.contains("grofers") || p.contains("zepto") ||
            p.contains("bigbasket") || p.contains("dunzo") || p.contains("instacart")
        ) {
            return DeliveryRideKind.GROCERY_DELIVERY
        }
        if (p in foodPackages ||
            p.contains("swiggy") || p.contains("zomato") || p.contains("doordash")
        ) {
            return DeliveryRideKind.FOOD_DELIVERY
        }
        if (p in cabRidePackages ||
            p.contains("ubercab") || p.contains("olacabs") || p.contains("rapido") ||
            p.contains("indrive") || p.contains("nammayatri") || p.contains("blusmart") ||
            p.contains("lyft")
        ) {
            return DeliveryRideKind.CAB_RIDE
        }
        if (p in parcelPackages) {
            return DeliveryRideKind.PARCEL_DELIVERY
        }
        // 2. Fallback text heuristics only for uncategorized packages
        if (Regex("""\b(cab|taxi|auto|captain|driver|pickup|trip\s+started|on\s+trip|pin\s*[:#]?\s*\d{4})\b""").containsMatchIn(lower)) {
            return DeliveryRideKind.CAB_RIDE
        }
        if (Regex("""\b(parcel|package|courier|shipment|shipped|dispatched|awb|flipkart|amazon)\b""").containsMatchIn(lower)) {
            return DeliveryRideKind.PARCEL_DELIVERY
        }
        return DeliveryRideKind.FOOD_DELIVERY
    }

    fun defaultAccentColorHex(kind: DeliveryRideKind): Long {
        return when (kind) {
            DeliveryRideKind.CAB_RIDE -> 0xFF00D26AL
            DeliveryRideKind.FOOD_DELIVERY -> 0xFFFF6B00L
            DeliveryRideKind.GROCERY_DELIVERY -> 0xFF22C55EL
            DeliveryRideKind.PARCEL_DELIVERY -> 0xFF0A84FFL
        }
    }

    fun isDeliveryOrRideNotification(
        pkg: String,
        channelId: String?,
        category: String?,
        isOngoing: Boolean,
        hasProgress: Boolean,
        title: String,
        text: String,
        subText: String = "",
        extraTexts: List<String> = emptyList(),
        shortCriticalText: String = ""
    ): Boolean {
        val lowerPkg = pkg.lowercase()
        if (category == "call" || category == "navigation" || category == "transport" || category == "alarm") {
            return false
        }
        if (lowerPkg == "com.google.android.apps.maps" || lowerPkg == "com.waze") return false

        val allSources = (listOf(title, text, subText, shortCriticalText) + extraTexts)
            .filter { it.isNotBlank() }
        if (allSources.isEmpty() && !hasProgress) return false

        val combined = allSources.joinToString(" ")
        if (downloadTextRegex.containsMatchIn(combined) && !isDeliveryOrRidePackage(pkg)) {
            return false
        }

        val hasLiveStatus = liveStatusRegex.containsMatchIn(combined)
        val hasStrongPhrase = strongDeliveryOrRidePhraseRegex.containsMatchIn(combined)
        val hasOtpOrPlate = Regex("""\b(?:otp|pin)\s*[:#\-]?\s*\d{4,6}\b""", RegexOption.IGNORE_CASE).containsMatchIn(combined)

        // Always reject promotional / sale / offer-countdown notifications (e.g. Myntra/Flipkart/Amazon sales)
        // unless they carry an explicit delivery/cab tracking phrase or ride OTP.
        if (promoRejectRegex.containsMatchIn(combined) && !hasStrongPhrase && !hasOtpOrPlate) {
            return false
        }

        val knownApp = isDeliveryOrRidePackage(pkg)
        if (knownApp) {
            val isBroadShoppingApp = lowerPkg in setOf(
                "in.amazon.mshop.android.shopping",
                "com.amazon.mshop.android.shopping",
                "com.flipkart.android"
            )
            // Broad shopping apps (Amazon/Flipkart) must be live ongoing/progress/quick-delivery (e.g. Amazon Now / Minutes)
            // and explicitly carry live delivery status — never treat ordinary shopping alerts as tracking.
            if (isBroadShoppingApp) {
                val hasQuickCommerceHint = Regex("""\b(amazon\s*now|fresh|minutes|arriving\s+in|\d{1,2}\s*mins?\b|out\s+for\s+delivery|delivery\s+partner)\b""", RegexOption.IGNORE_CASE)
                    .containsMatchIn(combined)
                return (isOngoing || hasProgress || shortCriticalText.isNotBlank()) && (hasLiveStatus || hasQuickCommerceHint)
            }

            // Quick delivery (Blinkit, Zepto, bbnow, Swiggy, Zomato) & Cabs (Ola, Uber, Rapido):
            // Accept live ongoing/progress/Live Update notifications with status text, OR explicit
            // tracking phrases / ride OTPs (some apps like Uber post non-ongoing custom ride cards).
            val hasExplicitEta = Regex("""\b\d{1,2}\s*(?:mins?|minutes?)\b""", RegexOption.IGNORE_CASE)
                .containsMatchIn(combined)
            return ((isOngoing || hasProgress || shortCriticalText.isNotBlank()) && hasLiveStatus) ||
                hasStrongPhrase ||
                hasOtpOrPlate ||
                (lowerPkg in cabRidePackages && hasLiveStatus && hasExplicitEta)
        }

        // Unknown packages must explicitly look like live delivery/cab tracking AND carry progress/ongoing
        return (hasProgress || isOngoing) && hasStrongPhrase
    }

    fun parseDeliveryRide(
        pkg: String,
        appName: String,
        rawTitle: String,
        rawBody: String,
        rawSubText: String,
        extraTexts: List<String> = emptyList(),
        shortCriticalText: String = "",
        rawProgressPercent: Int? = null
    ): DeliveryRideParsedData {
        val mergedTexts = (listOf(rawTitle, rawBody, rawSubText) + extraTexts)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val combined = (mergedTexts + shortCriticalText).joinToString(" ")
        val kind = inferKind(pkg, combined)
        val combinedLower = combined.lowercase()

        val isDeliveredOrDone = Regex("""\b(order\s+delivered|delivered\s+to|has\s+been\s+delivered|trip\s+completed|ride\s+completed|dropped\s+off)\b""")
            .containsMatchIn(combinedLower) || combinedLower == "delivered"

        val isAtPickup = !isDeliveredOrDone && Regex(
            """\b(is\s+here|has\s+arrived|arrived\s+at|reached\s+pickup|has\s+reached|is\s+waiting|waiting\s+at|waiting\s+for\s+you|at\s+pickup|at\s+your\s+door)\b"""
        ).containsMatchIn(combinedLower)

        val etaText = extractEtaText(shortCriticalText, mergedTexts, isDeliveredOrDone, isAtPickup)
        val otpOrCodeText = extractOtpOrPlate(combined)

        val (stageIndex, stageLabels, fallbackProgress) = inferStageAndLabels(
            kind = kind,
            combinedLower = combinedLower,
            explicitProgress = rawProgressPercent,
            isCompleted = isDeliveredOrDone
        )

        val progress = (rawProgressPercent ?: fallbackProgress).coerceIn(0, 100)

        val cleanTitle = mergedTexts.firstOrNull { !it.equals(appName, ignoreCase = true) }
            ?: defaultHeadline(kind, stageIndex)

        val statusCandidates = mergedTexts.filterNot { candidate ->
            candidate.equals(cleanTitle, ignoreCase = true) ||
                candidate.equals(appName, ignoreCase = true) ||
                candidate.equals(etaText, ignoreCase = true)
        }
        val cleanStatus = statusCandidates.firstOrNull().orEmpty()

        return DeliveryRideParsedData(
            kind = kind,
            title = cleanTitle,
            statusText = cleanStatus,
            etaText = etaText,
            otpOrCodeText = otpOrCodeText,
            progressPercent = progress,
            currentStageIndex = stageIndex,
            stageLabels = stageLabels,
            isCompleted = isDeliveredOrDone || (rawProgressPercent != null && rawProgressPercent >= 100),
            accentColorHex = defaultAccentColorHex(kind)
        )
    }

    fun isSecondaryPinReminder(
        title: String,
        text: String,
        hasProgress: Boolean
    ): Boolean {
        if (hasProgress) return false
        val combined = "$title $text".lowercase()
        val looksLikePinOnly = Regex("""\b(?:use\s+pin|give\s+it\s+to\s+your\s+driver)\b""").containsMatchIn(combined)
        val hasRealTripInfo = Regex("""\b(pick\s*up\s+in|drop[\s-]*off|heading\s+to|\d{1,2}\s*mins?\b|\d{1,2}:\d{2})\b""").containsMatchIn(combined)
        return looksLikePinOnly && !hasRealTripInfo
    }

    private fun extractEtaText(
        shortCriticalText: String,
        texts: List<String>,
        isDeliveredOrDone: Boolean,
        isAtPickup: Boolean
    ): String {
        if (isDeliveredOrDone) return "Done"
        if (isAtPickup) return "Arrived"
        if (shortCriticalText.isNotBlank()) {
            return normalizeCompactEta(shortCriticalText)
        }

        val joined = texts.joinToString(" · ")
        val minMatch = Regex("""\b(\d{1,3})\s*(?:mins?|minutes?|m)\b""", RegexOption.IGNORE_CASE)
            .find(joined)
        if (minMatch != null) {
            return "${minMatch.groupValues[1]} min"
        }

        val timeMatch = Regex("""\b(?:by|at|arrive\s+by|eta|drop[\s-]*off\s+at)\s+(\d{1,2}:\d{2}(?:\s*[ap]m)?)\b""", RegexOption.IGNORE_CASE)
            .find(joined)
        if (timeMatch != null) {
            return timeMatch.groupValues[1].trim()
        }

        if (Regex("""\b(arrived|at\s+pickup|reached|at\s+your\s+door)\b""", RegexOption.IGNORE_CASE).containsMatchIn(joined)) {
            return "Arrived"
        }
        return ""
    }

    private fun normalizeCompactEta(raw: String): String {
        val trimmed = raw.trim()
        val m = Regex("""^(\d{1,3})\s*m(?:ins?)?$""", RegexOption.IGNORE_CASE).matchEntire(trimmed)
        return if (m != null) "${m.groupValues[1]} min" else trimmed.take(12)
    }

    fun extractPinCode(combined: String): String {
        val direct = Regex("""\b(?:otp|pin)\s*(?:for\s+this\s+trip)?\s*[:#\-]?\s*(\d{4,6})\b""", RegexOption.IGNORE_CASE)
            .find(combined)
        if (direct != null) {
            return "PIN ${direct.groupValues[1]}"
        }
        // Handle separated single-digit RemoteViews boxes (e.g. Uber: "PIN for this trip" "3" "4" "8" "7")
        val spaced = Regex("""\b(?:otp|pin)\b[^\d]{0,24}((?:\d\s+){3,5}\d)\b""", RegexOption.IGNORE_CASE)
            .find(combined)
        if (spaced != null) {
            val digits = spaced.groupValues[1].replace(Regex("""\s+"""), "")
            if (digits.length in 4..6) {
                return "PIN $digits"
            }
        }
        return ""
    }

    private fun extractOtpOrPlate(combined: String): String {
        val pin = extractPinCode(combined)
        if (pin.isNotEmpty()) return pin
        val plate = Regex("""\b([A-Z]{2}\s*\d{1,2}\s*[A-Z]{1,3}\s*\d{3,4})\b""")
            .find(combined)
        if (plate != null) {
            return plate.groupValues[1].replace(Regex("""\s+"""), "")
        }
        return ""
    }

    private fun inferStageAndLabels(
        kind: DeliveryRideKind,
        combinedLower: String,
        explicitProgress: Int?,
        isCompleted: Boolean
    ): Triple<Int, List<String>, Int> {
        return if (kind == DeliveryRideKind.CAB_RIDE) {
            val labels = listOf("Booked", "Arriving", "At Pickup", "On Trip")
            val textStage = when {
                isCompleted || Regex("""\b(trip\s+started|drop[\s-]*off|heading\s+to|en\s*route\s+to|on\s+your\s+way\s+to|in\s+progress|on\s+trip|dropping|destination)\b""")
                    .containsMatchIn(combinedLower) -> 3
                Regex("""\b(is\s+here|has\s+arrived|arrived\s+at|reached\s+pickup|has\s+reached|is\s+waiting|waiting\s+at|waiting\s+for\s+you|at\s+pickup)\b""")
                    .containsMatchIn(combinedLower) -> 2
                Regex("""\b(on\s+the\s+way|arriving|picking\s+up|pick\s*up\s+in|away|driver\s+is|captain\s+is)\b""")
                    .containsMatchIn(combinedLower) -> 1
                else -> null
            }
            val stage = textStage ?: progressToStage(explicitProgress, defaultStage = 1)
            val fallbackPct = when {
                isCompleted -> 100
                stage == 0 -> 20
                stage == 1 -> 50
                stage == 2 -> 75
                else -> 90
            }
            Triple(stage, labels, fallbackPct)
        } else {
            val labels = when (kind) {
                DeliveryRideKind.PARCEL_DELIVERY -> listOf("Ordered", "Shipped", "Out", "Delivered")
                DeliveryRideKind.GROCERY_DELIVERY -> listOf("Confirmed", "Packing", "On Way", "Arriving")
                else -> listOf("Confirmed", "Preparing", "On Way", "Arriving")
            }
            val textStage = when {
                isCompleted || Regex("""\b(arrived|at\s+your\s+door|doorstep|near\s+you|delivered|reaching\s+soon)\b""")
                    .containsMatchIn(combinedLower) -> 3
                Regex("""\b(out\s+for\s+delivery|on\s+the\s+way|on\s+way|picked\s+up|dispatched|rider|valet|delivery\s+partner)\b""")
                    .containsMatchIn(combinedLower) -> 2
                Regex("""\b(preparing|cooking|baking|packing|packed|kitchen|assigning|finding)\b""")
                    .containsMatchIn(combinedLower) -> 1
                Regex("""\b(confirmed|placed|accepted|received)\b""").containsMatchIn(combinedLower) -> 0
                else -> null
            }
            val stage = textStage ?: progressToStage(explicitProgress, defaultStage = 2)
            val fallbackPct = when {
                isCompleted -> 100
                stage == 0 -> 20
                stage == 1 -> 45
                stage == 2 -> 75
                else -> 94
            }
            Triple(stage, labels, fallbackPct)
        }
    }

    private fun progressToStage(progressPercent: Int?, defaultStage: Int): Int {
        val pct = progressPercent ?: return defaultStage
        return when {
            pct >= 88 -> 3
            pct >= 58 -> 2
            pct >= 28 -> 1
            else -> 0
        }
    }

    private fun defaultHeadline(kind: DeliveryRideKind, stageIndex: Int): String {
        return when (kind) {
            DeliveryRideKind.CAB_RIDE -> when (stageIndex) {
                0 -> "Ride confirmed"
                1 -> "Driver on the way"
                2 -> "Driver at pickup"
                else -> "On trip"
            }
            DeliveryRideKind.GROCERY_DELIVERY -> if (stageIndex <= 1) "Packing order" else "Order on the way"
            DeliveryRideKind.PARCEL_DELIVERY -> if (stageIndex <= 1) "Order shipped" else "Out for delivery"
            DeliveryRideKind.FOOD_DELIVERY -> when (stageIndex) {
                0 -> "Order confirmed"
                1 -> "Preparing your food"
                2 -> "Order on the way"
                else -> "Arriving soon"
            }
        }
    }
}
