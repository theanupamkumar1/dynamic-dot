package com.dynamicisland.app.ui.settings

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dynamicisland.app.manager.SettingsRepository
import com.dynamicisland.app.model.CutoutConfig
import com.dynamicisland.app.util.NativeHeadsUpHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val PREFERRED_PREVIEW_PACKAGES = listOf(
    "com.whatsapp",
    "com.instagram.android",
    "com.google.android.gm",
    "com.spotify.music",
    "com.google.android.youtube",
    "org.telegram.messenger",
    "com.google.android.apps.messaging",
    "com.google.android.dialer"
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ActivitiesTabContent(
    context: Context,
    config: CutoutConfig,
    isNothing: Boolean,
    hasSecureHeadsUpPermission: Boolean,
    hasCompanionAssociation: Boolean,
    nativeHeadsUpEnabled: Boolean,
    settingsRepo: SettingsRepository,
    onNativeHeadsUpChanged: (Boolean) -> Unit,
    onCompanionAssociated: () -> Unit,
    onOpenAppsSheet: () -> Unit
) {
    val companionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK || NativeHeadsUpHelper.hasCompanionDeviceAssociation(context)) {
            onCompanionAssociated()
            Toast.makeText(
                context,
                "One-Tap Channel Mode enabled! Native pop-ups will stay hidden.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val startCompanionPairing = {
        val activity = context as? Activity
        if (activity != null) {
            NativeHeadsUpHelper.requestCompanionAssociation(
                activity = activity,
                launcher = companionLauncher,
                onAssociated = {
                    onCompanionAssociated()
                    Toast.makeText(
                        context,
                        "One-Tap Channel Mode enabled!",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                onError = { msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            )
        }
    }
    // 1. Exclusive Features (Carousel Demo + Toggles)
    FlagshipSectionLabel(text = "Exclusive Features", isNothing = isNothing)
    Spacer(modifier = Modifier.height(10.dp))

    val pagerState = rememberPagerState(pageCount = { 2 })
    val scope = rememberCoroutineScope()

    FlagshipCard(isNothing = isNothing) {
        // Feature selector pills above sample animation carousel
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(FlagshipColors.canvas(isNothing))
                .border(1.dp, FlagshipColors.cardBorder(isNothing), RoundedCornerShape(14.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("Dual Split", "Triple Split").forEachIndexed { index, label ->
                val selected = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .then(
                            if (selected) Modifier.background(FlagshipColors.accentPrimary(isNothing))
                            else Modifier
                        )
                        .clickable { scope.launch { pagerState.animateScrollToPage(index) } }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (selected) Color.White else FlagshipColors.inkMuted(isNothing),
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontFamily = if (selected && isNothing) FontFamily.Monospace else FontFamily.Default
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Animated sample carousel showing each Exclusive Feature in action
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(FlagshipColors.canvas(isNothing))
                .border(1.dp, FlagshipColors.cardBorder(isNothing), RoundedCornerShape(16.dp))
        ) { page ->
            when (page) {
                0 -> DualSplitSampleAnimation(isNothing = isNothing)
                else -> TripleStackSampleAnimation(isNothing = isNothing)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Carousel dot indicators
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(2) { idx ->
                val active = pagerState.currentPage == idx
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .width(if (active) 16.dp else 6.dp)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) FlagshipColors.accentPrimary(isNothing)
                            else FlagshipColors.inkPrimary(isNothing).copy(alpha = 0.18f)
                        )
                )
            }
        }

        FlagshipDivider(isNothing)

        FlagshipToggleRow(
            title = "Dual-Island Split",
            subtitle = "Detach secondary bubble for 2 live activities",
            checked = config.enableAutoSplit,
            isNothing = isNothing,
            onCheckedChange = { settingsRepo.updateConfig(config.copy(enableAutoSplit = it)) }
        )
        FlagshipDivider(isNothing)
        FlagshipToggleRow(
            title = "Triple-Pill Split",
            subtitle = "Show left & right bubbles beside main pill for 3 live activities",
            checked = config.enableTrippleStack,
            isNothing = isNothing,
            onCheckedChange = { settingsRepo.updateConfig(config.copy(enableTrippleStack = it)) }
        )
    }

    Spacer(modifier = Modifier.height(20.dp))

    // 2. Preferences Section (Native Pop-ups & Landscape Position)
    FlagshipSectionLabel(text = "Preferences", isNothing = isNothing)
    Spacer(modifier = Modifier.height(10.dp))

    FlagshipCard(isNothing = isNothing) {
        FlagshipToggleRow(
            title = "Hide Native Android Pop-Ups",
            subtitle = NativeHeadsUpHelper.resolveSummary(
                hideNativePopups = config.blockNativeHeadsUp,
                hasSecurePermission = hasSecureHeadsUpPermission,
                hasCompanionAssociation = hasCompanionAssociation,
                nativeHeadsUpCurrentlyEnabled = nativeHeadsUpEnabled
            ),
            checked = config.blockNativeHeadsUp,
            isNothing = isNothing,
            onCheckedChange = { checked ->
                settingsRepo.updateConfig(config.copy(blockNativeHeadsUp = checked))
                if (hasSecureHeadsUpPermission) {
                    NativeHeadsUpHelper.applyNativeHeadsUpChoice(context, checked)
                } else if (hasCompanionAssociation) {
                    NativeHeadsUpHelper.triggerChannelSync(context)
                } else if (checked) {
                    startCompanionPairing()
                }
                onNativeHeadsUpChanged(NativeHeadsUpHelper.isNativeHeadsUpEnabled(context))
            }
        )
        if (config.blockNativeHeadsUp) {
            if (!hasSecureHeadsUpPermission && !hasCompanionAssociation) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { startCompanionPairing() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FlagshipColors.accentPrimary(isNothing),
                        contentColor = FlagshipColors.accentOnPrimary(isNothing)
                    )
                ) {
                    Text(
                        text = "Enable One-Tap Mode (Pick Any Device)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { NativeHeadsUpHelper.openSystemNotificationSettings(context) },
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, FlagshipColors.cardBorder(isNothing)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("App Pop-Up Settings", fontSize = 11.5.sp, color = FlagshipColors.inkPrimary(isNothing))
            }
        }

        FlagshipDivider(isNothing)

        Text(
            text = "Landscape Mode",
            color = FlagshipColors.inkPrimary(isNothing),
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = "Position at top/camera, hide in all landscape apps, or hide in games only",
            color = FlagshipColors.inkMuted(isNothing),
            fontSize = 11.5.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlagshipSegmentedControl(
            options = listOf("Top", "Camera", "Hide All", "Games"),
            selectedIndex = when (config.landscapePosition) {
                "camera" -> 1
                "hide" -> 2
                "games" -> 3
                else -> 0
            },
            isNothing = isNothing,
            onSelect = { idx ->
                val mode = when (idx) {
                    1 -> "camera"
                    2 -> "hide"
                    3 -> "games"
                    else -> "top"
                }
                settingsRepo.updateConfig(config.copy(landscapePosition = mode))
            }
        )
    }

    Spacer(modifier = Modifier.height(20.dp))

    // 3. Interactive Messages & Media
    FlagshipSectionLabel(text = "Interactive Messages & Media", isNothing = isNothing)
    Spacer(modifier = Modifier.height(10.dp))

    FlagshipCard(isNothing = isNothing) {
        FlagshipToggleRow(
            title = "Inline Quick Reply",
            subtitle = "Reply to chats directly inside expanded card",
            checked = config.enableInlineReply,
            isNothing = isNothing,
            onCheckedChange = { settingsRepo.updateConfig(config.copy(enableInlineReply = it)) }
        )
        FlagshipDivider(isNothing)
        FlagshipToggleRow(
            title = "Inline Media Previews",
            subtitle = "Show photo attachments in expanded card",
            checked = config.showNotificationImages,
            isNothing = isNothing,
            onCheckedChange = { settingsRepo.updateConfig(config.copy(showNotificationImages = it)) }
        )
    }

    Spacer(modifier = Modifier.height(20.dp))

    // 4. Compact Notification Sources Bar
    FlagshipSectionLabel(text = "Notification Sources", isNothing = isNothing)
    Spacer(modifier = Modifier.height(10.dp))

    var sourcePreviewIcons by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    LaunchedEffect(config.allowedPackages) {
        sourcePreviewIcons = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val bitmaps = mutableListOf<Bitmap>()
            if (config.allowedPackages.isNotEmpty()) {
                for (pkg in config.allowedPackages.sorted().take(4)) {
                    try {
                        bitmaps.add(drawableToAppBitmap(pm.getApplicationIcon(pkg)))
                    } catch (_: Exception) {}
                }
            } else {
                val intent = Intent(Intent.ACTION_MAIN, null).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                }
                val launcherPkgs = try {
                    pm.queryIntentActivities(intent, 0)
                        .map { it.activityInfo.packageName }
                        .filter { it != context.packageName }
                        .distinct()
                } catch (_: Exception) {
                    emptyList()
                }
                val ordered = (PREFERRED_PREVIEW_PACKAGES.filter { it in launcherPkgs } +
                    launcherPkgs.filter { it !in PREFERRED_PREVIEW_PACKAGES }).take(4)
                for (pkg in ordered) {
                    try {
                        bitmaps.add(drawableToAppBitmap(pm.getApplicationIcon(pkg)))
                    } catch (_: Exception) {}
                }
            }
            bitmaps
        }
    }

    FlagshipCard(isNothing = isNothing) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenAppsSheet() },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (sourcePreviewIcons.isNotEmpty()) {
                    sourcePreviewIcons.forEach { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .border(
                                    1.dp,
                                    FlagshipColors.cardBorder(isNothing),
                                    RoundedCornerShape(9.dp)
                                )
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(FlagshipColors.canvas(isNothing))
                            .border(1.dp, FlagshipColors.cardBorder(isNothing), RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Apps,
                            contentDescription = null,
                            tint = FlagshipColors.inkPrimary(isNothing),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .height(28.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(FlagshipColors.canvas(isNothing))
                        .border(1.dp, FlagshipColors.cardBorder(isNothing), RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (config.allowedPackages.isEmpty()) "All" else "${config.allowedPackages.size}",
                        color = FlagshipColors.inkPrimary(isNothing),
                        fontSize = if (isNothing) 9.5.sp else 11.sp,
                        fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Manage",
                    color = FlagshipColors.inkMuted(isNothing),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Manage Notification Sources",
                    tint = FlagshipColors.inkMuted(isNothing),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun DualSplitSampleAnimation(isNothing: Boolean) {
    val transition = rememberInfiniteTransition(label = "split_sample")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "split_gap"
    )
    val bubbleOffsetDp = (18f + progress * 14f).dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
            contentAlignment = Alignment.Center
        ) {
            // Main pill stays centered
            Row(
                modifier = Modifier
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(
                        1.dp,
                        if (isNothing) Color(0xFF2C2C2C) else Color.White.copy(alpha = 0.16f),
                        CircleShape
                    )
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isNothing) FlagshipColors.NothingRed else Color(0xFF22C55E))
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Music • 02:14",
                    color = Color(0xFFE4E4E7),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Detached bubble slides cleanly outward while Main stays centered
            Box(
                modifier = Modifier
                    .offset(x = 68.dp + bubbleOffsetDp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(
                        1.dp,
                        if (isNothing) FlagshipColors.NothingRed.copy(alpha = 0.6f)
                        else Color(0xFF60A5FA).copy(alpha = 0.55f),
                        CircleShape
                    )
                    .alpha(0.35f + progress * 0.65f),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.HourglassEmpty,
                    contentDescription = null,
                    tint = Color(0xFFFF9F0A),
                    modifier = Modifier.size(13.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Detaches 2nd activity bubble beside your camera pill",
            color = Color(0xFF8E8E93),
            fontSize = 10.5.sp
        )
    }
}

@Composable
private fun TripleStackSampleAnimation(isNothing: Boolean) {
    val transition = rememberInfiniteTransition(label = "triple_sample")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "triple_phase"
    )
    val activeIdx = phase.toInt().coerceIn(0, 2)
    val leftIdx = (activeIdx + 2) % 3
    val rightIdx = (activeIdx + 1) % 3

    val labels = listOf("Music • 02:14", "Timer • 03:24", "Maps • 150 m")
    val colors = listOf(Color(0xFF22C55E), Color(0xFFFF9F0A), Color(0xFF3B82F6))
    val icons = listOf(Icons.Default.MusicNote, Icons.Default.HourglassEmpty, Icons.Default.Navigation)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Bubble
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(
                        1.dp,
                        if (isNothing) FlagshipColors.NothingRed.copy(alpha = 0.6f)
                        else colors[leftIdx].copy(alpha = 0.55f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icons[leftIdx],
                    contentDescription = null,
                    tint = if (isNothing) FlagshipColors.NothingRed else colors[leftIdx],
                    modifier = Modifier.size(13.dp)
                )
            }

            // Center Main Pill
            Row(
                modifier = Modifier
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(
                        1.dp,
                        if (isNothing) Color(0xFF2C2C2C) else Color.White.copy(alpha = 0.16f),
                        CircleShape
                    )
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isNothing) FlagshipColors.NothingRed else colors[activeIdx])
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = labels[activeIdx],
                    color = Color(0xFFE4E4E7),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Right Bubble
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(
                        1.dp,
                        if (isNothing) FlagshipColors.NothingRed.copy(alpha = 0.6f)
                        else colors[rightIdx].copy(alpha = 0.55f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icons[rightIdx],
                    contentDescription = null,
                    tint = if (isNothing) FlagshipColors.NothingRed else colors[rightIdx],
                    modifier = Modifier.size(13.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Shows left & right bubbles beside your main pill — tap either to swap",
            color = Color(0xFF8E8E93),
            fontSize = 10.5.sp
        )
    }
}
