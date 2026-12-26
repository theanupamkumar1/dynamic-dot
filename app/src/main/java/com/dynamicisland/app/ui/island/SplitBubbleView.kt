package com.dynamicisland.app.ui.island

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dynamicisland.app.model.*

@Composable
fun SplitBubbleView(
    task: IslandTask?,
    sizeDp: Float,
    theme: IslandTheme = IslandTheme.REGULAR,
    dynamicWaveColor: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (task == null) return

    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .shadow(
                elevation = 6.dp,
                shape = CircleShape,
                ambientColor = Color(0x66000000),
                spotColor = Color(0x88000000),
                clip = false
            )
            .clip(CircleShape)
            .background(Color.Black)
            .then(
                if (theme == IslandTheme.NOTHING) {
                    Modifier.border(1.dp, Color(0xFF242424), CircleShape)
                } else {
                    Modifier.border(
                        width = 0.75.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.28f),
                                Color.White.copy(alpha = 0.08f)
                            )
                        ),
                        shape = CircleShape
                    )
                }
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        when (task) {
            is TimerTask -> {
                val min = task.remainingSeconds / 60
                val sec = task.remainingSeconds % 60
                val bubbleColor = if (theme == IslandTheme.NOTHING) {
                    if (task.isStopwatch) Color.White else NothingRed
                } else {
                    if (task.isStopwatch) Color(0xFF0A84FF) else Color(0xFFFF9F0A)
                }
                Text(
                    text = String.format("%d:%02d", min, sec),
                    color = if (task.isRunning) bubbleColor else bubbleColor.copy(alpha = 0.65f),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = if (theme == IslandTheme.NOTHING) DotoFontFamily else FontFamily.Default,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                )
            }
            is MediaTask -> {
                val waveColor = if (theme == IslandTheme.NOTHING) {
                    Color.White
                } else if (dynamicWaveColor && task.accentColor != null) {
                    Color(task.accentColor)
                } else {
                    Color(0xFF22C55E)
                }
                AudioVisualizerView(
                    isPlaying = task.isPlaying,
                    barColor = waveColor,
                    theme = IslandTheme.REGULAR,
                    width = 14.dp,
                    height = 12.dp
                )
            }
            is NavigationTask -> {
                val navColor = if (theme == IslandTheme.NOTHING) NothingRed else Color(0xFF0A84FF)
                val maneuverBmp = task.maneuverBitmap
                if (maneuverBmp != null && !maneuverBmp.isRecycled) {
                    Image(
                        bitmap = maneuverBmp.asImageBitmap(),
                        contentDescription = "Nav",
                        colorFilter = if (task.tintManeuverWhite) ColorFilter.tint(navColor) else null,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = when (task.direction) {
                            NavDirection.TURN_LEFT, NavDirection.TURN_SLIGHT_LEFT -> Icons.Default.TurnLeft
                            NavDirection.TURN_RIGHT, NavDirection.TURN_SLIGHT_RIGHT -> Icons.Default.TurnRight
                            NavDirection.U_TURN -> Icons.Default.UTurnLeft
                            NavDirection.ROUNDABOUT -> Icons.Default.Refresh
                            NavDirection.DESTINATION -> Icons.Default.Flag
                            else -> Icons.Default.Straight
                        },
                        contentDescription = "Nav",
                        tint = navColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            is CallTask -> {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = "Call",
                    tint = Color(0xFF30D158),
                    modifier = Modifier.size(16.dp)
                )
            }
            is ChargingAlert -> {
                Icon(
                    imageVector = Icons.Default.Bolt,
                    contentDescription = "Charging",
                    tint = Color(0xFF30D158),
                    modifier = Modifier.size(16.dp)
                )
            }
            is BluetoothAlert -> {
                Icon(
                    imageVector = Icons.Default.Bluetooth,
                    contentDescription = "Bluetooth",
                    tint = Color(0xFF0A84FF),
                    modifier = Modifier.size(16.dp)
                )
            }
            is EarbudsTask -> {
                Icon(
                    imageVector = Icons.Default.Headphones,
                    contentDescription = "Earbuds",
                    tint = Color(0xFF30D158),
                    modifier = Modifier.size(16.dp)
                )
            }
            is FlashlightAlert -> {
                Icon(
                    imageVector = if (task.isEnabled) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                    contentDescription = "Flashlight",
                    tint = Color(0xFFFFD60A),
                    modifier = Modifier.size(15.dp)
                )
            }
            is HotspotTask -> {
                Icon(
                    imageVector = Icons.Default.Link,
                    contentDescription = "Hotspot",
                    tint = Color(0xFF30D158),
                    modifier = Modifier.size(15.dp)
                )
            }
            is WifiAlert -> {
                Icon(
                    imageVector = if (task.isConnected) Icons.Default.Wifi else Icons.Default.WifiOff,
                    contentDescription = "Wi-Fi",
                    tint = if (task.isConnected) Color(0xFF22C55E) else Color(0xFF71717A),
                    modifier = Modifier.size(15.dp)
                )
            }
            is DeliveryRideTask -> {
                Icon(
                    imageVector = deliveryRideIcon(task.kind),
                    contentDescription = task.appName.ifBlank { "Delivery / Ride" },
                    tint = if (theme == IslandTheme.NOTHING) NothingRed else deliveryRideAccent(task),
                    modifier = Modifier.size(16.dp)
                )
            }
            is ProgressTask -> {
                Text(
                    text = "${task.progressPercent}%",
                    color = if (theme == IslandTheme.NOTHING) NothingRed else Color.White,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = if (theme == IslandTheme.NOTHING) DotoFontFamily else FontFamily.Default,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                )
            }
            is SecondaryCalibrationTask -> {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF30D158)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                    )
                }
            }
            is FaceUnlockAlert -> {
                AnimatedApplePadlock(
                    isUnlocking = task.isUnlocking,
                    isError = task.isError,
                    theme = theme,
                    sizeDp = 15.dp
                )
            }
            is NotificationTask -> {
                if (task.appIcon != null) {
                    Image(
                        bitmap = task.appIcon.asImageBitmap(),
                        contentDescription = task.appName,
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = task.appName,
                        tint = task.accentColor?.let { Color(it) } ?: Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            else -> {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = "Alert",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
