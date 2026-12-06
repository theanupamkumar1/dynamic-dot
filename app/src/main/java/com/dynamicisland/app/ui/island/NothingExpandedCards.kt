package com.dynamicisland.app.ui.island

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dynamicisland.app.manager.IslandStateManager
import com.dynamicisland.app.model.*
import kotlin.math.roundToInt

// ==========================================
// 01. NOTHING OS MEDIA (VINYL MATRIX + 36-DOT SCRUBBER)
// ==========================================
@Composable
internal fun NothingExpandedMediaContent(
    task: MediaTask,
    stateManager: IslandStateManager
) {
    val durationMs = task.trackDurationMs.coerceAtLeast(1L)
    val currentMs = task.playbackPositionMs.coerceIn(0L, durationMs)
    val fraction = (currentMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    var liked by remember(task.title) { mutableStateOf(false) }
    var loopShuffleMode by remember(task.packageName) { mutableStateOf(0) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Row: Album Cover + Doto Track Info + Crisp White Bar Waveform
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    stateManager.collapseIsland()
                    stateManager.onAppLaunchRequest?.invoke(task.packageName)
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (task.albumArt != null) {
                    Image(
                        bitmap = task.albumArt.asImageBitmap(),
                        contentDescription = "Cover",
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .border(0.75.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(13.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFFFF2D55), Color(0xFFFA233B))
                                )
                            )
                            .border(0.75.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(13.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = "Music",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title.ifEmpty { "Not Playing" },
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = DotoFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = task.artist.ifEmpty { "Music" }.uppercase(),
                        color = Color(0xFFA1A1AA),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.4.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            AudioVisualizerView(
                isPlaying = task.isPlaying,
                barColor = Color.White,
                theme = IslandTheme.REGULAR,
                width = 24.dp,
                height = 20.dp
            )
        }

        // Solid Red Interactive Scrubber with White Notch + Monospace Timestamps
        Column(modifier = Modifier.fillMaxWidth()) {
            NothingSolidSeekBar(
                fraction = fraction,
                onSeekFraction = { f ->
                    stateManager.onMediaSeek?.invoke((f * durationMs).toLong())
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatTime(currentMs),
                    color = Color(0xFFA1A1AA),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "-${formatTime((durationMs - currentMs).coerceAtLeast(0L))}",
                    color = Color(0xFFA1A1AA),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        // Bottom Controls: Like, Prev, Solid White Play/Pause, Next, Shuffle/Loop
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NothingCircleControl(
                sizeDp = 36.dp,
                borderColor = if (liked) NothingRed else Color(0xFF2A2A2A),
                onClick = {
                    val nextLiked = !liked
                    liked = nextLiked
                    stateManager.notifyExpandedInteraction()
                    stateManager.onMediaLikeToggle?.invoke(nextLiked)
                }
            ) {
                Icon(
                    imageVector = if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (liked) NothingRed else Color(0xFFD4D4D8),
                    modifier = Modifier.size(16.dp)
                )
            }
            NothingCircleControl(
                sizeDp = 36.dp,
                borderColor = Color(0xFF2A2A2A),
                onClick = {
                    stateManager.notifyExpandedInteraction()
                    stateManager.onMediaPrevious?.invoke()
                }
            ) {
                Icon(
                    imageVector = Icons.Default.SkipPrevious,
                    contentDescription = "Previous",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable {
                        stateManager.notifyExpandedInteraction()
                        stateManager.onMediaPlayPauseToggle?.invoke()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (task.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (task.isPlaying) "Pause" else "Play",
                    tint = Color.Black,
                    modifier = Modifier.size(20.dp)
                )
            }
            NothingCircleControl(
                sizeDp = 36.dp,
                borderColor = Color(0xFF2A2A2A),
                onClick = {
                    stateManager.notifyExpandedInteraction()
                    stateManager.onMediaNext?.invoke()
                }
            ) {
                Icon(
                    imageVector = Icons.Default.SkipNext,
                    contentDescription = "Next",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            NothingCircleControl(
                sizeDp = 36.dp,
                borderColor = if (loopShuffleMode != 0) NothingRed else Color(0xFF2A2A2A),
                onClick = {
                    val nextMode = (loopShuffleMode + 1) % 3
                    loopShuffleMode = nextMode
                    stateManager.notifyExpandedInteraction()
                    stateManager.onMediaLoopShuffleToggle?.invoke(nextMode)
                }
            ) {
                Icon(
                    imageVector = if (loopShuffleMode == 2) Icons.Default.Repeat else Icons.Default.Shuffle,
                    contentDescription = if (loopShuffleMode == 2) "Loop" else "Shuffle",
                    tint = if (loopShuffleMode != 0) NothingRed else Color(0xFFD4D4D8),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

// ==========================================
// 02. NOTHING OS CHARGING (78% DOTO + FAST CHARGE + DOTTED LINE)
// ==========================================
@Composable
internal fun NothingExpandedChargingContent(task: ChargingAlert) {
    val statusTop = when {
        task.isLowBattery -> "LOW BATTERY"
        task.isFullyCharged -> "BATTERY FULL"
        task.wattage.isNotBlank() -> task.wattage.uppercase()
        else -> "CHARGING"
    }
    val statusSub = when {
        task.isLowBattery -> "BELOW 15%"
        task.isFullyCharged -> "100% READY"
        task.isFastCharging -> "FAST CHARGE"
        else -> "POWER CONNECTED"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${task.batteryPercent}%",
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = DotoFontFamily
            )
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = statusTop,
                    color = if (task.isLowBattery || task.isFastCharging) NothingRed else Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.2.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = statusSub,
                    color = Color(0xFFA1A1AA),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
            }
        }

        NothingDotMatrixBar(
            fraction = (task.batteryPercent / 100f).coerceIn(0.05f, 1f),
            dotCount = 28,
            filledColor = Color.White,
            leadColor = if (task.isLowBattery) NothingRed else NothingRed,
            blinkLead = task.isCharging && !task.isFullyCharged
        )
    }
}

// ==========================================
// 02b. NOTHING OS EARBUDS (EAR (A) + L/R/CASE DOT RINGS)
// ==========================================
@Composable
internal fun NothingExpandedEarbudsContent(task: EarbudsTask) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = task.deviceName.ifBlank { "EARBUDS" }.uppercase(),
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = DotoFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(NothingRed)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (task.isConnected) "Connected" else "Disconnected",
                color = Color(0xFFA1A1AA),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        val hasIndividual = task.leftBattery != null || task.rightBattery != null || task.caseBattery != null
        if (hasIndividual) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                task.leftBattery?.let { NothingEarbudDotRing(value = it, label = "L", sizeDp = 42.dp) }
                task.rightBattery?.let { NothingEarbudDotRing(value = it, label = "R", sizeDp = 42.dp) }
                task.caseBattery?.let { NothingEarbudDotRing(value = it, label = "CASE", accent = true, sizeDp = 42.dp) }
            }
        } else if (task.overallBattery != null) {
            NothingEarbudDotRing(value = task.overallBattery, label = "BATT", accent = true, sizeDp = 46.dp)
        } else {
            NothingCircleControl(sizeDp = 42.dp, borderColor = NothingRed, onClick = {}) {
                Icon(
                    imageVector = Icons.Default.Headphones,
                    contentDescription = "Connected",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

// ==========================================
// 02c. NOTHING OS TIMER / STOPWATCH (04:32 DOTO + RED DOT BAR)
// ==========================================
@Composable
internal fun NothingExpandedTimerContent(
    task: TimerTask,
    stateManager: IslandStateManager
) {
    val isStopwatch = task.isStopwatch
    val progress = if (isStopwatch) {
        ((task.remainingSeconds % 60L).toFloat() / 60f).coerceIn(0.05f, 1f)
    } else {
        val total = task.totalSeconds.coerceAtLeast(1L)
        (task.remainingSeconds.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = task.label.ifBlank { if (isStopwatch) "STOPWATCH" else "TIMER" }.uppercase(),
                color = Color(0xFFA1A1AA),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.6.sp
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (task.isRunning) NothingRed else Color(0xFF52525B))
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatSeconds(task.remainingSeconds),
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = DotoFontFamily
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                NothingCircleControl(
                    sizeDp = 38.dp,
                    borderColor = Color(0xFF2E2E2E),
                    onClick = {
                        stateManager.onTimerToggle?.invoke()
                        stateManager.postTask(task.copy(isRunning = !task.isRunning))
                    }
                ) {
                    Icon(
                        imageVector = if (task.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (task.isRunning) "Pause" else "Resume",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable {
                            stateManager.onTimerCancel?.invoke()
                            stateManager.removeTask(task.id)
                            stateManager.collapseIsland()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(13.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.Black)
                    )
                }
            }
        }

        NothingDotMatrixBar(
            fraction = progress,
            dotCount = 28,
            filledColor = NothingRed,
            leadColor = Color.White,
            blinkLead = task.isRunning
        )
    }
}

// ==========================================
// 02d. NOTHING OS CALL (DOTTED MATRIX AVATAR + RED/WHITE PILL BUTTONS)
// ==========================================
@Composable
private fun NothingCallerAvatar(
    task: CallTask,
    size: Dp
) {
    val photo = task.callerPhoto
    if (photo != null && !photo.isRecycled) {
        Image(
            bitmap = photo.asImageBitmap(),
            contentDescription = task.callerName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .border(1.2.dp, NothingRed, CircleShape)
        )
    } else {
        val initial = task.callerName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "C"
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(Color(0xFF18181B))
                .border(1.2.dp, NothingRed, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initial,
                color = Color.White,
                fontSize = (size.value * 0.42f).sp,
                fontWeight = FontWeight.Bold,
                fontFamily = DotoFontFamily
            )
        }
    }
}

@Composable
internal fun NothingExpandedCallContent(
    task: CallTask,
    stateManager: IslandStateManager,
    onCollapse: () -> Unit
) {
    val isMuted by stateManager.isCallMuted.collectAsState()
    val isSpeakerOn by stateManager.isCallSpeakerOn.collectAsState()
    val isEarphoneConnected by stateManager.isEarphoneConnected.collectAsState()
    val isOnEarphone by stateManager.isCallOnEarphone.collectAsState()

    if (task.isIncoming) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NothingCallerAvatar(task = task, size = 50.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = task.callerName.ifBlank { "Caller" },
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = DotoFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "INCOMING CALL",
                        color = NothingRed,
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.4.sp
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(NothingRed)
                        .clickable {
                            stateManager.onCallHangup?.invoke()
                            stateManager.removeTask(task.id)
                            onCollapse()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Decline",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable {
                            stateManager.onCallAnswer?.invoke()
                            onCollapse()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Answer",
                        tint = Color.Black,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NothingCallerAvatar(task = task, size = 54.dp)
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.callerName.ifBlank { "Caller" },
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = DotoFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${task.appName.ifEmpty { "PHONE" }.uppercase()} · ${formatSeconds(task.durationSeconds)}",
                        color = NothingRed,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                AudioVisualizerView(
                    isPlaying = !isMuted,
                    barCount = 4,
                    width = 26.dp,
                    height = 22.dp,
                    barColor = Color.White,
                    theme = IslandTheme.REGULAR
                )
            }

            // Icon-only Nothing-themed circular Call Controls (Mute, Speaker, Conditional Earphone, End Call)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Mute / Unmute
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (isMuted) NothingRed else Color(0xFF141414))
                        .border(1.dp, if (isMuted) NothingRed else Color(0xFF2A2A2A), CircleShape)
                        .clickable { stateManager.onCallMuteToggle?.invoke() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = if (isMuted) "Unmute" else "Mute",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Speaker
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (isSpeakerOn) Color.White else Color(0xFF141414))
                        .border(1.dp, if (isSpeakerOn) Color.White else Color(0xFF2A2A2A), CircleShape)
                        .clickable { stateManager.onCallSpeakerToggle?.invoke() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Speaker",
                        tint = if (isSpeakerOn) Color.Black else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Conditional Earphone Route
                if (isEarphoneConnected) {
                    val earphoneActive = isOnEarphone && !isSpeakerOn
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (earphoneActive) Color.White else Color(0xFF141414))
                            .border(1.dp, if (earphoneActive) Color.White else Color(0xFF2A2A2A), CircleShape)
                            .clickable { stateManager.onCallBluetoothRouteToggle?.invoke() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Headphones,
                            contentDescription = "Earphone",
                            tint = if (earphoneActive) Color.Black else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // End Call
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(NothingRed)
                        .clickable {
                            stateManager.onCallHangup?.invoke()
                            stateManager.removeTask(task.id)
                            onCollapse()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CallEnd,
                        contentDescription = "End Call",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

// ==========================================
// 02e. NOTHING OS SILENT + GLYPH ALERT
// ==========================================
@Composable
internal fun NothingExpandedRingerContent(task: RingerAlert) {
    val icon = when (task.state) {
        RingerState.SILENT -> Icons.Default.NotificationsOff
        RingerState.VIBRATE -> Icons.Default.Vibration
        RingerState.RING -> Icons.Default.NotificationsActive
    }
    val label = when (task.state) {
        RingerState.SILENT -> "Silent"
        RingerState.VIBRATE -> "Vibrate"
        RingerState.RING -> "Sound"
    }
    val sub = when (task.state) {
        RingerState.SILENT -> "GLYPH: 3 PULSES"
        RingerState.VIBRATE -> "HAPTIC FEEDBACK ON"
        RingerState.RING -> "RINGER ALERTS ON"
    }
    val accent = if (task.state == RingerState.SILENT) NothingRed else Color.White

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = label,
                    color = Color.White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = DotoFontFamily
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = sub,
                    color = Color(0xFFA1A1AA),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.2.sp
                )
            }
        }

        NothingGlyphWaveBars(
            highlightColor = NothingRed,
            isPulsing = true,
            heightDp = 36.dp
        )
    }
}

// ==========================================
// 03. NOTHING OS MAPS (WHITE TURN CIRCLE + 200M DOTO + DOTTED MAP GRID)
// ==========================================
@Composable
internal fun NothingExpandedNavigationContent(
    task: NavigationTask,
    stateManager: IslandStateManager
) {
    val directionLabel = when (task.direction) {
        NavDirection.TURN_LEFT -> "Turn left"
        NavDirection.TURN_SLIGHT_LEFT -> "Bear left"
        NavDirection.TURN_RIGHT -> "Turn right"
        NavDirection.TURN_SLIGHT_RIGHT -> "Bear right"
        NavDirection.ROUNDABOUT -> "Roundabout"
        NavDirection.U_TURN -> "Make U-turn"
        NavDirection.DESTINATION -> "Arrived"
        NavDirection.STRAIGHT -> "Go straight"
    }
    val headline = task.distanceText.ifBlank { directionLabel }
    val subInstruction = task.instruction.takeIf {
        it.isNotBlank() && !it.equals(headline, ignoreCase = true)
    }.orEmpty().uppercase().ifBlank { directionLabel.uppercase() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable {
                stateManager.collapseIsland()
                stateManager.onAppLaunchRequest?.invoke("com.google.android.apps.maps")
            },
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                val maneuverBmp = task.maneuverBitmap
                if (maneuverBmp != null && !maneuverBmp.isRecycled) {
                    Image(
                        bitmap = maneuverBmp.asImageBitmap(),
                        contentDescription = directionLabel,
                        colorFilter = if (task.tintManeuverWhite) ColorFilter.tint(Color.Black) else null,
                        modifier = Modifier.size(24.dp)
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
                        contentDescription = directionLabel,
                        tint = Color.Black,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = headline,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = DotoFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subInstruction,
                    color = Color(0xFFD4D4D8),
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (task.etaText.isNotBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF141414))
                        .border(1.dp, NothingRed.copy(alpha = 0.7f), RoundedCornerShape(50))
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = compactNavEta(task.etaText).uppercase(),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        NothingMapDotGrid(
            direction = task.direction,
            distanceText = task.distanceText,
            progressFraction = task.progressPercent?.div(100f)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = task.appName.ifBlank { "MAPS" }.uppercase(),
                color = Color(0xFFA1A1AA),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp
            )
            Text(
                text = directionLabel.uppercase(),
                color = Color(0xFFE4E4E7),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.8.sp
            )
        }
    }
}

// ==========================================
// 03b. NOTHING OS DELIVERY & CAB / RIDE
// ==========================================
@Composable
internal fun NothingExpandedDeliveryRideContent(
    task: DeliveryRideTask,
    stateManager: IslandStateManager,
    onCollapse: () -> Unit
) {
    val context = LocalContext.current
    val stages = remember(task.kind, task.stageLabels) {
        if (task.stageLabels.size == 4) task.stageLabels
        else if (task.kind == DeliveryRideKind.CAB_RIDE) listOf("BOOKED", "ARRIVING", "PICKUP", "TRIP")
        else listOf("CONFIRMED", "PREPARING", "ON WAY", "ARRIVING")
    }
    val activeIdx = task.currentStageIndex.coerceIn(0, 3)
    val fraction = ((task.progressPercent ?: ((activeIdx + 1) * 25)) / 100f).coerceIn(0.08f, 1f)

    fun openTracker() {
        val sent = task.contentIntent != null && runCatching {
            sendNotificationPendingIntent(context, task.contentIntent)
        }.getOrDefault(false)
        onCollapse()
        if (!sent && task.packageName.isNotBlank()) {
            stateManager.onAppLaunchRequest?.invoke(task.packageName)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable { openTracker() },
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF141414))
                        .border(1.dp, Color(0xFF2A2A2A), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = deliveryRideIcon(task.kind),
                        contentDescription = null,
                        tint = NothingRed,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = deliveryRideTagLabel(task),
                        color = NothingRed,
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp,
                        maxLines = 1
                    )
                    Text(
                        text = task.title.ifBlank { "Live Order" },
                        color = Color.White,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = DotoFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (task.statusText.isNotBlank()) {
                        Text(
                            text = task.statusText,
                            color = Color(0xFFA1A1AA),
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (task.etaText.isNotBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF141414))
                        .border(1.dp, NothingRed, RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = task.etaText.uppercase(),
                        color = NothingRed,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = DotoFontFamily
                    )
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            NothingDotMatrixBar(
                fraction = fraction,
                dotCount = 26,
                filledColor = Color.White,
                leadColor = NothingRed,
                blinkLead = !task.isCompleted
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                stages.forEachIndexed { idx, lbl ->
                    Text(
                        text = lbl.uppercase(),
                        color = when {
                            idx == activeIdx -> NothingRed
                            idx < activeIdx -> Color.White
                            else -> Color(0xFF52525B)
                        },
                        fontSize = 8.5.sp,
                        fontWeight = if (idx == activeIdx) FontWeight.Bold else FontWeight.Normal,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        if (task.otpOrCodeText.isNotBlank() || task.actionTitle.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (task.otpOrCodeText.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .border(1.dp, Color(0xFF2E2E2E), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = task.otpOrCodeText,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                } else {
                    Text(
                        text = "TAP TO TRACK",
                        color = Color(0xFF71717A),
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                if (task.actionTitle.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White)
                            .clickable {
                                val pi = task.actionIntent ?: task.contentIntent
                                if (pi != null) {
                                    sendNotificationPendingIntent(context, pi)
                                    onCollapse()
                                } else {
                                    openTracker()
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = task.actionTitle.uppercase(),
                            color = Color.Black,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// 04. NOTHING OS MORE (FACE UNLOCK, RECORDING, HOTSPOT, NEARBY SHARE, ALERTS)
// ==========================================
@Composable
internal fun NothingExpandedFaceUnlockContent(task: FaceUnlockAlert) {
    val isUnlocked = !task.isUnlocking && !task.isError
    val title = when {
        task.isError -> "TRY AGAIN"
        isUnlocked -> "UNLOCKED"
        else -> "SCANNING"
    }
    val sub = when {
        task.isError -> "FACE NOT RECOGNIZED"
        isUnlocked -> "BIOMETRIC VERIFIED"
        else -> "LOOKING FOR FACE"
    }
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NothingCircleControl(
                sizeDp = 44.dp,
                borderColor = if (task.isError) NothingRed else Color(0xFF2E2E2E),
                onClick = {}
            ) {
                RadialRingFaceIcon(
                    isUnlocking = task.isUnlocking,
                    isError = task.isError,
                    sizeDp = 24.dp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    color = if (task.isError) NothingRed else Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = DotoFontFamily,
                    letterSpacing = 1.sp
                )
                Text(
                    text = sub,
                    color = Color(0xFFA1A1AA),
                    fontSize = 9.5.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
            }
        }
        AnimatedApplePadlock(
            isUnlocking = task.isUnlocking,
            isError = task.isError,
            theme = IslandTheme.NOTHING,
            sizeDp = 22.dp
        )
    }
}

@Composable
internal fun NothingExpandedProgressContent(
    task: ProgressTask,
    onCollapse: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title.ifBlank { "Transferring" },
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = DotoFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val meta = listOf(task.speedText.uppercase(), "${task.progressPercent}%")
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                Text(
                    text = meta,
                    color = Color(0xFFA1A1AA),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
            }
            NothingCircleControl(
                sizeDp = 34.dp,
                borderColor = Color(0xFF2E2E2E),
                onClick = onCollapse
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Collapse",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        NothingDotMatrixBar(
            fraction = (task.progressPercent / 100f).coerceIn(0f, 1f),
            dotCount = 22,
            filledColor = NothingRed,
            leadColor = Color.White,
            blinkLead = task.progressPercent < 100
        )
    }
}

@Composable
internal fun NothingExpandedRecordingContent(
    task: VoiceRecordingTask,
    stateManager: IslandStateManager
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (task.isRecording) NothingRed else Color(0xFF52525B))
                )
                Text(
                    text = if (task.isRecording) "RECORDING" else "PAUSED",
                    color = Color(0xFFA1A1AA),
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.4.sp
                )
            }

            Text(
                text = formatSeconds(task.durationSeconds),
                color = Color.White,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = DotoFontFamily
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiveVoiceWaveform(
                isRecording = task.isRecording,
                isNothingStyle = true,
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
            )

            Spacer(modifier = Modifier.width(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable {
                            val handled = stateManager.onRecordingStop?.invoke() == true
                            if (!handled || task.id == "mic_recording_task" || task.id == "voice_recording_task") {
                                stateManager.removeTask(task.id)
                            }
                            stateManager.collapseIsland()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(13.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.Black)
                    )
                }

                NothingCircleControl(
                    sizeDp = 38.dp,
                    borderColor = Color(0xFF2E2E2E),
                    onClick = {
                        val handled = stateManager.onRecordingToggle?.invoke() == true
                        if (handled || task.id == "mic_recording_task" || task.id == "voice_recording_task") {
                            stateManager.postTask(task.copy(isRecording = !task.isRecording))
                        }
                    }
                ) {
                    Icon(
                        imageVector = if (task.isRecording) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Toggle",
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun NothingExpandedHotspotContent(task: HotspotTask) {
    val deviceCount = task.connectedDevices ?: 0
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            NothingHotspotWaves(sizeDp = 50.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Hotspot on",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = DotoFontFamily
                )
                Text(
                    text = if (deviceCount == 1) "1 DEVICE CONNECTED" else "$deviceCount DEVICES CONNECTED",
                    color = NothingRed,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.1.sp
                )
            }
        }

        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF141414))
                .border(1.dp, Color(0xFF2A2A2A), RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "$deviceCount",
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = DotoFontFamily
            )
            Text(
                text = if (deviceCount == 1) "DEVICE" else "DEVICES",
                color = Color(0xFFA1A1AA),
                fontSize = 8.5.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.8.sp
            )
        }
    }
}

@Composable
internal fun NothingExpandedSimpleAlert(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentDotColor: Color = NothingRed,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            NothingCircleControl(sizeDp = 46.dp, borderColor = Color(0xFF2A2A2A), onClick = {}) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = DotoFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accentDotColor)
                    )
                }
                Text(
                    text = subtitle.uppercase(),
                    color = Color(0xFFA1A1AA),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .border(1.dp, Color(0xFF2E2E2E), RoundedCornerShape(50))
                    .background(Color(0xFF141414))
                    .clickable { onAction() }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = actionLabel.uppercase(),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun NothingCircleControl(
    sizeDp: androidx.compose.ui.unit.Dp,
    borderColor: Color,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .border(1.dp, borderColor, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content
    )
}
