package com.dynamicisland.app.ui.island

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dynamicisland.app.manager.IslandStateManager
import com.dynamicisland.app.model.*
import com.dynamicisland.app.model.TimerTask
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * High-End Expanded Card View reflecting the Nothing OS Dynamic Island Concept:
 * - Pure OLED black background with subtle white specular glass border
 * - Dotted circular rings for Charging, Timers, Hotspots
 * - Dotted progress scrubbers (•••••••|••••••••)
 * - Solid White circular action buttons with black icons
 * - Iconic Nothing Ear transparent earbud graphic with red & white indicators
 * - Minimal, functional, dot-matrix inspired elements
 */
val LocalCardTheme = compositionLocalOf { IslandTheme.REGULAR }

@Composable
fun getCardFont(): FontFamily {
    return if (LocalCardTheme.current == IslandTheme.NOTHING) FontFamily.Monospace else FontFamily.Default
}

@Composable
fun ExpandedCardView(
    task: IslandTask?,
    stateManager: IslandStateManager,
    theme: IslandTheme = IslandTheme.REGULAR,
    dynamicWaveColor: Boolean = true,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionResetModifier = Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial)
                stateManager.notifyExpandedInteraction()
            }
        }
    }

    CompositionLocalProvider(LocalCardTheme provides theme) {
        if (task == null || task is AmbientTask) {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .then(interactionResetModifier)
                    .padding(14.dp)
            ) {
                ExpandedAmbientContent(stateManager = stateManager, onCollapse = onCollapse)
            }
            return@CompositionLocalProvider
        }

        val notifOpenContext = LocalContext.current
        val openNotificationModifier = if (task is NotificationTask) {
            Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                launchNotificationTarget(notifOpenContext, task, stateManager, onCollapse)
            }
        } else Modifier

        Box(
            modifier = modifier
                .fillMaxSize()
                .then(interactionResetModifier)
                .then(openNotificationModifier)
                .padding(start = 14.dp, end = 14.dp, top = 20.dp, bottom = 12.dp)
        ) {
            val isNothingTheme = theme == IslandTheme.NOTHING
            when (task) {
                is MediaTask -> if (isNothingTheme) {
                    NothingExpandedMediaContent(task, stateManager)
                } else {
                    ExpandedMediaContent(task, stateManager, theme, dynamicWaveColor)
                }
                is CallTask -> if (isNothingTheme) {
                    NothingExpandedCallContent(task, stateManager, onCollapse)
                } else {
                    ExpandedCallContent(task, stateManager, onCollapse)
                }
                is TimerTask -> if (isNothingTheme) {
                    NothingExpandedTimerContent(task, stateManager)
                } else {
                    ExpandedTimerContent(task, stateManager)
                }
                is NavigationTask -> if (isNothingTheme) {
                    NothingExpandedNavigationContent(task, stateManager)
                } else {
                    ExpandedNavigationContent(task, stateManager)
                }
                is VoiceRecordingTask -> if (isNothingTheme) {
                    NothingExpandedRecordingContent(task, stateManager)
                } else {
                    ExpandedVoiceRecordingContent(task, stateManager)
                }
                is ChargingAlert -> if (isNothingTheme) {
                    NothingExpandedChargingContent(task)
                } else {
                    ExpandedChargingContent(task)
                }
                is EarbudsTask -> if (isNothingTheme) {
                    NothingExpandedEarbudsContent(task)
                } else {
                    ExpandedEarbudsContent(task)
                }
                is HotspotTask -> if (isNothingTheme) {
                    NothingExpandedHotspotContent(task)
                } else {
                    ExpandedHotspotContent(task)
                }
                is RingerAlert -> if (isNothingTheme) {
                    NothingExpandedRingerContent(task)
                } else {
                    ExpandedRingerContent(task)
                }
                is BluetoothAlert -> if (isNothingTheme) {
                    NothingExpandedSimpleAlert(
                        icon = if (task.isConnected) Icons.Default.Bluetooth else Icons.Default.BluetoothDisabled,
                        title = task.deviceName,
                        subtitle = when {
                            task.batteryPercent != null -> "BATTERY ${task.batteryPercent}%"
                            task.isConnected -> "CONNECTED"
                            else -> "DISCONNECTED"
                        },
                        accentDotColor = if (task.isConnected) Color.White else NothingRed
                    )
                } else {
                    ExpandedBluetoothContent(task)
                }
                is FlashlightAlert -> if (isNothingTheme) {
                    NothingExpandedSimpleAlert(
                        icon = if (task.isEnabled) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                        title = if (task.isEnabled) "Flashlight On" else "Flashlight Off",
                        subtitle = if (task.isEnabled) "REAR LED TORCH ACTIVE" else "TORCH OFF",
                        accentDotColor = if (task.isEnabled) NothingRed else Color(0xFF52525B),
                        actionLabel = if (task.isEnabled) "Turn off" else null,
                        onAction = if (task.isEnabled) {
                            {
                                stateManager.onTorchTurnOff?.invoke()
                                stateManager.collapseIsland()
                            }
                        } else null
                    )
                } else {
                    ExpandedFlashlightContent(task, stateManager)
                }
                is WifiAlert -> if (isNothingTheme) {
                    NothingExpandedSimpleAlert(
                        icon = if (task.isConnected) Icons.Default.Wifi else Icons.Default.WifiOff,
                        title = task.label,
                        subtitle = if (task.isConnected) "WIRELESS ACTIVE" else "WIRELESS OFF",
                        accentDotColor = if (task.isConnected) Color.White else NothingRed
                    )
                } else {
                    ExpandedWifiContent(task)
                }
                is DndAlert -> if (isNothingTheme) {
                    NothingExpandedSimpleAlert(
                        icon = Icons.Default.DarkMode,
                        title = if (task.isEnabled) "Focus · DND" else "DND Off",
                        subtitle = if (task.isEnabled) "INTERRUPTIONS PAUSED" else "ALERTS ALLOWED",
                        accentDotColor = if (task.isEnabled) NothingRed else Color(0xFF52525B)
                    )
                } else {
                    ExpandedDndContent(task)
                }
                is FlightModeAlert -> if (isNothingTheme) {
                    NothingExpandedSimpleAlert(
                        icon = Icons.Default.AirplanemodeActive,
                        title = if (task.isEnabled) "Flight Mode" else "Flight Off",
                        subtitle = if (task.isEnabled) "WIRELESS RADIOS DISABLED" else "RADIOS ACTIVE",
                        accentDotColor = if (task.isEnabled) NothingRed else Color.White
                    )
                } else {
                    ExpandedFlightModeContent(task)
                }
                is FaceUnlockAlert -> if (isNothingTheme) {
                    NothingExpandedFaceUnlockContent(task)
                } else {
                    ExpandedFaceUnlockContent(task)
                }
                is ScreenshotAlert -> if (isNothingTheme) {
                    NothingExpandedSimpleAlert(
                        icon = Icons.Default.Screenshot,
                        title = "Screenshot Saved",
                        subtitle = "CAPTURED TO GALLERY",
                        accentDotColor = Color.White
                    )
                } else {
                    ExpandedScreenshotContent(task)
                }
                is DeliveryRideTask -> if (isNothingTheme) {
                    NothingExpandedDeliveryRideContent(task, stateManager, onCollapse)
                } else {
                    ExpandedDeliveryRideContent(task, stateManager, onCollapse)
                }
                is ProgressTask -> if (isNothingTheme) {
                    NothingExpandedProgressContent(task, onCollapse)
                } else {
                    ExpandedProgressContent(task)
                }
                is NotificationTask -> ExpandedNotificationContent(task, stateManager, onCollapse)
                else -> ExpandedGenericContent(task)
            }
        }
    }
}

// ==========================================
// 1. MUSIC & MEDIA PLAYBACK (EXPANDED - APPLE iOS DYNAMIC ISLAND)
// ==========================================
@Composable
private fun ExpandedMediaContent(
    task: MediaTask,
    stateManager: IslandStateManager,
    theme: IslandTheme = IslandTheme.REGULAR,
    dynamicWaveColor: Boolean = true
) {
    val durationMs = task.trackDurationMs.coerceAtLeast(1L)
    val currentMs = task.playbackPositionMs.coerceIn(0L, durationMs)
    val progressFraction = (currentMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    var liked by remember(task.title) { mutableStateOf(false) }
    var loopShuffleMode by remember(task.packageName) { mutableStateOf(0) }
    val waveColor = if (dynamicWaveColor && task.accentColor != null) {
        Color(task.accentColor)
    } else {
        Color(0xFF22C55E)
    }
    val font = if (theme == IslandTheme.NOTHING) FontFamily.Monospace else FontFamily.Default

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top row: Large Album Art + Track Info + iOS Audio Visualizer (Click opens player app)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                    stateManager.collapseIsland()
                    stateManager.onAppLaunchRequest?.invoke(task.packageName)
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Album Artwork (iOS squircle with specular glass rim)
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

            Spacer(modifier = Modifier.width(14.dp))

            // Track title & Artist
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title.ifEmpty { "Not Playing" },
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = font,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = task.artist.ifEmpty { "Music" },
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 13.5.sp,
                    fontFamily = font,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Apple Fluid Audio Visualizer
            AudioVisualizerView(
                isPlaying = task.isPlaying,
                barColor = waveColor,
                theme = theme,
                width = 24.dp,
                height = 20.dp
            )
        }

        // Middle: Genuine Apple iOS Continuous Progress Scrubber with Scrub Handle & Timestamps
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .pointerInput(durationMs) {
                        detectTapGestures { offset ->
                            val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                            val targetMs = (fraction * durationMs).toLong()
                            stateManager.onMediaSeek?.invoke(targetMs)
                        }
                    },
                contentAlignment = Alignment.CenterStart
            ) {
                val totalWidth = maxWidth
                val currentWidth = totalWidth * progressFraction

                // Inactive track (smooth translucent pill)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.24f))
                )
                // Active track (Pure White or Artwork Accent)
                Box(
                    modifier = Modifier
                        .width(currentWidth)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
                // Apple circular scrubber thumb handle
                Box(
                    modifier = Modifier
                        .offset(x = (currentWidth - 5.dp).coerceAtLeast(0.dp))
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }

            // iOS Timestamps: Elapsed on left, Remaining on right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatTime(currentMs),
                    color = Color.White.copy(alpha = 0.50f),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = font
                )
                Text(
                    text = "-${formatTime((durationMs - currentMs).coerceAtLeast(0L))}",
                    color = Color.White.copy(alpha = 0.50f),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = font
                )
            }
        }

        // Bottom: Apple iOS Media Playback Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Like / Favorite button
            IconButton(
                onClick = {
                    val nextLiked = !liked
                    liked = nextLiked
                    stateManager.notifyExpandedInteraction()
                    stateManager.onMediaLikeToggle?.invoke(nextLiked)
                },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (liked) Color(0xFFFF2D55) else Color.White.copy(alpha = 0.65f),
                    modifier = Modifier.size(20.dp)
                )
            }

            // Center: Prev, Play/Pause, Next
            Row(
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Skip Previous
                IconButton(
                    onClick = {
                        stateManager.notifyExpandedInteraction()
                        stateManager.onMediaPrevious?.invoke()
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Previous",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                // Play / Pause (Apple style solid white circular button with black icon)
                Box(
                    modifier = Modifier
                        .size(46.dp)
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
                        contentDescription = "Play/Pause",
                        tint = Color.Black,
                        modifier = Modifier.size(26.dp)
                    )
                }

                // Skip Next
                IconButton(
                    onClick = {
                        stateManager.notifyExpandedInteraction()
                        stateManager.onMediaNext?.invoke()
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Next",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            // Right: Shuffle / Loop mode button (0=Off, 1=Shuffle, 2=Loop)
            IconButton(
                onClick = {
                    val nextMode = (loopShuffleMode + 1) % 3
                    loopShuffleMode = nextMode
                    stateManager.notifyExpandedInteraction()
                    stateManager.onMediaLoopShuffleToggle?.invoke(nextMode)
                },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = if (loopShuffleMode == 2) Icons.Default.Repeat else Icons.Default.Shuffle,
                    contentDescription = if (loopShuffleMode == 2) "Loop" else "Shuffle",
                    tint = if (loopShuffleMode != 0) waveColor else Color.White.copy(alpha = 0.65f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

// ==========================================
// 2. INCOMING & ONGOING CALLS (EXPANDED)
// ==========================================
@Composable
private fun ExpandedCallContent(
    task: CallTask,
    stateManager: IslandStateManager,
    onCollapse: () -> Unit
) {
    val iosRed = Color(0xFFFF3B30)
    val iosGreen = Color(0xFF34C759)
    val isMuted by stateManager.isCallMuted.collectAsState()
    val isSpeakerOn by stateManager.isCallSpeakerOn.collectAsState()
    val isEarphoneConnected by stateManager.isEarphoneConnected.collectAsState()
    val isOnEarphone by stateManager.isCallOnEarphone.collectAsState()

    if (task.isIncoming) {
        // Apple iOS Dynamic Island Incoming Call Layout:
        // Left = Contact Photo / Avatar | Middle = muted sub-label ("mobile"/app) + Caller Name | Right = Decline (Red) + Answer (Green)
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (task.callerPhoto != null) {
                Image(
                    bitmap = task.callerPhoto.asImageBitmap(),
                    contentDescription = task.callerName,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                )
            } else {
                val initial = task.callerName
                    .firstOrNull { it.isLetterOrDigit() }
                    ?.uppercaseChar()
                    ?.toString()
                    ?: "C"
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF3A3A3C), Color(0xFF1C1C1E))
                            )
                        )
                        .border(0.75.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initial,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = getCardFont()
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = task.callerNumber.ifEmpty {
                        if (task.isVoip) task.appName.ifEmpty { "VoIP" } else "mobile"
                    },
                    color = Color(0xFF8E8E93),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = getCardFont(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = task.callerName.ifEmpty { "Unknown Caller" },
                    color = Color.White,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = getCardFont(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(iosRed)
                        .clickable {
                            stateManager.onCallHangup?.invoke()
                            stateManager.removeTask(task.id)
                            onCollapse()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CallEnd,
                        contentDescription = "Decline",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(iosGreen)
                        .clickable {
                            stateManager.onCallAnswer?.invoke()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = "Accept",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Active Call Top Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (task.callerPhoto != null) {
                Image(
                    bitmap = task.callerPhoto.asImageBitmap(),
                    contentDescription = task.callerName,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .border(1.2.dp, iosGreen.copy(alpha = 0.65f), CircleShape)
                )
            } else {
                val initial = task.callerName
                    .firstOrNull { it.isLetterOrDigit() }
                    ?.uppercaseChar()
                    ?.toString()
                    ?: "C"
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF282828))
                        .border(1.2.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initial,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = getCardFont()
                    )
                }
            }

            Spacer(modifier = Modifier.width(13.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${formatSeconds(task.durationSeconds)} • ${task.appName.ifEmpty { "Phone" }}",
                    color = iosGreen,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = getCardFont(),
                    maxLines = 1
                )
                Text(
                    text = task.callerName.ifEmpty { "Unknown Caller" },
                    color = Color.White,
                    fontSize = 18.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = getCardFont(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            AudioVisualizerView(
                isPlaying = !isMuted,
                barCount = 4,
                width = 24.dp,
                height = 22.dp,
                barColor = iosGreen,
                theme = IslandTheme.REGULAR
            )
        }

        // Bottom Controls Row: Mute, Speaker, Conditional Earphone, Hang Up
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CallControlCircle(
                icon = if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                label = if (isMuted) "Unmute" else "Mute",
                active = isMuted,
                activeBg = Color.White,
                activeTint = Color.Black,
                onClick = { stateManager.onCallMuteToggle?.invoke() }
            )

            CallControlCircle(
                icon = Icons.Default.VolumeUp,
                label = "Speaker",
                active = isSpeakerOn,
                activeBg = Color.White,
                activeTint = Color.Black,
                onClick = { stateManager.onCallSpeakerToggle?.invoke() }
            )

            if (isEarphoneConnected) {
                CallControlCircle(
                    icon = Icons.Default.Headphones,
                    label = "Earphone",
                    active = isOnEarphone && !isSpeakerOn,
                    activeBg = Color(0xFF0A84FF),
                    activeTint = Color.White,
                    onClick = { stateManager.onCallBluetoothRouteToggle?.invoke() }
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(iosRed)
                        .clickable {
                            stateManager.onCallHangup?.invoke()
                            stateManager.removeTask(task.id)
                            onCollapse()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CallEnd,
                        contentDescription = "Hang up",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "End",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 10.sp,
                    fontFamily = getCardFont()
                )
            }
        }
    }
}

@Composable
private fun CallControlCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    activeBg: Color,
    activeTint: Color,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(if (active) activeBg else Color.White.copy(alpha = 0.14f))
                .border(0.75.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) activeTint else Color.White,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = if (active) Color.White else Color.White.copy(alpha = 0.65f),
            fontSize = 10.sp,
            fontFamily = getCardFont()
        )
    }
}

// ==========================================
// 3. TIMER / STOPWATCH (EXPANDED)
// ==========================================
@Composable
private fun ExpandedTimerContent(
    task: TimerTask,
    stateManager: IslandStateManager
) {
    val isStopwatch = task.isStopwatch
    val accent = if (isStopwatch) Color(0xFF0A84FF) else Color(0xFFFF9F0A)
    val progress = if (isStopwatch) {
        ((task.remainingSeconds % 60L).toFloat() / 60f).coerceIn(0.04f, 1f)
    } else {
        val total = task.totalSeconds.coerceAtLeast(1L)
        (task.remainingSeconds.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: Nothing Dot Ring with Timer or Stopwatch icon
        NothingDotRing(
            progress = progress,
            sizeDp = 58.dp,
            dotCount = 28,
            activeColor = accent
        ) {
            Icon(
                imageVector = if (isStopwatch) Icons.Default.Timer else Icons.Default.HourglassEmpty,
                contentDescription = if (isStopwatch) "Stopwatch" else "Timer",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        // Center: Label + Large Time
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = task.label.ifEmpty { if (isStopwatch) "Stopwatch" else "Timer" },
                color = accent.copy(alpha = 0.85f),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = getCardFont()
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = formatSeconds(task.remainingSeconds),
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = getCardFont()
            )
        }

        // Right Action Buttons: Cancel/Stop (X) and Pause/Resume (Solid White Circle)
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Cancel (X)
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                    .clickable {
                        stateManager.onTimerCancel?.invoke()
                        stateManager.removeTask(task.id)
                        stateManager.collapseIsland()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Cancel",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Pause / Resume (Solid White Circle with Black Icon)
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable {
                        stateManager.onTimerToggle?.invoke()
                        stateManager.postTask(task.copy(isRunning = !task.isRunning))
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (task.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (task.isRunning) "Pause" else "Resume",
                    tint = Color.Black,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

// ==========================================
// 4. NAVIGATION / MAPS (EXPANDED)
// ==========================================
@Composable
private fun ExpandedNavigationContent(
    task: NavigationTask,
    stateManager: IslandStateManager
) {
    val navBlue = Color(0xFF0A84FF)
    val directionLabel = when (task.direction) {
        NavDirection.TURN_LEFT -> "Turn left"
        NavDirection.TURN_SLIGHT_LEFT -> "Bear left"
        NavDirection.TURN_RIGHT -> "Turn right"
        NavDirection.TURN_SLIGHT_RIGHT -> "Bear right"
        NavDirection.ROUNDABOUT -> "Enter roundabout"
        NavDirection.U_TURN -> "Make a U-turn"
        NavDirection.DESTINATION -> "Approaching destination"
        NavDirection.STRAIGHT -> "Continue straight"
    }

    val headlineText = task.distanceText.ifBlank { directionLabel }
    val bodyInstruction = task.instruction.takeIf {
        it.isNotBlank() &&
            !it.equals(headlineText, ignoreCase = true) &&
            !it.equals(task.distanceText, ignoreCase = true) &&
            !it.equals(task.etaText, ignoreCase = true)
    } ?: directionLabel
    val cleanEtaText = task.etaText.takeIf {
        it.isNotBlank() &&
            !it.equals(headlineText, ignoreCase = true) &&
            !it.equals(bodyInstruction, ignoreCase = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 2.dp)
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
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(navBlue.copy(alpha = 0.2f))
                    .border(1.dp, navBlue.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                val maneuverBmp = task.maneuverBitmap
                if (maneuverBmp != null && !maneuverBmp.isRecycled) {
                    Image(
                        bitmap = maneuverBmp.asImageBitmap(),
                        contentDescription = directionLabel,
                        colorFilter = if (task.tintManeuverWhite) ColorFilter.tint(Color.White) else null,
                        modifier = Modifier.size(30.dp)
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
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = headlineText,
                    color = Color.White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = getCardFont(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = bodyInstruction,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    fontFamily = getCardFont(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (cleanEtaText != null) {
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(navBlue.copy(alpha = 0.2f))
                        .border(1.dp, navBlue.copy(alpha = 0.45f), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = compactNavEta(cleanEtaText),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = getCardFont(),
                        maxLines = 1
                    )
                }
            }
        }

        // Only render route progress bar when notification actually provides progress
        if (task.progressPercent != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.20f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth((task.progressPercent / 100f).coerceIn(0f, 1f))
                        .clip(CircleShape)
                        .background(navBlue)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = task.appName.ifEmpty { "Navigation" },
                color = navBlue,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = getCardFont(),
                maxLines = 1
            )
            Text(
                text = directionLabel,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 12.sp,
                fontFamily = getCardFont(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ==========================================
// 5. VOICE RECORDING (EXPANDED)
// ==========================================
@Composable
private fun ExpandedVoiceRecordingContent(
    task: VoiceRecordingTask,
    stateManager: IslandStateManager
) {
    val nothingRed = Color(0xFFD71921)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Header: Status indicator on left + crisp live duration on right
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (task.isRecording) nothingRed else Color.White.copy(alpha = 0.4f))
                )
                Text(
                    text = if (task.isRecording) "Recording..." else "Recording paused",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = getCardFont()
                )
            }

            Text(
                text = formatSeconds(task.durationSeconds),
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = getCardFont()
            )
        }

        // Bottom: Full-width live running voice listening waveform + Stop / Pause controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiveVoiceWaveform(
                isRecording = task.isRecording,
                isNothingStyle = false,
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
            )

            Spacer(modifier = Modifier.width(14.dp))

            // Right Action Buttons: Stop (White Circle) & Pause
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Stop (Solid White Circle with Black Square)
                Box(
                    modifier = Modifier
                        .size(42.dp)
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
                            .size(14.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.Black)
                    )
                }

                // Pause / Resume
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                        .clickable {
                            val handled = stateManager.onRecordingToggle?.invoke() == true
                            if (handled || task.id == "mic_recording_task" || task.id == "voice_recording_task") {
                                stateManager.postTask(task.copy(isRecording = !task.isRecording))
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (task.isRecording) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Toggle",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

// ==========================================
// 6. CHARGING ALERT (EXPANDED)
// ==========================================
@Composable
private fun ExpandedChargingContent(task: ChargingAlert) {
    val ringColor = when {
        task.isLowBattery -> Color(0xFFEF4444)
        task.isFullyCharged -> Color(0xFF3B82F6)
        else -> Color(0xFF00D26A)
    }

    val subtitle = when {
        task.isLowBattery -> "Low Battery (< 15%)"
        task.isFullyCharged -> "Battery Full (100%)"
        task.wattage.isNotEmpty() -> task.wattage
        else -> "Charging"
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Nothing Dot Ring with Lightning Bolt
        NothingDotRing(
            progress = (task.batteryPercent / 100f).coerceIn(0f, 1f),
            sizeDp = 58.dp,
            dotCount = 28,
            activeColor = ringColor
        ) {
            Icon(
                imageVector = if (task.isLowBattery) Icons.Default.BatteryAlert else Icons.Default.Bolt,
                contentDescription = "Battery Alert",
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(modifier = Modifier.width(20.dp))

        // Right: Large Percentage + Charging Subtitle
        Column {
            Text(
                text = "${task.batteryPercent}%",
                color = Color.White,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = getCardFont(),
                letterSpacing = (-0.5).sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.60f),
                fontSize = 13.5.sp,
                fontFamily = getCardFont()
            )
        }
    }
}

// ==========================================
// 7. EARBUDS CONNECTED (APPLE AIRPODS STYLE EXPANDED)
// ==========================================
@Composable
private fun ExpandedEarbudsContent(task: EarbudsTask) {
    val iosGreen = Color(0xFF30D158)
    val knownBattery = task.overallBattery
        ?: listOfNotNull(task.leftBattery, task.rightBattery)
            .takeIf { it.isNotEmpty() }
            ?.average()
            ?.toInt()

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Sleek Dark Orb with Dual-Stem Earbuds Silhouette
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(Color(0xFF1C1C1E))
                .border(0.75.dp, Color.White.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(30.dp)) {
                val w = size.width
                val h = size.height
                // Left earbud head + stem
                drawCircle(
                    color = Color.White,
                    radius = w * 0.14f,
                    center = androidx.compose.ui.geometry.Offset(w * 0.30f, h * 0.32f)
                )
                drawLine(
                    color = Color.White,
                    start = androidx.compose.ui.geometry.Offset(w * 0.34f, h * 0.38f),
                    end = androidx.compose.ui.geometry.Offset(w * 0.34f, h * 0.78f),
                    strokeWidth = w * 0.11f,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = Color(0xFF1C1C1E),
                    radius = w * 0.04f,
                    center = androidx.compose.ui.geometry.Offset(w * 0.25f, h * 0.31f)
                )

                // Right earbud head + stem
                drawCircle(
                    color = Color.White,
                    radius = w * 0.14f,
                    center = androidx.compose.ui.geometry.Offset(w * 0.70f, h * 0.32f)
                )
                drawLine(
                    color = Color.White,
                    start = androidx.compose.ui.geometry.Offset(w * 0.66f, h * 0.38f),
                    end = androidx.compose.ui.geometry.Offset(w * 0.66f, h * 0.78f),
                    strokeWidth = w * 0.11f,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = Color(0xFF1C1C1E),
                    radius = w * 0.04f,
                    center = androidx.compose.ui.geometry.Offset(w * 0.75f, h * 0.31f)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Center: "Connected" + Bold Device Name + Optional L/R/Case detail
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = if (task.isConnected) "Connected" else "Disconnected",
                color = Color(0xFF8E8E93),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = getCardFont(),
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = task.deviceName.ifEmpty { "Earbuds" },
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = getCardFont(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val detailParts = listOfNotNull(
                task.leftBattery?.let { "L $it%" },
                task.rightBattery?.let { "R $it%" },
                task.caseBattery?.let { "Case $it%" }
            )
            if (detailParts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = detailParts.joinToString(" • "),
                    color = Color.White.copy(alpha = 0.60f),
                    fontSize = 11.sp,
                    fontFamily = getCardFont(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Right: Apple Circular Battery Gauge Ring (or Crisp Connected Audio Badge)
        if (knownBattery != null) {
            val pctFraction = (knownBattery / 100f).coerceIn(0f, 1f)
            val ringColor = if (knownBattery <= 15) Color(0xFFFF3B30) else iosGreen
            Box(
                modifier = Modifier.size(46.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeW = 3.5.dp.toPx()
                    drawCircle(
                        color = Color.White.copy(alpha = 0.18f),
                        style = Stroke(width = strokeW)
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = pctFraction * 360f,
                        useCenter = false,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = "$knownBattery%",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = getCardFont()
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(iosGreen.copy(alpha = 0.18f))
                    .border(1.dp, iosGreen.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.BluetoothConnected,
                    contentDescription = "Connected",
                    tint = iosGreen,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

// ==========================================
// 8. HOTSPOT / TETHERING (EXPANDED)
// ==========================================
@Composable
private fun ExpandedHotspotContent(task: HotspotTask) {
    val deviceCount = task.connectedDevices ?: 0
    val iosGreen = Color(0xFF30D158)
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: Dotted Antenna Waves
        NothingHotspotWaves(sizeDp = 54.dp)

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Hotspot on",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = getCardFont()
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (deviceCount == 1) "1 device connected" else "$deviceCount devices connected",
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 12.5.sp,
                fontFamily = getCardFont()
            )
        }

        // Read-only connected device count badge
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(iosGreen.copy(alpha = 0.16f))
                .border(1.dp, iosGreen.copy(alpha = 0.4f), RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Devices,
                contentDescription = "Connected Devices",
                tint = iosGreen,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "$deviceCount",
                color = Color.White,
                fontSize = 13.sp,
                fontFamily = getCardFont(),
                fontWeight = FontWeight.Bold
            )
        }
    }
}

// ==========================================
// 9. SILENT / VIBRATE / RING & SYSTEM ALERTS (EXPANDED)
// ==========================================
@Composable
private fun ExpandedRingerContent(task: RingerAlert) {
    val tint = when (task.state) {
        RingerState.SILENT -> Color(0xFFD71921)
        RingerState.VIBRATE -> Color(0xFFFF9F0A)
        RingerState.RING -> Color(0xFF00D26A)
    }
    val icon = when (task.state) {
        RingerState.SILENT -> Icons.Default.NotificationsOff
        RingerState.VIBRATE -> Icons.Default.Vibration
        RingerState.RING -> Icons.Default.NotificationsActive
    }
    val titleText = when (task.state) {
        RingerState.SILENT -> "Silent mode on"
        RingerState.VIBRATE -> "Vibrate mode on"
        RingerState.RING -> "Sound mode on"
    }
    val subText = when (task.state) {
        RingerState.SILENT -> "Calls & notifications muted"
        RingerState.VIBRATE -> "Ringer set to vibrate"
        RingerState.RING -> "Ringer alerts enabled"
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.18f))
                .border(1.dp, tint.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = titleText,
                tint = tint,
                modifier = Modifier.size(26.dp)
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column {
            Text(
                text = titleText,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = getCardFont()
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subText,
                color = Color.White.copy(alpha = 0.60f),
                fontSize = 12.5.sp,
                fontFamily = getCardFont()
            )
        }
    }
}

@Composable
private fun ExpandedBluetoothContent(task: BluetoothAlert) {
    val btBlue = if (task.isConnected) Color(0xFF0A84FF) else Color(0xFF71717A)
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(btBlue.copy(alpha = 0.18f))
                .border(1.dp, btBlue.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Bluetooth,
                contentDescription = "Bluetooth",
                tint = btBlue,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(
                text = task.deviceName,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = getCardFont(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = when {
                    task.batteryPercent != null -> "Battery ${task.batteryPercent}%"
                    task.isConnected -> "Connected"
                    else -> "Disconnected"
                },
                color = Color.White.copy(alpha = 0.60f),
                fontSize = 12.5.sp,
                fontFamily = getCardFont()
            )
        }
    }
}

@Composable
private fun ExpandedFlashlightContent(
    task: FlashlightAlert,
    stateManager: IslandStateManager
) {
    val torchYellow = if (task.isEnabled) Color(0xFFFFD60A) else Color(0xFF71717A)
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(torchYellow.copy(alpha = 0.18f))
                    .border(1.dp, torchYellow.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (task.isEnabled) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                    contentDescription = "Flashlight",
                    tint = torchYellow,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = if (task.isEnabled) "Flashlight On" else "Flashlight Off",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = getCardFont()
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (task.isEnabled) "Rear LED torch active" else "Torch turned off",
                    color = Color.White.copy(alpha = 0.60f),
                    fontSize = 12.sp,
                    fontFamily = getCardFont()
                )
            }
        }
        if (task.isEnabled) {
            Button(
                onClick = {
                    stateManager.onTorchTurnOff?.invoke()
                    stateManager.collapseIsland()
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF202020)),
                shape = RoundedCornerShape(18.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, torchYellow.copy(alpha = 0.45f)),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Text(
                    text = "Turn off",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontFamily = getCardFont(),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun ExpandedDndContent(task: DndAlert) {
    val accent = if (task.isEnabled) Color(0xFFBF5AF2) else Color(0xFF71717A)
    ExpandedSimpleAlertCard(
        icon = Icons.Default.DoNotDisturbOn,
        accent = accent,
        title = if (task.isEnabled) "Do Not Disturb On" else "Do Not Disturb Off",
        subtitle = if (task.isEnabled) "Interruptions paused" else "All alerts allowed"
    )
}

@Composable
private fun ExpandedFlightModeContent(task: FlightModeAlert) {
    val accent = if (task.isEnabled) Color(0xFFFF9F0A) else Color(0xFF00D26A)
    ExpandedSimpleAlertCard(
        icon = Icons.Default.AirplanemodeActive,
        accent = accent,
        title = if (task.isEnabled) "Airplane Mode On" else "Airplane Mode Off",
        subtitle = if (task.isEnabled) "Wireless radios disabled" else "Wireless radios active"
    )
}

@Composable
private fun ExpandedFaceUnlockContent(task: FaceUnlockAlert) {
    val isNothing = LocalCardTheme.current == IslandTheme.NOTHING
    val isUnlocked = !task.isUnlocking && !task.isError
    val accent = when {
        task.isError -> Color(0xFFD71921)
        isUnlocked -> if (isNothing) Color.White else Color(0xFF10B981)
        else -> if (isNothing) Color.White else Color(0xFF60A5FA)
    }
    val statusTitle = when {
        task.isError -> "Try Again"
        isUnlocked -> "Unlocked"
        else -> "Scanning"
    }
    val statusSubtitle = when {
        task.isError -> "Face not recognized"
        isUnlocked -> "Biometric verification"
        else -> "Looking for face..."
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.42f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                CutoutCameraScanner(
                    isUnlocking = task.isUnlocking,
                    isError = task.isError,
                    theme = LocalCardTheme.current,
                    sizeDp = 28.dp
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = statusTitle,
                    color = if (task.isError) Color(0xFFD71921) else if (isUnlocked && !isNothing) Color(0xFF10B981) else Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = getCardFont()
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = statusSubtitle,
                    color = Color.White.copy(alpha = 0.60f),
                    fontSize = 12.5.sp,
                    fontFamily = getCardFont()
                )
            }
        }

        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.14f))
                .border(1.dp, accent.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            AnimatedApplePadlock(
                isUnlocking = task.isUnlocking,
                isError = task.isError,
                theme = LocalCardTheme.current,
                sizeDp = 24.dp
            )
        }
    }
}

@Composable
private fun ExpandedScreenshotContent(task: ScreenshotAlert) {
    ExpandedSimpleAlertCard(
        icon = Icons.Default.Screenshot,
        accent = Color(0xFF0A84FF),
        title = "Screenshot Saved",
        subtitle = "Captured to gallery"
    )
}

@Composable
private fun ExpandedSimpleAlertCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.18f))
                .border(1.dp, accent.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(
                text = title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = getCardFont()
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.60f),
                fontSize = 12.5.sp,
                fontFamily = getCardFont()
            )
        }
    }
}

@Composable
private fun ExpandedWifiContent(task: WifiAlert) {
    val wifiColor = if (task.isConnected) Color(0xFF0A84FF) else Color(0xFF71717A)
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(wifiColor.copy(alpha = 0.18f))
                .border(1.dp, wifiColor.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (task.isConnected) Icons.Default.Wifi else Icons.Default.WifiOff,
                contentDescription = "Wi-Fi",
                tint = wifiColor,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(
                text = task.label,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = getCardFont()
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (task.isConnected) "Wireless network active" else "Wireless radio turned off",
                color = Color.White.copy(alpha = 0.60f),
                fontSize = 12.5.sp,
                fontFamily = getCardFont()
            )
        }
    }
}

// ==========================================
// 10. DELIVERY & CAB / RIDE LIVE ACTIVITY (EXPANDED)
// ==========================================
@Composable
private fun ExpandedDeliveryRideContent(
    task: DeliveryRideTask,
    stateManager: IslandStateManager,
    onCollapse: () -> Unit
) {
    val context = LocalContext.current
    val accent = deliveryRideAccent(task)
    val stages = remember(task.kind, task.stageLabels) {
        if (task.stageLabels.size == 4) {
            task.stageLabels
        } else if (task.kind == DeliveryRideKind.CAB_RIDE) {
            listOf("Booked", "Arriving", "At Pickup", "On Trip")
        } else {
            listOf("Confirmed", "Preparing", "On Way", "Arriving")
        }
    }
    val activeIdx = task.currentStageIndex.coerceIn(0, 3)
    val rawFraction = ((task.progressPercent ?: ((activeIdx + 1) * 25)) / 100f).coerceIn(0.08f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "delivery_progress"
    )

    fun openTrackerApp() {
        val sent = if (task.contentIntent != null) {
            runCatching {
                sendNotificationPendingIntent(context, task.contentIntent)
                true
            }.getOrDefault(false)
        } else {
            false
        }
        onCollapse()
        if (!sent && task.packageName.isNotBlank()) {
            stateManager.onAppLaunchRequest?.invoke(task.packageName)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable { openTrackerApp() },
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Header Row: App/Vehicle Badge + Headline & Status + Prominent ETA Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (task.appIcon != null) {
                Image(
                    bitmap = task.appIcon.asImageBitmap(),
                    contentDescription = task.appName,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, accent.copy(alpha = 0.50f), RoundedCornerShape(12.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.20f))
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = deliveryRideIcon(task.kind),
                        contentDescription = deliveryRideTagLabel(task),
                        tint = accent,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = deliveryRideTagLabel(task),
                    color = accent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = getCardFont(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = task.title.ifBlank { "Live Status" },
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = getCardFont(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (task.statusText.isNotBlank()) {
                    Text(
                        text = task.statusText,
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 12.sp,
                        fontFamily = getCardFont(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (task.etaText.isNotBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.18f))
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = task.etaText,
                        color = accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = getCardFont(),
                        maxLines = 1
                    )
                }
            }
        }

        // Middle: 4-Stage Milestone Stepper + Leading Vehicle/Courier Tracker
        Column(modifier = Modifier.fillMaxWidth()) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                val edgePad = 10.dp
                val trackSpan = (maxWidth - edgePad * 2).coerceAtLeast(1.dp)

                // Background track aligned cleanly between center of first & last milestone dots
                Box(
                    modifier = Modifier
                        .padding(horizontal = edgePad)
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                )
                // Active filled track ending strictly at the vehicle icon center
                Box(
                    modifier = Modifier
                        .padding(start = edgePad)
                        .width(trackSpan * animatedFraction)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                // 4 Stage Milestone Dots
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    stages.indices.forEach { idx ->
                        val reached = animatedFraction >= (idx / 3f) - 0.02f || idx <= activeIdx
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (reached) accent else Color(0xFF27272A))
                                .then(
                                    if (!reached) Modifier.border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                    else Modifier
                                )
                        )
                    }
                }
                // Moving Vehicle / Courier Badge locked to the leading tip of animatedFraction
                Box(
                    modifier = Modifier
                        .offset(x = trackSpan * animatedFraction)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(accent)
                        .border(1.5.dp, Color.Black, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = deliveryRideIcon(task.kind),
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                stages.forEachIndexed { idx, label ->
                    Text(
                        text = label,
                        color = when {
                            idx == activeIdx -> Color.White
                            idx < activeIdx -> Color.White.copy(alpha = 0.70f)
                            else -> Color.White.copy(alpha = 0.38f)
                        },
                        fontSize = 9.5.sp,
                        fontWeight = if (idx == activeIdx) FontWeight.SemiBold else FontWeight.Normal,
                        fontFamily = getCardFont(),
                        maxLines = 1
                    )
                }
            }
        }

        // Bottom: Optional OTP / Vehicle Code Badge + Action Button
        if (task.otpOrCodeText.isNotBlank() || task.actionTitle.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (task.otpOrCodeText.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = task.otpOrCodeText,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1
                        )
                    }
                } else {
                    Text(
                        text = "Tap card to open ${task.appName.ifBlank { "app" }}",
                        color = Color.White.copy(alpha = 0.45f),
                        fontSize = 11.sp,
                        fontFamily = getCardFont(),
                        maxLines = 1
                    )
                }

                if (task.actionTitle.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(accent.copy(alpha = 0.22f))
                            .border(0.75.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .clickable {
                                val targetIntent = task.actionIntent ?: task.contentIntent
                                if (targetIntent != null) {
                                    sendNotificationPendingIntent(context, targetIntent)
                                    onCollapse()
                                } else {
                                    openTrackerApp()
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = task.actionTitle,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = getCardFont(),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// 10b. PROGRESS & SHARING (EXPANDED)
// ==========================================
@Composable
private fun ExpandedProgressContent(task: ProgressTask) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = task.title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = getCardFont()
            )
            Text(
                text = "${task.progressPercent}%",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = getCardFont()
            )
        }

        // Progress Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.20f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((task.progressPercent / 100f).coerceIn(0f, 1f))
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }

        Text(
            text = task.speedText,
            color = Color.White.copy(alpha = 0.50f),
            fontSize = 12.sp,
            fontFamily = getCardFont()
        )
    }
}

private fun launchNotificationTarget(
    context: Context,
    task: NotificationTask,
    stateManager: IslandStateManager,
    onCollapse: () -> Unit
) {
    onCollapse()
    if (!sendNotificationPendingIntent(context, task.contentIntent)) {
        stateManager.onAppLaunchRequest?.invoke(task.packageName)
    }
}

// ==========================================
// 11. NOTIFICATIONS (EXPANDED)
// ==========================================
@Composable
private fun ExpandedNotificationContent(
    task: NotificationTask,
    stateManager: IslandStateManager,
    onCollapse: () -> Unit
) {
    val context = LocalContext.current
    var replyText by remember(task.id) { mutableStateOf("") }
    var showInlineReply by remember(task.id) { mutableStateOf(false) }
    val config by remember {
        com.dynamicisland.app.manager.SettingsRepository.getInstance(context).configFlow
    }.collectAsState()

    val appAccent = remember(task.packageName, task.accentColor) {
        when {
            task.packageName.contains("whatsapp") -> Color(0xFF25D366)
            task.accentColor != null -> Color(task.accentColor)
            else -> Color(0xFF0A84FF)
        }
    }

    DisposableEffect(task.id) {
        onDispose {
            stateManager.setKeyboardInputActive(false)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Scrollable top body (Avatar + Header + Message + optional BigPicture); whole notification card is clickable to open app.
        Column(
            modifier = Modifier
                .weight(1f, fill = true)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                // Circular Contact Avatar (or initial / app icon fallback)
                val avatarBitmap = task.largeIcon ?: task.appIcon
                if (avatarBitmap != null) {
                    Image(
                        bitmap = avatarBitmap.asImageBitmap(),
                        contentDescription = "Avatar",
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .size(46.dp)
                            .clip(CircleShape)
                            .border(0.75.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        val initial = task.title.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()
                        if (initial != null) {
                            Text(
                                text = initial.toString(),
                                color = Color.Black,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = getCardFont()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = "Notification",
                                tint = Color.Black,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${task.appName} • Now",
                        color = appAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = getCardFont(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = task.title.ifEmpty { task.appName },
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = getCardFont(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = task.message,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                        fontFamily = getCardFont(),
                        maxLines = config.maxNotificationLines.coerceAtLeast(2),
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Optional BigPicture Image (e.g. WhatsApp photo attachment)
            if (config.showNotificationImages && task.bigPicture != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Image(
                    bitmap = task.bigPicture.asImageBitmap(),
                    contentDescription = "Attachment",
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp, max = 96.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(0.5.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
                )
            }
        }

        // Bottom Controls: Unclipped Action Pills [Reply] [Mark as read] [Mute] OR Inline Quick Reply Box
        val keyboardController = LocalSoftwareKeyboardController.current
        if (showInlineReply && config.enableInlineReply && task.replyActionIntent != null) {
            val replyFocusRequester = remember { FocusRequester() }
            LaunchedEffect(showInlineReply) {
                if (showInlineReply) {
                    stateManager.setKeyboardInputActive(true)
                    kotlinx.coroutines.delay(60L)
                    try {
                        replyFocusRequester.requestFocus()
                        keyboardController?.show()
                    } catch (_: Exception) {}
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(22.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Cancel Reply",
                    tint = Color.White.copy(alpha = 0.65f),
                    modifier = Modifier
                        .size(20.dp)
                        .clickable {
                            keyboardController?.hide()
                            showInlineReply = false
                            stateManager.setKeyboardInputActive(false)
                        }
                )
                Spacer(modifier = Modifier.width(8.dp))
                androidx.compose.foundation.text.BasicTextField(
                    value = replyText,
                    onValueChange = {
                        replyText = it
                        stateManager.setKeyboardInputActive(true)
                    },
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontFamily = getCardFont()
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(replyFocusRequester)
                        .onFocusChanged { focusState ->
                            if (focusState.isFocused) {
                                stateManager.setKeyboardInputActive(true)
                            }
                        },
                    singleLine = true,
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(appAccent),
                    decorationBox = { innerTextField ->
                        if (replyText.isEmpty()) {
                            Text(
                                text = task.replyLabel ?: "Reply to ${task.title}...",
                                color = Color.White.copy(alpha = 0.45f),
                                fontSize = 13.sp,
                                fontFamily = getCardFont(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                )
                if (replyText.isNotBlank()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(appAccent)
                            .clickable {
                                keyboardController?.hide()
                                stateManager.sendInlineReply(
                                    context = context,
                                    replyIntent = task.replyActionIntent,
                                    resultKey = task.replyResultKey,
                                    replyText = replyText
                                )
                                replyText = ""
                                showInlineReply = false
                                stateManager.setKeyboardInputActive(false)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        } else {
            val displayActions = remember(task.id, task.actions, task.replyActionIntent, config.enableInlineReply) {
                if (task.actions.isNotEmpty()) {
                    task.actions.take(3)
                } else if (config.enableInlineReply && task.replyActionIntent != null) {
                    listOf(NotificationActionItem(title = task.replyLabel ?: "Reply", actionIntent = task.replyActionIntent))
                } else {
                    emptyList()
                }
            }
            if (displayActions.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .heightIn(min = 38.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    displayActions.forEach { act ->
                        val isReplyAction = config.enableInlineReply &&
                            task.replyActionIntent != null &&
                            (act.title.contains("reply", ignoreCase = true) || act.actionIntent == task.replyActionIntent)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 36.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable {
                                    if (isReplyAction) {
                                        stateManager.setKeyboardInputActive(true)
                                        showInlineReply = true
                                    } else {
                                        sendNotificationPendingIntent(context, act.actionIntent)
                                        onCollapse()
                                        stateManager.removeTask(task.id)
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = act.title,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = getCardFont(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 12. AMBIENT NOTCH IDLE (EXPANDED)
// ==========================================
@Composable
private fun ExpandedAmbientContent(
    stateManager: IslandStateManager,
    onCollapse: () -> Unit
) {
    val context = LocalContext.current
    val sdfTime = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val sdfDate = remember { SimpleDateFormat("EEE, dd MMM", Locale.getDefault()) }
    var timeText by remember { mutableStateOf(sdfTime.format(Date())) }
    var dateText by remember { mutableStateOf(sdfDate.format(Date())) }

    LaunchedEffect(Unit) {
        while (true) {
            timeText = sdfTime.format(Date())
            dateText = sdfDate.format(Date())
            kotlinx.coroutines.delay(1000L)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Center: Time and Date
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val isNothing = LocalCardTheme.current == IslandTheme.NOTHING
            Text(
                text = timeText,
                color = Color.White,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = if (isNothing) DotoFontFamily else getCardFont(),
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = dateText,
                color = Color.White.copy(alpha = 0.60f),
                fontSize = 13.sp,
                fontFamily = getCardFont()
            )
        }

        // Bottom Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Nothing OS 3.0",
                color = Color.White.copy(alpha = 0.35f),
                fontSize = 11.sp,
                fontFamily = getCardFont()
            )

            Button(
                onClick = {
                    onCollapse()
                    try {
                        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(launchIntent)
                    } catch (_: Exception) {}
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF222222)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.height(32.dp)
            ) {
                Text(
                    text = "Settings",
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontFamily = getCardFont()
                )
            }
        }
    }
}

// ==========================================
// GENERIC FALLBACK
// ==========================================
@Composable
private fun ExpandedGenericContent(task: IslandTask) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = task.id,
            color = Color.White,
            fontSize = 15.sp,
            fontFamily = getCardFont()
        )
    }
}

internal fun formatTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0L)
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return String.format("%d:%02d", mins, secs)
}

internal fun sendNotificationPendingIntent(
    context: Context,
    pendingIntent: android.app.PendingIntent?
): Boolean {
    if (pendingIntent == null) return false
    return try {
        val fillIn = Intent()
        if (Build.VERSION.SDK_INT >= 34) {
            val optionsBundle = ActivityOptions.makeBasic().apply {
                setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                )
            }.toBundle()
            pendingIntent.send(context, 0, fillIn, null, null, null, optionsBundle)
        } else {
            pendingIntent.send(context, 0, fillIn)
        }
        true
    } catch (e: Exception) {
        android.util.Log.w("DynamicIsland", "PendingIntent send failed", e)
        false
    }
}

internal fun formatSeconds(seconds: Long): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return String.format("%d:%02d", mins, secs)
}
