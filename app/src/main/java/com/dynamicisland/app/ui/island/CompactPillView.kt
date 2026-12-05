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
            .padding(horizontal = 8.dp)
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
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(0.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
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

            // 2. INCOMING & ONGOING CALLS (Left = Caller Photo/Avatar, Right = Call Icon / Live Duration)
            is CallTask -> {
                if (task.callerPhoto != null) {
                    Image(
                        bitmap = task.callerPhoto.asImageBitmap(),
                        contentDescription = task.callerName,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .border(0.8.dp, nothingGreen.copy(alpha = 0.7f), CircleShape)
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
                            .background(nothingGreen.copy(alpha = 0.24f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initial,
                            color = nothingGreen,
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
                            .background(nothingGreen.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Call,
                            contentDescription = "Incoming Call",
                            tint = nothingGreen,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                } else {
                    Text(
                        text = formatPillClock(task.durationSeconds),
                        color = nothingGreen,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                }
            }

            // 3. TIMER / STOPWATCH (Icon + Live MM:SS flanking cutout)
            is TimerTask -> {
                val accent = if (task.isStopwatch) Color(0xFF0A84FF) else Color(0xFFFF9F0A)
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (task.isStopwatch) Icons.Default.Timer else Icons.Default.HourglassEmpty,
                        contentDescription = if (task.isStopwatch) "Stopwatch" else "Timer",
                        tint = accent,
                        modifier = Modifier.size(13.dp)
                    )
                }

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                Text(
                    text = formatPillClock(task.remainingSeconds),
                    color = if (task.isRunning) accent else Color.White.copy(alpha = 0.65f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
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
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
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
                    else -> nothingGreen
                }
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(batteryColor.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (task.isLowBattery) Icons.Default.BatteryAlert else Icons.Default.Bolt,
                        contentDescription = "Battery Alert",
                        tint = batteryColor,
                        modifier = Modifier.size(13.dp)
                    )
                }

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                Canvas(modifier = Modifier.size(18.dp)) {
                    val strokeW = 2.2.dp.toPx()
                    drawCircle(
                        color = Color.White.copy(alpha = 0.2f),
                        style = Stroke(strokeW)
                    )
                    drawArc(
                        color = batteryColor,
                        startAngle = -90f,
                        sweepAngle = ((task.batteryPercent / 100f).coerceIn(0f, 1f)) * 360f,
                        useCenter = false,
                        style = Stroke(strokeW)
                    )
                }
            }

            // 7. EARBUDS CONNECTED (Headphones Icon + Honest Battery Ring or Connected Dot)
            is EarbudsTask -> {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Headphones,
                        contentDescription = "Earbuds",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                val knownBattery = task.overallBattery
                    ?: listOfNotNull(task.leftBattery, task.rightBattery)
                        .takeIf { it.isNotEmpty() }
                        ?.average()
                        ?.toInt()
                if (knownBattery != null) {
                    val pct = (knownBattery / 100f).coerceIn(0f, 1f)
                    Canvas(modifier = Modifier.size(18.dp)) {
                        val strokeW = 2.dp.toPx()
                        drawCircle(color = Color.White.copy(alpha = 0.2f), style = Stroke(strokeW))
                        drawArc(
                            color = nothingGreen,
                            startAngle = -90f,
                            sweepAngle = pct * 360f,
                            useCenter = false,
                            style = Stroke(strokeW)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(nothingGreen)
                    )
                }
            }

            // 8. HOTSPOT / TETHERING (Hotspot Icon + Connected Device Count flanking cutout)
            is HotspotTask -> {
                val deviceCount = task.connectedDevices ?: 0
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(nothingGreen.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.WifiTethering,
                        contentDescription = "Hotspot",
                        tint = nothingGreen,
                        modifier = Modifier.size(12.dp)
                    )
                }

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Devices,
                        contentDescription = "Connected Devices",
                        tint = nothingGreen,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "$deviceCount",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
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
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(ringerColor.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = ringerIcon,
                        contentDescription = "Ringer Mode",
                        tint = ringerColor,
                        modifier = Modifier.size(13.dp)
                    )
                }

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(ringerColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(ringerColor)
                    )
                }
            }

            // 10. FACE UNLOCK (Hardware Cutout Scanner + Apple Animated Padlock flanking cutout)
            is FaceUnlockAlert -> {
                CutoutCameraScanner(
                    isUnlocking = task.isUnlocking,
                    isError = task.isError,
                    theme = theme,
                    sizeDp = 19.dp
                )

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
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF5E5CE6).copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.DarkMode,
                        contentDescription = "DND",
                        tint = Color(0xFF5E5CE6),
                        modifier = Modifier.size(12.dp)
                    )
                }

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                Icon(
                    imageVector = Icons.Default.DoNotDisturbOn,
                    contentDescription = "DND Active",
                    tint = Color(0xFF5E5CE6),
                    modifier = Modifier.size(16.dp)
                )
            }

            // 12. FLIGHT MODE (Orange Airplane Badge + Signal Off Icon flanking cutout)
            is FlightModeAlert -> {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF9F0A).copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Flight,
                        contentDescription = "Flight",
                        tint = Color(0xFFFF9F0A),
                        modifier = Modifier.size(12.dp)
                    )
                }

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                Icon(
                    imageVector = Icons.Default.AirplanemodeActive,
                    contentDescription = "Airplane Active",
                    tint = Color(0xFFFF9F0A),
                    modifier = Modifier.size(15.dp)
                )
            }

            // 13. BLUETOOTH CONNECTED / DISCONNECTED (Bluetooth Icon + Green/Red Dot flanking cutout)
            is BluetoothAlert -> {
                val btTint = if (task.isConnected) Color(0xFF0A84FF) else Color(0xFF9CA3AF)
                val dotColor = if (task.isConnected) nothingGreen else nothingRed
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(btTint.copy(alpha = if (task.isConnected) 0.22f else 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (task.isConnected) Icons.Default.Bluetooth else Icons.Default.BluetoothDisabled,
                        contentDescription = "Bluetooth",
                        tint = btTint,
                        modifier = Modifier.size(13.dp)
                    )
                }

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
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
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = deliveryRideIcon(task.kind),
                        contentDescription = task.appName.ifBlank { "Delivery / Ride" },
                        tint = accent,
                        modifier = Modifier.size(13.dp)
                    )
                }

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                if (task.etaText.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val pct = task.progressPercent
                        if (pct != null) {
                            Canvas(modifier = Modifier.size(13.dp)) {
                                val strokeW = 1.8.dp.toPx()
                                drawCircle(color = Color.White.copy(alpha = 0.22f), style = Stroke(strokeW))
                                drawArc(
                                    color = accent,
                                    startAngle = -90f,
                                    sweepAngle = ((pct / 100f).coerceIn(0f, 1f)) * 360f,
                                    useCenter = false,
                                    style = Stroke(strokeW)
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                        }
                        Text(
                            text = task.etaText,
                            color = accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = if (theme == IslandTheme.NOTHING) FontFamily.Monospace else FontFamily.Default,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip
                        )
                    }
                } else {
                    val pct = (task.progressPercent ?: ((task.currentStageIndex + 1) * 25)).coerceIn(0, 100)
                    Canvas(modifier = Modifier.size(18.dp)) {
                        val strokeW = 2.dp.toPx()
                        drawCircle(color = Color.White.copy(alpha = 0.2f), style = Stroke(strokeW))
                        drawArc(
                            color = accent,
                            startAngle = -90f,
                            sweepAngle = (pct / 100f) * 360f,
                            useCenter = false,
                            style = Stroke(strokeW)
                        )
                    }
                }
            }

            // 16. DOWNLOAD / TRANSFER PROGRESS (Download Icon + Progress Ring flanking cutout)
            is ProgressTask -> {
                Icon(
                    imageVector = Icons.Default.Downloading,
                    contentDescription = "Progress",
                    tint = Color(0xFF0A84FF),
                    modifier = Modifier.size(17.dp)
                )

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                Canvas(modifier = Modifier.size(18.dp)) {
                    val strokeW = 2.dp.toPx()
                    drawCircle(color = Color.White.copy(alpha = 0.2f), style = Stroke(strokeW))
                    drawArc(
                        color = Color(0xFF0A84FF),
                        startAngle = -90f,
                        sweepAngle = ((task.progressPercent / 100f).coerceIn(0f, 1f)) * 360f,
                        useCenter = false,
                        style = Stroke(strokeW)
                    )
                }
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
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(notifAccent.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sms,
                                contentDescription = "Message",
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
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(
                            if (task.isConnected) Color(0xFF0A84FF).copy(alpha = 0.22f)
                            else Color.White.copy(alpha = 0.10f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (task.isConnected) Icons.Default.Wifi else Icons.Default.WifiOff,
                        contentDescription = "Wi-Fi",
                        tint = if (task.isConnected) Color(0xFF0A84FF) else Color(0xFFA1A1AA),
                        modifier = Modifier.size(12.dp)
                    )
                }

                Spacer(modifier = Modifier.width(cutoutGapDp.dp))

                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (task.isConnected) nothingGreen else Color(0xFF52525B))
                )
            }

            is CalibrationTask -> {
                // Visual camera cutout gap guide: side markers flank the protected cutoutGapDp zone
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF3B82F6))
                )
                Spacer(modifier = Modifier.width(cutoutGapDp.dp))
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF3B82F6))
                )
            }

            else -> {
                Spacer(modifier = Modifier.width(1.dp))
            }
        }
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
                val gapLeft = (w - gapPx) / 2
                val gapRight = gapLeft + gapPx
                val leftX = (gapLeft - left.width).coerceAtLeast(0)
                val rightX = gapRight.coerceAtMost((w - right.width).coerceAtLeast(0))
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
                        .size(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .border(0.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(24.dp)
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

        // 02. CALL (Caller Profile Photo / Initial Avatar + Red/White Status)
        is CallTask -> {
            if (task.callerPhoto != null) {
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
                        fontSize = 11.sp,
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
                        .background(NothingRed),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = "Incoming Call",
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                }
            } else {
                Text(
                    text = formatPillClock(task.durationSeconds),
                    color = NothingRed,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = DotoFontFamily,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            }
        }

        // 03. TIMER / STOPWATCH (Pulsing Red Dot + Doto MM:SS)
        is TimerTask -> {
            val dotAlpha = if (task.isRunning) {
                val tr = rememberInfiniteTransition(label = "n_timer_dot")
                val a by tr.animateFloat(1f, 0.25f, infiniteRepeatable(tween(550), RepeatMode.Reverse), label = "ntd")
                a
            } else 0.45f
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .border(1.dp, Color(0xFF2A2A2A), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background((if (task.isStopwatch) Color.White else NothingRed).copy(alpha = dotAlpha))
                )
            }
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            Text(
                text = formatPillClock(task.remainingSeconds),
                color = if (task.isRunning) Color.White else Color(0xFFA1A1AA),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = DotoFontFamily,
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
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = DotoFontFamily,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(NothingRed)
                )
            }
        }

        // 03c. DELIVERY / CAB RIDE ("ORDER •••• 6m" or "RIDE •••• 3m" in Nothing Red)
        is DeliveryRideTask -> {
            val tag = when (task.kind) {
                DeliveryRideKind.CAB_RIDE -> "RIDE"
                DeliveryRideKind.PARCEL_DELIVERY -> "PACK"
                else -> "ORDER"
            }
            Text(
                text = tag,
                color = Color(0xFFD4D4D8),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp,
                maxLines = 1
            )
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            Text(
                text = task.etaText.ifBlank { "${task.progressPercent ?: 50}%" },
                color = NothingRed,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = DotoFontFamily,
                maxLines = 1,
                softWrap = false
            )
        }

        // 04a. SCREEN / VOICE RECORDING (Blinking Red Dot + Doto 00:42)
        is VoiceRecordingTask -> {
            val alpha = if (task.isRecording) {
                val tr = rememberInfiniteTransition(label = "n_rec")
                val a by tr.animateFloat(1f, 0.25f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "nr")
                a
            } else 0.45f
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(NothingRed.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(NothingRed.copy(alpha = alpha))
                )
            }
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            Text(
                text = formatPillClock(task.durationSeconds),
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = DotoFontFamily,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }

        // 04b. FACE UNLOCK (Radial Ring Vector Face + Animated Padlock, zero text inside pill)
        is FaceUnlockAlert -> {
            RadialRingFaceIcon(
                isUnlocking = task.isUnlocking,
                isError = task.isError,
                sizeDp = 20.dp
            )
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
                tint = if (task.isLowBattery || task.isFastCharging) NothingRed else Color.White,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            Text(
                text = "${task.batteryPercent}%",
                color = Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = DotoFontFamily,
                maxLines = 1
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
                    color = NothingRed,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = DotoFontFamily
                )
            } else {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(NothingRed))
            }
        }

        // 04c. HOTSPOT (Red Wifi/Tethering + Connected Device Count in Doto)
        is HotspotTask -> {
            val deviceCount = task.connectedDevices ?: 0
            Icon(
                imageVector = Icons.Default.WifiTethering,
                contentDescription = "Hotspot",
                tint = NothingRed,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Devices,
                    contentDescription = "Connected Devices",
                    tint = Color(0xFFA1A1AA),
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = "$deviceCount",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = DotoFontFamily,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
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
                color = if (task.isEnabled) NothingRed else Color(0xFFA1A1AA),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }

        // 02e. RINGER / GLYPH (Icon + Mini Glyph Wave)
        is RingerAlert -> {
            Icon(
                imageVector = when (task.state) {
                    RingerState.SILENT -> Icons.Default.NotificationsOff
                    RingerState.VIBRATE -> Icons.Default.Vibration
                    RingerState.RING -> Icons.Default.NotificationsActive
                },
                contentDescription = "Ringer",
                tint = if (task.state == RingerState.SILENT) NothingRed else Color.White,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            NothingGlyphWaveBars(highlightColor = NothingRed, isPulsing = true, heightDp = 14.dp)
        }

        // 04f. NEARBY SHARE / PROGRESS (Icon + Red Doto 64%)
        is ProgressTask -> {
            Icon(
                imageVector = Icons.Default.Share,
                contentDescription = "Share",
                tint = Color.White,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            Text(
                text = "${task.progressPercent}%",
                color = NothingRed,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = DotoFontFamily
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
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (task.isConnected) Color.White else NothingRed)
            )
        }

        is FlashlightAlert -> {
            Icon(
                imageVector = if (task.isEnabled) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                contentDescription = "Torch",
                tint = if (task.isEnabled) NothingRed else Color(0xFFA1A1AA),
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (task.isEnabled) NothingRed else Color(0xFF3F3F46))
            )
        }

        is WifiAlert -> {
            Icon(
                imageVector = if (task.isConnected) Icons.Default.Wifi else Icons.Default.WifiOff,
                contentDescription = "Wi-Fi",
                tint = Color.White,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (task.isConnected) Color.White else NothingRed)
            )
        }

        is FlightModeAlert -> {
            Icon(
                imageVector = Icons.Default.AirplanemodeActive,
                contentDescription = "Flight",
                tint = if (task.isEnabled) NothingRed else Color.White,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (task.isEnabled) NothingRed else Color.White)
            )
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
                Icon(
                    imageVector = Icons.Default.Sms,
                    contentDescription = "Message",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            if (task.appIcon != null) {
                Image(
                    bitmap = task.appIcon.asImageBitmap(),
                    contentDescription = task.appName,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(NothingRed)
                )
            }
        }

        is CalibrationTask -> {
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(NothingRed))
            Spacer(modifier = Modifier.width(cutoutGapDp.dp))
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color.White))
        }

        else -> {
            Spacer(modifier = Modifier.width(1.dp))
        }
    }
}
