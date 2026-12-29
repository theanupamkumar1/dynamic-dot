package com.dynamicisland.app.ui.island

import android.graphics.Bitmap
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dynamicisland.app.model.*

/**
 * Compact Pill View perfectly implementing the Nothing OS Dynamic Island Concept:
 * - Minimal, functional, and uniquely Nothing monochrome UI language
 * - Dot-matrix elements & waveforms
 * - Red accents (#D71921) and Green (#00D26A) accents
 * - Left Wing: Rich glyph badge / Album art / Turn arrow
 * - Center: Clear information text / Dot-matrix waveform
 * - Right Wing: Live Action Controls / Circular status indicators / Pause buttons
 */
@Composable
fun CompactPillView(
    task: IslandTask?,
    cutoutGapDp: Float = 32f,
    edgePaddingDp: Float = 5f,
    theme: IslandTheme = IslandTheme.REGULAR,
    dynamicWaveColor: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (task == null) return

    val nothingRed = Color(0xFFD71921)
    val nothingGreen = Color(0xFF00D26A)
    val defaultWaveGreen = Color(0xFF22C55E)
    val textFontFamily = if (theme == IslandTheme.NOTHING) FontFamily.Monospace else FontFamily.Default

    CompactCutoutPillLayout(
        cutoutGapDp = cutoutGapDp,
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = edgePaddingDp.coerceIn(2f, 20f).dp)
    ) {
        if (theme == IslandTheme.NOTHING) {
            NothingCompactPillContent(task = task, cutoutGapDp = cutoutGapDp)
            return@CompactCutoutPillLayout
        }
        when (task) {
            // 1. MUSIC & MEDIA PLAYBACK (AUTHENTIC APPLE iOS DYNAMIC ISLAND LOOK)
            is MediaTask -> {
                val waveColor = if (dynamicWaveColor && task.accentColor != null) {
                    Color(task.accentColor)
                } else {
                    defaultWaveGreen
                }
                // Left Wing: Album Artwork or Apple Music Note
                Box(
                    modifier = Modifier.wrapContentSize(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (task.albumArt != null) {
                        Image(
                            bitmap = task.albumArt.asImageBitmap(),
                            contentDescription = "Album Art",
                            modifier = Modifier
                                .size(21.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(0.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(21.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFFFF2D55), Color(0xFFFA233B)))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.MusicNote,
                                contentDescription = "Music",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                // Center: Protected Camera Notch Cutout Gap (empty space so camera isn't obstructed)
                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                // Right Wing: Rhythm-Reactive Apple Animated Equalizer Bars
                Box(
                    modifier = Modifier.wrapContentSize(),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    AudioVisualizerView(
                        isPlaying = task.isPlaying,
                        barColor = waveColor,
                        theme = theme,
                        width = 18.dp,
                        height = 14.dp
                    )
                }
            }

            // 2. INCOMING & ONGOING CALLS (Left = Teams Icon / Caller Photo/Avatar, Right = Call Icon / Live Duration)
            is CallTask -> {
                val isTeams = task.appName.contains("teams", ignoreCase = true) || task.packageName.contains("teams", ignoreCase = true)
                val callAccent = if (isTeams) Color(task.accentColor ?: 0xFF7B83EBL) else nothingGreen
                if (isTeams && task.appIcon != null) {
                    Image(
                        bitmap = task.appIcon.asImageBitmap(),
                        contentDescription = task.appName.ifBlank { "Teams" },
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .border(0.8.dp, callAccent.copy(alpha = 0.8f), CircleShape)
                    )
                } else if (isTeams) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(callAccent.copy(alpha = 0.28f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = "Teams",
                            tint = callAccent,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                } else if (task.callerPhoto != null) {
                    Image(
                        bitmap = task.callerPhoto.asImageBitmap(),
                        contentDescription = task.callerName,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .border(0.8.dp, callAccent.copy(alpha = 0.7f), CircleShape)
                    )
                } else {
                    val initial = task.callerName
                        .firstOrNull { it.isLetterOrDigit() }
                        ?.uppercaseChar()
                        ?.toString()
                        ?: "C"
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(callAccent.copy(alpha = 0.24f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initial,
                            color = callAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                if (task.isIncoming) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(callAccent.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Call,
                            contentDescription = "Incoming Call",
                            tint = callAccent,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                } else {
                    Text(
                        text = formatPillClock(task.durationSeconds),
                        color = callAccent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = textFontFamily,
                        style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                }
            }

            // 3. TIMER / STOPWATCH (Icon + Live MM:SS flanking cutout)
            is TimerTask -> {
                val accent = if (task.isStopwatch) Color(0xFF0A84FF) else Color(0xFFFF9F0A)
                Icon(
                    imageVector = if (task.isStopwatch) Icons.Default.Timer else Icons.Default.HourglassEmpty,
                    contentDescription = if (task.isStopwatch) "Stopwatch" else "Timer",
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                Text(
                    text = formatPillClock(task.remainingSeconds),
                    color = if (task.isRunning) accent else Color.White.copy(alpha = 0.65f),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = textFontFamily,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            }

            // 4. NAVIGATION / MAPS (Turn Direction + Real Distance / Maps Logo flanking cutout)
            is NavigationTask -> {
                val maneuverBmp = task.maneuverBitmap
                if (maneuverBmp != null && !maneuverBmp.isRecycled) {
                    Image(
                        bitmap = maneuverBmp.asImageBitmap(),
                        contentDescription = "Maneuver",
                        colorFilter = if (task.tintManeuverWhite) ColorFilter.tint(Color.White) else null,
                        modifier = Modifier.size(19.dp)
                    )
                } else {
                    Icon(
                        imageVector = when (task.direction) {
                            NavDirection.TURN_LEFT, NavDirection.TURN_SLIGHT_LEFT -> Icons.Default.TurnLeft
                            NavDirection.TURN_RIGHT, NavDirection.TURN_SLIGHT_RIGHT -> Icons.Default.TurnRight
                            NavDirection.U_TURN -> Icons.Default.UTurnLeft
                            NavDirection.ROUNDABOUT -> Icons.Default.Refresh
                            NavDirection.DESTINATION -> Icons.Default.Flag
                            NavDirection.STRAIGHT -> Icons.Default.Straight
                        },
                        contentDescription = "Maneuver",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                val navRightText = task.distanceText.ifBlank { compactNavEta(task.etaText) }
                if (navRightText.isNotBlank()) {
                    Text(
                        text = navRightText,
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0A84FF).copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Navigation,
                            contentDescription = "Navigation",
                            tint = Color(0xFF0A84FF),
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            }

            // 5. VOICE RECORDING (Pulsing Red Dot + Live Waveform flanking cutout)
            is VoiceRecordingTask -> {
                val transition = rememberInfiniteTransition(label = "rec_pulse")
                val alpha by transition.animateFloat(
                    initialValue = 0.4f,
                    targetValue = 1.0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(600, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "rec_alpha"
                )
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(nothingRed.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(nothingRed.copy(alpha = alpha))
                    )
                }

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                Text(
                    text = formatPillClock(task.durationSeconds),
                    color = if (task.isRecording) nothingRed else Color.White.copy(alpha = 0.7f),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = textFontFamily,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            }

            // 6. CHARGING ALERT (Bolt/Alert Icon + Circular Progress Arc flanking cutout)
            is ChargingAlert -> {
                val batteryColor = when {
                    task.isLowBattery -> Color(0xFFEF4444)
                    task.isFullyCharged -> Color(0xFF3B82F6)
                    else -> Color(0xFF30D158)
                }
                Icon(
                    imageVector = if (task.isLowBattery) Icons.Default.BatteryAlert else Icons.Default.Bolt,
                    contentDescription = "Battery Alert",
                    tint = batteryColor,
                    modifier = Modifier.size(17.dp)
                )

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                Canvas(modifier = Modifier.size(18.dp)) {
                    val strokeW = 2.5.dp.toPx()
                    drawCircle(
                        color = Color(0xFF262A38),
                        style = Stroke(strokeW)
                    )
                    drawArc(
                        color = batteryColor,
                        startAngle = -90f,
                        sweepAngle = ((task.batteryPercent / 100f).coerceIn(0f, 1f)) * 360f,
                        useCenter = false,
                        style = Stroke(strokeW, cap = StrokeCap.Round)
                    )
                }
            }

            // 7. EARBUDS CONNECTED (Headphones Icon + Honest Battery Ring or Connected Dot)
            is EarbudsTask -> {
                Icon(
                    imageVector = Icons.Default.Headphones,
                    contentDescription = "Earbuds",
                    tint = Color.White,
                    modifier = Modifier.size(17.dp)
                )

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                val knownBattery = task.overallBattery
                    ?: listOfNotNull(task.leftBattery, task.rightBattery)
                        .takeIf { it.isNotEmpty() }
                        ?.average()
                        ?.toInt()
                if (knownBattery != null) {
                    val pct = (knownBattery / 100f).coerceIn(0f, 1f)
                    Canvas(modifier = Modifier.size(18.dp)) {
                        val strokeW = 2.5.dp.toPx()
                        drawCircle(color = Color(0xFF262A38), style = Stroke(strokeW))
                        drawArc(
                            color = Color(0xFF30D158),
                            startAngle = -90f,
                            sweepAngle = pct * 360f,
                            useCenter = false,
                            style = Stroke(strokeW, cap = StrokeCap.Round)
                        )
                    }
                } else {
                    PillStatusDot(color = Color(0xFF30D158))
                }
            }

            // 8. HOTSPOT / TETHERING (Hotspot Icon + Connected Device Count flanking cutout)
            is HotspotTask -> {
                val deviceCount = task.connectedDevices
                Icon(
                    imageVector = Icons.Default.Link,
                    contentDescription = "Hotspot",
                    tint = Color(0xFF30D158),
                    modifier = Modifier.size(17.dp)
                )

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                if (deviceCount != null) {
                    Text(
                        text = "$deviceCount",
                        color = Color(0xFF30D158),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = textFontFamily,
                        style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                } else {
                    PillStatusDot(color = Color(0xFF30D158))
                }
            }

            // 9. SILENT / VIBRATE / RING MODE ALERTS (Icon flanking cutout, zero "Silent mode" text)
            is RingerAlert -> {
                val ringerColor = when (task.state) {
                    RingerState.SILENT -> nothingRed
                    RingerState.VIBRATE -> Color(0xFFFF9F0A)
                    RingerState.RING -> nothingGreen
                }
                val ringerIcon = when (task.state) {
                    RingerState.SILENT -> Icons.Default.NotificationsOff
                    RingerState.VIBRATE -> Icons.Default.Vibration
                    RingerState.RING -> Icons.Default.NotificationsActive
                }
                Icon(
                    imageVector = ringerIcon,
                    contentDescription = "Ringer Mode",
                    tint = ringerColor,
                    modifier = Modifier.size(16.dp)
                )

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                PillStatusDot(color = ringerColor)
            }

            // 10. FACE / FINGERPRINT UNLOCK (Animated Face or Fingerprint + Animated Padlock flanking cutout)
            is FaceUnlockAlert -> {
                if (task.unlockMethod == UnlockMethod.FINGERPRINT) {
                    AnimatedFingerprintIcon(
                        isUnlocking = task.isUnlocking,
                        isError = task.isError,
                        theme = theme,
                        sizeDp = 20.dp
                    )
                } else {
                    RadialRingFaceIcon(
                        isUnlocking = task.isUnlocking,
                        isError = task.isError,
                        theme = theme,
                        sizeDp = 20.dp
                    )
                }

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                AnimatedApplePadlock(
                    isUnlocking = task.isUnlocking,
                    isError = task.isError,
                    theme = theme,
                    sizeDp = 18.dp
                )
            }

            // 11. DO NOT DISTURB (Moon Badge + DoNotDisturb Icon flanking cutout)
            is DndAlert -> {
                Icon(
                    imageVector = Icons.Default.DarkMode,
                    contentDescription = "DND",
                    tint = Color(0xFF5E5CE6),
                    modifier = Modifier.size(16.dp)
                )

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                PillStatusDot(color = if (task.isEnabled) Color(0xFF5E5CE6) else Color(0xFF52525B))
            }

            // 12. FLIGHT MODE (Orange Airplane Icon + Amber Dot flanking cutout)
            is FlightModeAlert -> {
                Icon(
                    imageVector = Icons.Default.AirplanemodeActive,
                    contentDescription = "Flight",
                    tint = Color(0xFFFF9F0A),
                    modifier = Modifier.size(16.dp)
                )

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                PillStatusDot(color = if (task.isEnabled) Color(0xFFFF9F0A) else Color(0xFF52525B))
            }

            // 13. BLUETOOTH CONNECTED / DISCONNECTED (Bluetooth Icon + Green/Red Dot flanking cutout)
            is BluetoothAlert -> {
                val btTint = if (task.isConnected) Color(0xFF0A84FF) else Color(0xFF9CA3AF)
                val dotColor = if (task.isConnected) Color(0xFF30D158) else nothingRed
                Icon(
                    imageVector = if (task.isConnected) Icons.Default.Bluetooth else Icons.Default.BluetoothDisabled,
                    contentDescription = "Bluetooth",
                    tint = btTint,
                    modifier = Modifier.size(16.dp)
                )

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                PillStatusDot(color = dotColor)
            }

            // 14. SCREENSHOT SAVED (Screenshot Icon + Mini Preview flanking cutout)
            is ScreenshotAlert -> {
                Icon(
                    imageVector = Icons.Default.Screenshot,
                    contentDescription = "Screenshot",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                if (task.thumbnail != null) {
                    Image(
                        bitmap = task.thumbnail.asImageBitmap(),
                        contentDescription = "Preview",
                        modifier = Modifier
                            .size(18.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.White.copy(alpha = 0.28f))
                    )
                }
            }

            // 16b. LIVE DELIVERY & CAB / RIDE TRACKING (Vehicle/Courier Badge + ETA / Progress flanking cutout)
            is DeliveryRideTask -> {
                val accent = deliveryRideAccent(task)
                Icon(
                    imageVector = deliveryRideIcon(task.kind),
                    contentDescription = task.appName.ifBlank { "Delivery / Ride" },
                    tint = accent,
                    modifier = Modifier.size(17.dp)
                )

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                val rightLabel = deliveryRideCompactLabel(task)
                if (rightLabel.isNotBlank()) {
                    Text(
                        text = rightLabel,
                        color = accent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = textFontFamily,
                        style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                } else {
                    val pct = (task.progressPercent ?: ((task.currentStageIndex + 1) * 25)).coerceIn(0, 100)
                    Canvas(modifier = Modifier.size(18.dp)) {
                        val strokeW = 2.5.dp.toPx()
                        drawCircle(color = Color(0xFF262A38), style = Stroke(strokeW))
                        drawArc(
                            color = accent,
                            startAngle = -90f,
                            sweepAngle = (pct / 100f) * 360f,
                            useCenter = false,
                            style = Stroke(strokeW, cap = StrokeCap.Round)
                        )
                    }
                }
            }

            // 16. DOWNLOAD / TRANSFER PROGRESS (Progress Ring + % flanking cutout)
            is ProgressTask -> {
                Canvas(modifier = Modifier.size(18.dp)) {
                    val strokeW = 2.5.dp.toPx()
                    drawCircle(color = Color(0xFF262A38), style = Stroke(strokeW))
                    drawArc(
                        color = Color(0xFF4DA3FF),
                        startAngle = -90f,
                        sweepAngle = ((task.progressPercent / 100f).coerceIn(0f, 1f)) * 360f,
                        useCenter = false,
                        style = Stroke(strokeW, cap = StrokeCap.Round)
                    )
                }

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                Text(
                    text = "${task.progressPercent}%",
                    color = Color(0xFF4DA3FF),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = textFontFamily,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            }

            // 17. FLASHLIGHT ALERT (Flashlight Icon + Amber Dot flanking cutout)
            is FlashlightAlert -> {
                Icon(
                    imageVector = if (task.isEnabled) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                    contentDescription = "Flashlight",
                    tint = if (task.isEnabled) Color(0xFFFFD60A) else Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.size(16.dp)
                )

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(if (task.isEnabled) Color(0xFFFFD60A) else Color.White.copy(alpha = 0.3f))
                )
            }

            // 15. NOTIFICATION TOAST (Default Pill Position: Left = Avatar/Relevant Icon, Center = Cutout Gap, Right = App Icon)
            is NotificationTask -> {
                val notifAccent = task.accentColor?.let { Color(it) } ?: Color(0xFF30D158)

                // Left Wing: Contact Photo / Distinct Avatar (if different from app icon),
                // otherwise a crisp text-message icon — never duplicating the right-side app logo.
                Box(
                    modifier = Modifier.wrapContentSize(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (task.largeIcon != null) {
                        Image(
                            bitmap = task.largeIcon.asImageBitmap(),
                            contentDescription = "Avatar",
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .border(0.5.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                        )
                    } else {
                        val isChatNotif = task.replyActionIntent != null || task.actions.any {
                            val t = it.title.lowercase()
                            t.contains("reply") || t.contains("mark as read") || t.contains("mark read")
                        }
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(notifAccent.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isChatNotif) Icons.Default.Sms else Icons.Default.Notifications,
                                contentDescription = if (isChatNotif) "Message" else "Notification",
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }

                // Protected black camera punch-hole bridge
                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                // Right Wing: App Icon
                Box(
                    modifier = Modifier.wrapContentSize(),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    if (task.appIcon != null) {
                        Image(
                            bitmap = task.appIcon.asImageBitmap(),
                            contentDescription = task.appName,
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(notifAccent.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ChatBubble,
                                contentDescription = task.appName,
                                tint = notifAccent,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }
                }
            }

            is WifiAlert -> {
                Icon(
                    imageVector = if (task.isConnected) Icons.Default.Wifi else Icons.Default.WifiOff,
                    contentDescription = "Wi-Fi",
                    tint = if (task.isConnected) Color(0xFF30D158) else Color(0xFFA1A1AA),
                    modifier = Modifier.size(17.dp)
                )

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                PillStatusDot(color = if (task.isConnected) Color(0xFF30D158) else Color(0xFF52525B))
            }

            is CalibrationTask -> {
                if (task.showEdgePaddingPreview) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFC84B31).copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Left Preview",
                            tint = Color(0xFFC84B31),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(cutoutGapDp.dp))
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF30D158).copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = "Right Preview",
                            tint = Color(0xFF30D158),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            else -> {
                Spacer(modifier = Modifier.width(1.dp))
            }
        }
    }
}

@Composable
private fun PillStatusDot(
    color: Color,
    dotSize: androidx.compose.ui.unit.Dp = 8.dp,
    slotSize: androidx.compose.ui.unit.Dp = 18.dp
) {
    Box(
        modifier = Modifier.size(slotSize),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(dotSize)
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
private fun CompactCutoutPillLayout(
    cutoutGapDp: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(
        content = content,
        modifier = modifier
    ) { measurables, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val gapPx = cutoutGapDp.dp.roundToPx().coerceAtMost(w)
        val wingMaxW = ((w - gapPx) / 2).coerceAtLeast(0)
        val childConstraints = constraints.copy(
            minWidth = 0,
            maxWidth = wingMaxW,
            minHeight = 0
        )
        val placeables = measurables.map { it.measure(childConstraints) }
        layout(w, h) {
            if (placeables.size >= 3) {
                val left = placeables[0]
                val right = placeables[placeables.lastIndex]
                val gapLeft = ((w - gapPx) / 2).coerceAtLeast(0)
                val gapRight = (gapLeft + gapPx).coerceAtMost(w)
                val leftX = 0.coerceAtMost((gapLeft - left.width).coerceAtLeast(0))
                val rightX = (w - right.width).coerceAtLeast(gapRight.coerceAtMost(w))
                left.placeRelative(leftX, (h - left.height) / 2)
                right.placeRelative(rightX, (h - right.height) / 2)
            } else {
                var x = 0
                placeables.forEach { p ->
                    p.placeRelative(x, (h - p.height) / 2)
                    x += p.width
                }
            }
        }
    }
}

internal fun formatPillClock(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val mins = safe / 60L
    val secs = safe % 60L
    return String.format("%d:%02d", mins, secs)
}

internal fun compactNavEta(etaRaw: String): String {
    val t = etaRaw.trim()
    if (t.isEmpty()) return ""
    Regex("""\b(\d+\s*(?:min|hr|h))\b""", RegexOption.IGNORE_CASE).find(t)?.let {
        return it.groupValues[1].replace(Regex("""\s+"""), " ")
    }
    Regex("""\b(\d{1,2}:\d{2}(?:\s*[ap]m)?)\b""", RegexOption.IGNORE_CASE).find(t)?.let {
        return it.groupValues[1].replace(Regex("""\s+"""), "")
    }
    return t.take(8)
}

internal fun deliveryRideIcon(kind: DeliveryRideKind): androidx.compose.ui.graphics.vector.ImageVector {
    return when (kind) {
        DeliveryRideKind.CAB_RIDE -> Icons.Default.LocalTaxi
        DeliveryRideKind.FOOD_DELIVERY -> Icons.Default.DeliveryDining
        DeliveryRideKind.GROCERY_DELIVERY -> Icons.Default.ShoppingBag
        DeliveryRideKind.PARCEL_DELIVERY -> Icons.Default.LocalShipping
    }
}

internal fun deliveryRideAccent(task: DeliveryRideTask): Color {
    return task.accentColor?.let { Color(it) } ?: when (task.kind) {
        DeliveryRideKind.CAB_RIDE -> Color(0xFF00D26A)
        DeliveryRideKind.FOOD_DELIVERY -> Color(0xFFFF6B00)
        DeliveryRideKind.GROCERY_DELIVERY -> Color(0xFF22C55E)
        DeliveryRideKind.PARCEL_DELIVERY -> Color(0xFF0A84FF)
    }
}

internal fun deliveryRideCompactLabel(task: DeliveryRideTask): String {
    return task.etaText.ifBlank {
        task.otpOrCodeText.ifBlank {
            task.stageLabels.getOrNull(task.currentStageIndex).orEmpty()
        }
    }.trim()
}

internal fun deliveryRideTagLabel(task: DeliveryRideTask): String {
    val fallbackType = when (task.kind) {
        DeliveryRideKind.CAB_RIDE -> "LIVE RIDE"
        DeliveryRideKind.FOOD_DELIVERY -> "FOOD DELIVERY"
        DeliveryRideKind.GROCERY_DELIVERY -> "EXPRESS ORDER"
        DeliveryRideKind.PARCEL_DELIVERY -> "PARCEL"
    }
    return if (task.appName.isNotBlank()) "${task.appName.uppercase()} · $fallbackType" else fallbackType
}

/**
 * Nothing OS Dot-Matrix & Monochrome Compact Pills (matching Section 01-04 specs)
 */
@Composable
private fun NothingCompactPillContent(
    task: IslandTask,
    cutoutGapDp: Float
) {
    when (task) {
        // 01. MUSIC (Album Cover + Standard Bar Waveform in Crisp White)
        is MediaTask -> {
            if (task.albumArt != null) {
                Image(
                    bitmap = task.albumArt.asImageBitmap(),
                    contentDescription = "Album Art",
                    modifier = Modifier
                        .size(21.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .border(0.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(21.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFFFF2D55), Color(0xFFFA233B)))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = "Music",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            AudioVisualizerView(
                isPlaying = task.isPlaying,
                barColor = Color.White,
                theme = IslandTheme.REGULAR,
                width = 18.dp,
                height = 14.dp
            )
        }

        // 02. CALL (Teams Icon + Accent Duration, or Caller Profile Photo / Initial Avatar + Status)
        is CallTask -> {
            val isTeams = task.appName.contains("teams", ignoreCase = true) || task.packageName.contains("teams", ignoreCase = true)
            val callAccent = if (isTeams) Color(task.accentColor ?: 0xFF7B83EBL) else NothingRed
            if (isTeams && task.appIcon != null) {
                Image(
                    bitmap = task.appIcon.asImageBitmap(),
                    contentDescription = task.appName.ifBlank { "Teams" },
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .border(1.dp, callAccent, CircleShape)
                )
            } else if (isTeams) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(callAccent.copy(alpha = 0.24f))
                        .border(1.dp, callAccent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = "Teams",
                        tint = callAccent,
                        modifier = Modifier.size(13.dp)
                    )
                }
            } else if (task.callerPhoto != null) {
                Image(
                    bitmap = task.callerPhoto.asImageBitmap(),
                    contentDescription = task.callerName,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .border(1.dp, NothingRed, CircleShape)
                )
            } else {
                val initial = task.callerName
                    .firstOrNull { it.isLetterOrDigit() }
                    ?.uppercaseChar()
                    ?.toString()
                    ?: "C"
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF18181B))
                        .border(1.dp, NothingRed, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initial,
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = DotoFontFamily
                    )
                }
            }
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            if (task.isIncoming) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = "Incoming Call",
                        tint = Color.Black,
                        modifier = Modifier.size(11.dp)
                    )
                }
            } else {
                Text(
                    text = formatPillClock(task.durationSeconds),
                    color = if (isTeams) callAccent else Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = DotoFontFamily,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            }
        }

        // 03. TIMER / STOPWATCH (Red Hourglass + Thick White Doto MM:SS)
        is TimerTask -> {
            Icon(
                imageVector = if (task.isStopwatch) Icons.Default.Timer else Icons.Default.HourglassEmpty,
                contentDescription = if (task.isStopwatch) "Stopwatch" else "Timer",
                tint = NothingRed,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            Text(
                text = formatPillClock(task.remainingSeconds),
                color = if (task.isRunning) Color.White else Color(0xFFA1A1AA),
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = DotoFontFamily,
                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }

        // 03b. MAPS / NAVIGATION (Crisp Turn Arrow + Doto Distance "200 m")
        is NavigationTask -> {
            val maneuverBmp = task.maneuverBitmap
            if (maneuverBmp != null && !maneuverBmp.isRecycled) {
                Image(
                    bitmap = maneuverBmp.asImageBitmap(),
                    contentDescription = "Maneuver",
                    colorFilter = if (task.tintManeuverWhite) ColorFilter.tint(NothingRed) else null,
                    modifier = Modifier.size(17.dp)
                )
            } else {
                Icon(
                    imageVector = when (task.direction) {
                        NavDirection.TURN_LEFT, NavDirection.TURN_SLIGHT_LEFT -> Icons.Default.TurnLeft
                        NavDirection.TURN_RIGHT, NavDirection.TURN_SLIGHT_RIGHT -> Icons.Default.TurnRight
                        NavDirection.U_TURN -> Icons.Default.UTurnLeft
                        NavDirection.ROUNDABOUT -> Icons.Default.Refresh
                        NavDirection.DESTINATION -> Icons.Default.Flag
                        NavDirection.STRAIGHT -> Icons.Default.Straight
                    },
                    contentDescription = "Navigation",
                    tint = NothingRed,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            val navRightText = task.distanceText.ifBlank { compactNavEta(task.etaText) }
            if (navRightText.isNotBlank()) {
                Text(
                    text = navRightText,
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = DotoFontFamily,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            } else {
                PillStatusDot(color = Color.White, dotSize = 9.dp)
            }
        }

        // 03c. DELIVERY / CAB RIDE (Icon + ETA in Nothing Red)
        is DeliveryRideTask -> {
            Icon(
                imageVector = deliveryRideIcon(task.kind),
                contentDescription = task.appName.ifBlank { "Delivery" },
                tint = NothingRed,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            Text(
                text = deliveryRideCompactLabel(task).ifBlank { "${task.progressPercent ?: 50}%" },
                color = Color.White,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = DotoFontFamily,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }

        // 04a. SCREEN / VOICE RECORDING (Red Dot + Red Doto 0:43)
        is VoiceRecordingTask -> {
            val alpha = if (task.isRecording) {
                val tr = rememberInfiniteTransition(label = "n_rec")
                val a by tr.animateFloat(1f, 0.25f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "nr")
                a
            } else 0.45f
            PillStatusDot(color = NothingRed.copy(alpha = alpha), dotSize = 9.dp, slotSize = 20.dp)
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            Text(
                text = formatPillClock(task.durationSeconds),
                color = Color.White,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = DotoFontFamily,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }

        // 04b. FACE / FINGERPRINT UNLOCK (Radial Ring Vector Face or Fingerprint + Animated Padlock)
        is FaceUnlockAlert -> {
            if (task.unlockMethod == UnlockMethod.FINGERPRINT) {
                AnimatedFingerprintIcon(
                    isUnlocking = task.isUnlocking,
                    isError = task.isError,
                    theme = IslandTheme.NOTHING,
                    sizeDp = 20.dp
                )
            } else {
                RadialRingFaceIcon(
                    isUnlocking = task.isUnlocking,
                    isError = task.isError,
                    theme = IslandTheme.NOTHING,
                    sizeDp = 20.dp
                )
            }
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            AnimatedApplePadlock(
                isUnlocking = task.isUnlocking,
                isError = task.isError,
                theme = IslandTheme.NOTHING,
                sizeDp = 18.dp
            )
        }

        // 02a. CHARGING (Bolt + Doto 78%)
        is ChargingAlert -> {
            Icon(
                imageVector = if (task.isLowBattery) Icons.Default.BatteryAlert else Icons.Default.Bolt,
                contentDescription = "Charging",
                tint = if (task.isLowBattery || task.isFastCharging) NothingRed else NothingRed,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            Text(
                text = "${task.batteryPercent}%",
                color = Color.White,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = DotoFontFamily,
                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }

        // 02b. EARBUDS (White Headphones + Dotted Battery Arc)
        is EarbudsTask -> {
            Icon(
                imageVector = Icons.Default.Headphones,
                contentDescription = "Earbuds",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            val batt = task.overallBattery ?: listOfNotNull(task.leftBattery, task.rightBattery).takeIf { it.isNotEmpty() }?.average()?.toInt()
            if (batt != null) {
                Text(
                    text = "$batt%",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = DotoFontFamily,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            } else {
                PillStatusDot(color = Color.White)
            }
        }

        // 04c. HOTSPOT (Red Link + White Doto Count when available)
        is HotspotTask -> {
            val deviceCount = task.connectedDevices
            Icon(
                imageVector = Icons.Default.Link,
                contentDescription = "Hotspot",
                tint = NothingRed,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            if (deviceCount != null) {
                Text(
                    text = "$deviceCount",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = DotoFontFamily,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            } else {
                PillStatusDot(color = Color.White)
            }
        }

        // 04d. FOCUS / DND (Moon + "FOCUS")
        is DndAlert -> {
            Icon(
                imageVector = Icons.Default.DarkMode,
                contentDescription = "Focus",
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            Text(
                text = if (task.isEnabled) "FOCUS" else "OFF",
                color = if (task.isEnabled) Color.White else Color(0xFFA1A1AA),
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }

        // 02e. RINGER / GLYPH (Icon + Red Dot)
        is RingerAlert -> {
            val ringerAccent = if (task.state == RingerState.SILENT) NothingRed else NothingRed
            Icon(
                imageVector = when (task.state) {
                    RingerState.SILENT -> Icons.Default.NotificationsOff
                    RingerState.VIBRATE -> Icons.Default.Vibration
                    RingerState.RING -> Icons.Default.NotificationsActive
                },
                contentDescription = "Ringer",
                tint = ringerAccent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            PillStatusDot(color = ringerAccent)
        }

        // 04f. FILE / PROGRESS (Circular Progress Ring + Red Doto 64%)
        is ProgressTask -> {
            Canvas(modifier = Modifier.size(18.dp)) {
                val strokeW = 2.4.dp.toPx()
                drawCircle(color = Color(0xFF3F3F46), style = Stroke(strokeW))
                drawArc(
                    color = Color.White,
                    startAngle = -90f,
                    sweepAngle = ((task.progressPercent / 100f).coerceIn(0f, 1f)) * 360f,
                    useCenter = false,
                    style = Stroke(strokeW, cap = StrokeCap.Round)
                )
            }
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            Text(
                text = "${task.progressPercent}%",
                color = Color.White,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = DotoFontFamily,
                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }

        is BluetoothAlert -> {
            Icon(
                imageVector = if (task.isConnected) Icons.Default.Bluetooth else Icons.Default.BluetoothDisabled,
                contentDescription = "Bluetooth",
                tint = Color.White,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            PillStatusDot(color = Color.White)
        }

        is FlashlightAlert -> {
            Icon(
                imageVector = if (task.isEnabled) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                contentDescription = "Torch",
                tint = if (task.isEnabled) NothingRed else Color(0xFFA1A1AA),
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            PillStatusDot(color = if (task.isEnabled) Color.White else Color(0xFF3F3F46))
        }

        is WifiAlert -> {
            Icon(
                imageVector = if (task.isConnected) Icons.Default.Wifi else Icons.Default.WifiOff,
                contentDescription = "Wi-Fi",
                tint = if (task.isConnected) Color(0xFF30D158) else Color.White,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            PillStatusDot(color = if (task.isConnected) Color(0xFF30D158) else Color.White)
        }

        is FlightModeAlert -> {
            Icon(
                imageVector = Icons.Default.AirplanemodeActive,
                contentDescription = "Flight",
                tint = NothingRed,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            PillStatusDot(color = Color.White)
        }

        is ScreenshotAlert -> {
            Icon(
                imageVector = Icons.Default.Screenshot,
                contentDescription = "Screenshot",
                tint = Color.White,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .border(1.dp, NothingRed, RoundedCornerShape(4.dp))
            )
        }

        is NotificationTask -> {
            if (task.largeIcon != null) {
                Image(
                    bitmap = task.largeIcon.asImageBitmap(),
                    contentDescription = "Avatar",
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .border(1.dp, Color(0xFF2E2E2E), CircleShape)
                )
            } else {
                val isChatNotif = task.replyActionIntent != null || task.actions.any {
                    val t = it.title.lowercase()
                    t.contains("reply") || t.contains("mark as read") || t.contains("mark read")
                }
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isChatNotif) Icons.Default.Sms else Icons.Default.Notifications,
                        contentDescription = if (isChatNotif) "Message" else "Notification",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            if (task.appIcon != null) {
                Image(
                    bitmap = task.appIcon.asImageBitmap(),
                    contentDescription = task.appName,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                )
            } else {
                Icon(
                    imageVector = Icons.Default.ChatBubbleOutline,
                    contentDescription = task.appName,
                    tint = NothingRed,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        is CalibrationTask -> {
            if (task.showEdgePaddingPreview) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(NothingRed.copy(alpha = 0.24f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = "Left Preview",
                        tint = NothingRed,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Spacer(modifier = Modifier.width(cutoutGapDp.dp))
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = "Right Preview",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }

        else -> {
            Spacer(modifier = Modifier.width(1.dp))
        }
    }
}

/**
 * Condensed icon + micro-indicator center pill used when Dual or Triple Split is active,
 * freeing horizontal space so side bubbles stay clear of status bar icons.
 */
@Composable
private fun CompactMultiSplitCenterContent(
    task: IslandTask,
    theme: IslandTheme,
    dynamicWaveColor: Boolean
) {
    val isNothing = theme == IslandTheme.NOTHING
    val nothingRed = Color(0xFFD71921)
    val accent = when (task) {
        is MediaTask -> if (dynamicWaveColor && task.accentColor != null) Color(task.accentColor)
            else if (isNothing) nothingRed else Color(0xFF22C55E)
        is CallTask -> if (isNothing) nothingRed else Color(0xFF22C55E)
        is TimerTask -> if (isNothing) nothingRed else Color(0xFFFF9F0A)
        is NavigationTask -> if (isNothing) nothingRed else Color(0xFF3B82F6)
        is DeliveryRideTask -> if (isNothing) nothingRed else Color(0xFFF97316)
        is ChargingAlert -> if (isNothing) Color(0xFF00D26A) else Color(0xFF22C55E)
        else -> if (isNothing) nothingRed else Color(0xFF60A5FA)
    }

    // Left Wing: compact icon or artwork
    Box(modifier = Modifier.wrapContentSize(), contentAlignment = Alignment.CenterStart) {
        when {
            task is MediaTask && task.albumArt != null -> {
                Image(
                    bitmap = task.albumArt.asImageBitmap(),
                    contentDescription = "Media",
                    modifier = Modifier
                        .size(18.dp)
                        .clip(if (isNothing) CircleShape else RoundedCornerShape(5.dp))
                )
            }
            task is NotificationTask && task.appIcon != null -> {
                Image(
                    bitmap = task.appIcon.asImageBitmap(),
                    contentDescription = task.appName,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                )
            }
            else -> {
                val icon = when (task) {
                    is MediaTask -> Icons.Default.MusicNote
                    is CallTask -> Icons.Default.Call
                    is TimerTask -> Icons.Default.Timer
                    is NavigationTask -> Icons.Default.Navigation
                    is DeliveryRideTask -> deliveryRideIcon(task.kind)
                    is ChargingAlert -> Icons.Default.Bolt
                    is EarbudsTask -> Icons.Default.Headphones
                    is VoiceRecordingTask -> Icons.Default.Mic
                    else -> Icons.Default.Notifications
                }
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }

    // Right Wing: micro equalizer or status dot
    Box(modifier = Modifier.wrapContentSize(), contentAlignment = Alignment.CenterEnd) {
        if (task is MediaTask) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(2.5.dp).height(6.dp).clip(CircleShape).background(accent))
                Box(Modifier.width(2.5.dp).height(11.dp).clip(CircleShape).background(accent))
                Box(Modifier.width(2.5.dp).height(7.dp).clip(CircleShape).background(accent))
            }
        } else {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
        }
    }
}
