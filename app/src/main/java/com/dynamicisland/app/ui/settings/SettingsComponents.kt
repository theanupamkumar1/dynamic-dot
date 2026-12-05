package com.dynamicisland.app.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dynamicisland.app.model.IslandTheme
import kotlin.math.roundToInt

enum class SettingsTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Default.Home),
    ACTIVITIES("Features", Icons.Default.Layers),
    SETTINGS("Settings", Icons.Default.Settings)
}

enum class ActiveSheet {
    CUTOUT,
    VISUALS,
    GESTURES,
    BATTERY,
    PRIVACY,
    APPS,
    AUTO_EXPAND_APPS
}

internal object FlagshipColors {
    val ObsidianCanvas = Color(0xFF050507)
    val NothingCanvas = Color(0xFF000000)

    val ObsidianCard = Color(0xFF16171D)
    val NothingCard = Color(0xFF141414)

    val IndigoStart = Color(0xFF4F46E5)
    val BlueEnd = Color(0xFF3B82F6)
    val BlueText = Color(0xFF60A5FA)
    val EmeraldActive = Color(0xFF34D399)
    val NothingRed = Color(0xFFD71921)

    fun canvas(isNothing: Boolean) = if (isNothing) NothingCanvas else ObsidianCanvas
    fun card(isNothing: Boolean) = if (isNothing) NothingCard else ObsidianCard
    fun cardBorder(isNothing: Boolean) =
        if (isNothing) Color(0xFF242424) else Color.White.copy(alpha = 0.09f)

    fun accentPrimary(isNothing: Boolean) = if (isNothing) Color.White else BlueEnd
    fun accentText(isNothing: Boolean) = if (isNothing) Color(0xFFE4E4E7) else BlueText
    fun accentOnPrimary(isNothing: Boolean) = if (isNothing) Color.Black else Color.White
    fun segmentedBg(isNothing: Boolean) =
        if (isNothing) Color(0xFF0A0A0A) else Color(0xFF0C0D12)

    fun primaryBrush(isNothing: Boolean): Brush = if (isNothing) {
        Brush.horizontalGradient(listOf(Color.White, Color.White))
    } else {
        Brush.horizontalGradient(listOf(IndigoStart, BlueEnd))
    }
}

@Composable
internal fun FlagshipSectionLabel(
    text: String,
    isNothing: Boolean,
    modifier: Modifier = Modifier
) {
    Text(
        text = text.uppercase(),
        color = if (isNothing) Color(0xFF8E8E93) else Color(0xFFA1A1AA),
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
        letterSpacing = 1.1.sp,
        modifier = modifier.padding(horizontal = 4.dp)
    )
}

@Composable
internal fun FlagshipCard(
    isNothing: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = FlagshipColors.card(isNothing)),
        border = BorderStroke(1.dp, FlagshipColors.cardBorder(isNothing)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
internal fun FlagshipDivider() {
    HorizontalDivider(
        color = Color.White.copy(alpha = 0.06f),
        thickness = 0.8.dp,
        modifier = Modifier.padding(vertical = 12.dp)
    )
}

@Composable
internal fun FlagshipToggleSwitch(
    checked: Boolean,
    isNothing: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 23.dp else 3.dp,
        animationSpec = tween(180),
        label = "switch_thumb"
    )
    val trackBrush = if (checked) {
        FlagshipColors.primaryBrush(isNothing)
    } else {
        val offColor = if (isNothing) Color(0xFF1E1E1E) else Color.White.copy(alpha = 0.12f)
        Brush.horizontalGradient(listOf(offColor, offColor))
    }
    val borderColor by animateColorAsState(
        targetValue = when {
            checked && isNothing -> Color.White
            checked -> Color(0xFF60A5FA).copy(alpha = 0.55f)
            isNothing -> Color(0xFF333333)
            else -> Color.White.copy(alpha = 0.12f)
        },
        label = "switch_border"
    )

    Box(
        modifier = Modifier
            .width(48.dp)
            .height(28.dp)
            .clip(CircleShape)
            .background(trackBrush)
            .border(1.dp, borderColor, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(21.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(if (checked && isNothing) Color.Black else Color.White)
        )
    }
}

@Composable
internal fun FlagshipToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    isNothing: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = Color(0xFFA1A1AA),
                fontSize = 11.5.sp,
                lineHeight = 15.sp
            )
        }
        FlagshipToggleSwitch(
            checked = checked,
            isNothing = isNothing,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
internal fun FlagshipSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    isNothing: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(FlagshipColors.segmentedBg(isNothing))
            .border(
                1.dp,
                if (isNothing) Color(0xFF242424) else Color.White.copy(alpha = 0.06f),
                RoundedCornerShape(16.dp)
            )
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .then(
                        if (selected) {
                            Modifier.background(FlagshipColors.primaryBrush(isNothing))
                        } else {
                            Modifier
                        }
                    )
                    .clickable { onSelect(idx) }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (selected) FlagshipColors.accentOnPrimary(isNothing) else Color(0xFFA1A1AA),
                    fontSize = 11.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontFamily = if (selected && isNothing) FontFamily.Monospace else FontFamily.Default,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun FlagshipCapsuleSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    unit: String,
    isNothing: Boolean,
    subtitle: String? = null,
    zeroLabel: String? = null,
    onValueChange: (Float) -> Unit
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val displayInt = value.roundToInt()

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = label,
                    color = if (isNothing) Color(0xFFE5E5E5) else Color(0xFFE4E4E7),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        color = Color(0xFF71717A),
                        fontSize = 11.sp
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmallStepCircleButton(
                    symbol = "−",
                    isNothing = isNothing,
                    onClick = {
                        val next = (displayInt - 1).toFloat().coerceIn(valueRange.start, valueRange.endInclusive)
                        onValueChange(next)
                    }
                )
                Text(
                    text = if (zeroLabel != null && displayInt == 0) zeroLabel else "$displayInt $unit",
                    color = FlagshipColors.accentText(isNothing),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
                    modifier = Modifier.widthIn(min = 52.dp)
                )
                SmallStepCircleButton(
                    symbol = "+",
                    isNothing = isNothing,
                    onClick = {
                        val next = (displayInt + 1).toFloat().coerceIn(valueRange.start, valueRange.endInclusive)
                        onValueChange(next)
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        var trackWidthPx by remember { mutableIntStateOf(1) }
        val latestOnChange by rememberUpdatedState(onValueChange)
        fun updateFromPx(xPx: Float) {
            val f = (xPx / trackWidthPx.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            val newVal = (valueRange.start + f * span).roundToInt().toFloat()
                .coerceIn(valueRange.start, valueRange.endInclusive)
            latestOnChange(newVal)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .clip(CircleShape)
                .onSizeChanged { trackWidthPx = it.width }
                .pointerInput(valueRange) {
                    detectTapGestures { offset -> updateFromPx(offset.x) }
                }
                .pointerInput(valueRange) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        updateFromPx(change.position.x)
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            if (isNothing) {
                // Nothing OS Segmented Dot-Matrix Slider Track
                val totalDots = 22
                val activeDots = (fraction * totalDots).roundToInt()
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(Color(0xFF0B0B0B))
                        .border(1.dp, Color(0xFF262626), CircleShape)
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (idx in 0 until totalDots) {
                        val isFilled = idx < activeDots
                        val isHead = idx == activeDots - 1 || (activeDots == 0 && idx == 0)
                        Box(
                            modifier = Modifier
                                .size(
                                    when {
                                        isHead -> 8.dp
                                        isFilled -> 5.dp
                                        else -> 3.5.dp
                                    }
                                )
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isHead -> FlagshipColors.NothingRed
                                        isFilled -> Color.White
                                        else -> Color(0xFF2E2E2E)
                                    }
                                )
                        )
                    }
                }
            } else {
                // Obsidian Glass Control-Center Thick Capsule Track
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape)
                        .padding(2.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fraction.coerceAtLeast(0.08f))
                            .clip(CircleShape)
                            .background(FlagshipColors.primaryBrush(false))
                            .padding(end = 6.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(11.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.92f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallStepCircleButton(
    symbol: String,
    isNothing: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(if (isNothing) Color(0xFF222222) else Color.White.copy(alpha = 0.08f))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            color = if (isNothing) Color.White else Color(0xFFD4D4D8),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
internal fun FlagshipTopHeader(
    theme: IslandTheme,
    isServiceActive: Boolean,
    statusSubtitle: String,
    onToggleService: (Boolean) -> Unit
) {
    val isNothing = theme == IslandTheme.NOTHING

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "Dynamic Island",
                color = Color.White,
                fontSize = if (isNothing) 16.sp else 19.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                !isServiceActive -> Color(0xFF52525B)
                                isNothing -> FlagshipColors.NothingRed
                                else -> FlagshipColors.EmeraldActive
                            }
                        )
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = statusSubtitle,
                    color = Color(0xFFA1A1AA),
                    fontSize = if (isNothing) 10.sp else 11.sp,
                    fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        FlagshipToggleSwitch(
            checked = isServiceActive,
            isNothing = isNothing,
            onCheckedChange = onToggleService
        )
    }
}

@Composable
internal fun FlagshipFloatingNavBar(
    selectedTab: SettingsTab,
    isNothing: Boolean,
    onSelectTab: (SettingsTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        FlagshipColors.canvas(isNothing).copy(alpha = 0.88f),
                        FlagshipColors.canvas(isNothing)
                    )
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(18.dp, RoundedCornerShape(26.dp))
                .clip(RoundedCornerShape(26.dp))
                .background(
                    if (isNothing) Color(0xFF141414) else Color(0xFF181920).copy(alpha = 0.96f)
                )
                .border(
                    1.dp,
                    if (isNothing) Color(0xFF262626) else Color.White.copy(alpha = 0.11f),
                    RoundedCornerShape(26.dp)
                )
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SettingsTab.entries.forEach { tab ->
                val active = selectedTab == tab
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .then(
                            if (active) {
                                Modifier.background(FlagshipColors.primaryBrush(isNothing))
                            } else {
                                Modifier
                            }
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (active) FlagshipColors.accentOnPrimary(isNothing) else Color(0xFFA1A1AA),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tab.label,
                        color = if (active) FlagshipColors.accentOnPrimary(isNothing) else Color(0xFFA1A1AA),
                        fontSize = if (active && isNothing) 11.sp else 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        fontFamily = if (active && isNothing) FontFamily.Monospace else FontFamily.Default,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
