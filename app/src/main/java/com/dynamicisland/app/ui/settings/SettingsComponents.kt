package com.dynamicisland.app.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PowerSettingsNew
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
    // Regular Theme: 60 / 30 / 10 Warm Palette (#F7F5F2, #EFE5DC, #C84B31)
    private val RegularBg = Color(0xFFF7F5F2)
    private val RegularSurface = Color(0xFFEFE5DC)
    private val RegularAccent = Color(0xFFC84B31)
    private val RegularAccentText = Color(0xFFB23E26)
    private val RegularInk = Color(0xFF111218)
    private val RegularMuted = Color(0xFF645E58)
    private val RegularSuccess = Color(0xFF15803D)
    private val RegularDanger = Color(0xFFB91C1C)

    // Dot Matrix Theme: Authentic OLED Monochrome + Surgical Red (#000000 / #111113 / #1A1A1E / #FFFFFF / #D71921)
    private val DotBg = Color(0xFF000000)
    private val DotSurface = Color(0xFF111113)
    private val DotWell = Color(0xFF1A1A1E)
    private val DotBorder = Color(0xFF26262A)
    private val DotRed = Color(0xFFD71921)
    private val DotRedText = Color(0xFFFF5A5F)
    private val DotInk = Color(0xFFFFFFFF)
    private val DotMuted = Color(0xFF8E8E93)
    private val DotUnfilled = Color(0xFF3A3A40)
    private val DotSuccess = Color(0xFF22C55E)

    val NothingRed = DotRed
    val AccentYellow = DotRed

    fun canvas(isNothing: Boolean) = if (isNothing) DotBg else RegularBg
    fun card(isNothing: Boolean) = if (isNothing) DotSurface else RegularSurface
    fun innerWell(isNothing: Boolean) = if (isNothing) DotWell else RegularBg
    fun cardBorder(isNothing: Boolean) =
        if (isNothing) DotBorder else RegularInk.copy(alpha = 0.12f)
    fun divider(isNothing: Boolean) =
        if (isNothing) DotBorder else RegularInk.copy(alpha = 0.08f)

    fun inkPrimary(isNothing: Boolean) = if (isNothing) DotInk else RegularInk
    fun inkMuted(isNothing: Boolean) = if (isNothing) DotMuted else RegularMuted

    fun accentPrimary(isNothing: Boolean) = if (isNothing) DotRed else RegularAccent
    fun accentHighlight(isNothing: Boolean) = if (isNothing) DotRed else RegularAccent
    fun accentText(isNothing: Boolean) = if (isNothing) DotInk else RegularAccentText
    fun accentTextColored(isNothing: Boolean) = if (isNothing) DotRedText else RegularAccentText
    fun successText(isNothing: Boolean) = if (isNothing) DotSuccess else RegularSuccess
    fun dangerText(isNothing: Boolean) = if (isNothing) DotRedText else RegularDanger
    fun accentOnPrimary(isNothing: Boolean) = Color.White
    fun primaryFill(isNothing: Boolean) = if (isNothing) DotInk else RegularAccent
    fun primaryText(isNothing: Boolean) = if (isNothing) Color.Black else Color.White
    fun selectionBorder(isNothing: Boolean) = if (isNothing) DotInk else RegularAccent
    fun unfilledDot(isNothing: Boolean) = if (isNothing) DotUnfilled else RegularInk.copy(alpha = 0.16f)
    fun segmentedBg(isNothing: Boolean) = if (isNothing) DotWell else RegularBg

    fun primaryBrush(isNothing: Boolean): Brush {
        val c = accentPrimary(isNothing)
        return Brush.horizontalGradient(listOf(c, c))
    }
}

@Composable
internal fun CollapsibleFeatureSection(
    title: String,
    summary: String,
    icon: ImageVector,
    isNothing: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(FlagshipColors.card(isNothing))
            .border(BorderStroke(1.dp, FlagshipColors.cardBorder(isNothing)), RoundedCornerShape(24.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleExpand() },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(FlagshipColors.innerWell(isNothing))
                        .border(1.dp, FlagshipColors.cardBorder(isNothing), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isNothing) Color.White else FlagshipColors.accentHighlight(false),
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = title,
                        color = FlagshipColors.inkPrimary(isNothing),
                        fontSize = if (isNothing) 12.5.sp else 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = summary,
                        color = FlagshipColors.inkMuted(isNothing),
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(FlagshipColors.innerWell(isNothing)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = FlagshipColors.inkPrimary(isNothing),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.height(12.dp))
                FlagshipDivider(isNothing)
                Spacer(modifier = Modifier.height(6.dp))
                content()
            }
        }
    }
}

@Composable
internal fun FeatureSheetRow(
    title: String,
    summary: String,
    icon: ImageVector,
    isNothing: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(FlagshipColors.card(isNothing))
            .border(BorderStroke(1.dp, FlagshipColors.cardBorder(isNothing)), RoundedCornerShape(24.dp))
            .clickable(role = Role.Button) { onClick() }
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f).padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(FlagshipColors.innerWell(isNothing))
                    .border(1.dp, FlagshipColors.cardBorder(isNothing), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isNothing) Color.White else FlagshipColors.accentHighlight(false),
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    color = FlagshipColors.inkPrimary(isNothing),
                    fontSize = if (isNothing) 12.5.sp else 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = summary,
                    color = FlagshipColors.inkMuted(isNothing),
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(FlagshipColors.innerWell(isNothing)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Open $title",
                tint = FlagshipColors.inkPrimary(isNothing),
                modifier = Modifier.size(18.dp)
            )
        }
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
        color = FlagshipColors.inkMuted(isNothing),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
        letterSpacing = 1.1.sp,
        modifier = modifier.padding(horizontal = 4.dp)
    )
}

@Composable
internal fun FlagshipCard(
    isNothing: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        shape = RoundedCornerShape(if (compact) 20.dp else 24.dp),
        colors = CardDefaults.cardColors(containerColor = FlagshipColors.card(isNothing)),
        border = BorderStroke(1.dp, FlagshipColors.cardBorder(isNothing)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(if (compact) 12.dp else 16.dp),
            content = content
        )
    }
}

@Composable
internal fun FlagshipDivider(isNothing: Boolean = false, compact: Boolean = false) {
    HorizontalDivider(
        color = FlagshipColors.divider(isNothing),
        thickness = 0.8.dp,
        modifier = Modifier.padding(vertical = if (compact) 4.dp else 12.dp)
    )
}

@Composable
internal fun FlagshipToggleSwitch(
    checked: Boolean,
    isNothing: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String? = null
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 23.dp else 3.dp,
        animationSpec = tween(180),
        label = "switch_thumb"
    )
    val accent = FlagshipColors.primaryFill(isNothing)
    val trackColor by animateColorAsState(
        targetValue = if (checked) accent else FlagshipColors.innerWell(isNothing),
        label = "switch_track"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) accent else FlagshipColors.cardBorder(isNothing),
        label = "switch_border"
    )
    val thumbColor = when {
        isNothing && checked -> Color.Black
        isNothing -> FlagshipColors.inkMuted(true)
        else -> Color.White
    }

    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .semantics {
                role = Role.Switch
                stateDescription = if (checked) "On" else "Off"
                if (!label.isNullOrBlank()) {
                    contentDescription = label
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch
            ) { onCheckedChange(!checked) },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(48.dp)
                .height(28.dp)
                .clip(CircleShape)
                .background(trackColor)
                .border(1.dp, borderColor, CircleShape),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(21.dp)
                    .shadow(2.dp, CircleShape)
                    .clip(CircleShape)
                    .background(thumbColor),
                contentAlignment = Alignment.Center
            ) {
                if (isNothing && checked) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(FlagshipColors.NothingRed)
                    )
                }
            }
        }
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
                color = FlagshipColors.inkPrimary(isNothing),
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = FlagshipColors.inkMuted(isNothing),
                fontSize = 11.5.sp,
                lineHeight = 15.sp
            )
        }
        FlagshipToggleSwitch(
            checked = checked,
            isNothing = isNothing,
            onCheckedChange = onCheckedChange,
            label = title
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
                FlagshipColors.cardBorder(isNothing),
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
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .then(
                        if (selected) {
                            Modifier.background(FlagshipColors.primaryFill(isNothing))
                        } else {
                            Modifier
                        }
                    )
                    .semantics(mergeDescendants = true) {
                        contentDescription = label
                        this.selected = selected
                        role = Role.Tab
                    }
                    .clickable(role = Role.Tab) { onSelect(idx) }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (selected) FlagshipColors.primaryText(isNothing) else FlagshipColors.inkMuted(isNothing),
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
    compact: Boolean = false,
    onValueChangeFinished: (() -> Unit)? = null,
    onValueChange: (Float) -> Unit
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val displayInt = value.roundToInt()

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = if (compact) 2.dp else 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = label,
                    color = FlagshipColors.inkPrimary(isNothing),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        color = FlagshipColors.inkMuted(isNothing),
                        fontSize = 11.sp
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                SmallStepCircleButton(
                    symbol = "−",
                    contentDescription = "Decrease $label",
                    isNothing = isNothing,
                    onClick = {
                        val next = (displayInt - 1).toFloat().coerceIn(valueRange.start, valueRange.endInclusive)
                        onValueChange(next)
                        onValueChangeFinished?.invoke()
                    }
                )
                Text(
                    text = if (zeroLabel != null && displayInt == 0) zeroLabel else "$displayInt $unit",
                    color = FlagshipColors.accentText(isNothing),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(56.dp)
                )
                SmallStepCircleButton(
                    symbol = "+",
                    contentDescription = "Increase $label",
                    isNothing = isNothing,
                    onClick = {
                        val next = (displayInt + 1).toFloat().coerceIn(valueRange.start, valueRange.endInclusive)
                        onValueChange(next)
                        onValueChangeFinished?.invoke()
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(if (compact) 4.dp else 8.dp))

        var trackWidthPx by remember { mutableIntStateOf(1) }
        val latestOnChange by rememberUpdatedState(onValueChange)
        val latestOnFinished by rememberUpdatedState(onValueChangeFinished)
        fun updateFromPx(xPx: Float) {
            val f = (xPx / trackWidthPx.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            val newVal = (valueRange.start + f * span).roundToInt().toFloat()
                .coerceIn(valueRange.start, valueRange.endInclusive)
            latestOnChange(newVal)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 18.dp else 24.dp)
                .clip(CircleShape)
                .onSizeChanged { trackWidthPx = it.width }
                .pointerInput(valueRange) {
                    detectTapGestures { offset ->
                        updateFromPx(offset.x)
                        latestOnFinished?.invoke()
                    }
                }
                .pointerInput(valueRange) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset -> updateFromPx(offset.x) },
                        onDragEnd = { latestOnFinished?.invoke() },
                        onDragCancel = { latestOnFinished?.invoke() },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            updateFromPx(change.position.x)
                        }
                    )
                },
            contentAlignment = Alignment.CenterStart
        ) {
            if (isNothing) {
                // Solid White Slider Track with Red Notch for Dot Matrix theme
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(FlagshipColors.innerWell(true))
                        .border(1.dp, FlagshipColors.cardBorder(true), CircleShape)
                        .padding(2.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fraction.coerceAtLeast(0.08f))
                            .clip(CircleShape)
                            .background(Color.White)
                            .padding(end = 5.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(FlagshipColors.NothingRed)
                        )
                    }
                }
            } else {
                // Regular 60/30/10 Capsule Track
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(FlagshipColors.innerWell(false))
                        .border(1.dp, FlagshipColors.cardBorder(false), CircleShape)
                        .padding(2.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fraction.coerceAtLeast(0.08f))
                            .clip(CircleShape)
                            .background(FlagshipColors.accentPrimary(false))
                            .padding(end = 6.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.94f))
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
    contentDescription: String,
    isNothing: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 36.dp, minHeight = 36.dp)
            .clip(CircleShape)
            .semantics {
                this.contentDescription = contentDescription
                role = Role.Button
            }
            .clickable(role = Role.Button) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(FlagshipColors.innerWell(isNothing))
                .border(1.dp, FlagshipColors.cardBorder(isNothing), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = symbol,
                color = FlagshipColors.inkPrimary(isNothing),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
internal fun FlagshipTopHeader(
    theme: IslandTheme,
    isServiceActive: Boolean,
    statusSubtitle: String,
    highlightPowerSwitch: Boolean = false,
    onToggleService: (Boolean) -> Unit
) {
    val isNothing = theme == IslandTheme.NOTHING

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Dynamic Dot",
                color = FlagshipColors.inkPrimary(isNothing),
                fontSize = if (isNothing) 22.sp else 25.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = if (isNothing) 0.5.sp else (-0.3).sp,
                fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
            )
            val statusDotColor = when {
                !isServiceActive -> FlagshipColors.inkMuted(isNothing).copy(alpha = 0.55f)
                isNothing -> FlagshipColors.NothingRed
                else -> FlagshipColors.successText(false)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(statusDotColor)
                )
                Text(
                    text = statusSubtitle,
                    color = FlagshipColors.inkMuted(isNothing),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
                    letterSpacing = 0.9.sp
                )
            }
        }

        val powerBg by animateColorAsState(
            targetValue = when {
                isNothing -> FlagshipColors.card(true)
                isServiceActive -> FlagshipColors.accentPrimary(false).copy(alpha = 0.14f)
                else -> FlagshipColors.card(false)
            },
            label = "power_bg"
        )
        val powerBorder by animateColorAsState(
            targetValue = if (isServiceActive) {
                FlagshipColors.accentPrimary(isNothing).let { if (isNothing) it else it.copy(alpha = 0.55f) }
            } else {
                FlagshipColors.cardBorder(isNothing)
            },
            label = "power_border"
        )
        val powerContentColor = when {
            isServiceActive && isNothing -> Color.White
            isServiceActive -> FlagshipColors.accentTextColored(false)
            else -> FlagshipColors.inkMuted(isNothing)
        }

        Row(
            modifier = Modifier
                .height(44.dp)
                .then(
                    if (highlightPowerSwitch) Modifier.shadow(8.dp, RoundedCornerShape(50))
                    else Modifier
                )
                .clip(RoundedCornerShape(50))
                .background(powerBg)
                .border(
                    width = if (highlightPowerSwitch) 2.dp else 1.dp,
                    color = if (highlightPowerSwitch) FlagshipColors.accentHighlight(isNothing) else powerBorder,
                    shape = RoundedCornerShape(50)
                )
                .semantics(mergeDescendants = true) {
                    role = Role.Switch
                    stateDescription = if (isServiceActive) "On" else "Off"
                    contentDescription = "Dynamic Dot service"
                }
                .clickable(role = Role.Switch) { onToggleService(!isServiceActive) }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = Icons.Default.PowerSettingsNew,
                contentDescription = null,
                tint = powerContentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (isServiceActive) "ON" else "OFF",
                color = if (isServiceActive) FlagshipColors.inkPrimary(isNothing) else powerContentColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default
            )
        }
    }
}

@Composable
internal fun FlagshipFloatingNavBar(
    selectedTab: SettingsTab,
    isNothing: Boolean,
    onSelectTab: (SettingsTab) -> Unit,
    highlightFeaturesTab: Boolean = false,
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
                .shadow(if (isNothing) 0.dp else 8.dp, RoundedCornerShape(26.dp))
                .clip(RoundedCornerShape(26.dp))
                .background(FlagshipColors.card(isNothing))
                .border(
                    1.dp,
                    FlagshipColors.cardBorder(isNothing),
                    RoundedCornerShape(26.dp)
                )
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SettingsTab.entries.forEach { tab ->
                val active = selectedTab == tab
                val isHighlighted = highlightFeaturesTab && tab == SettingsTab.ACTIVITIES
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .then(
                            when {
                                active -> Modifier.background(FlagshipColors.primaryFill(isNothing))
                                isHighlighted -> Modifier
                                    .border(2.dp, FlagshipColors.accentHighlight(isNothing), RoundedCornerShape(20.dp))
                                else -> Modifier
                            }
                        )
                        .semantics(mergeDescendants = true) {
                            role = Role.Tab
                            selected = active
                            contentDescription = tab.label
                        }
                        .clickable(role = Role.Tab) { onSelectTab(tab) }
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        tint = if (active) FlagshipColors.primaryText(isNothing) else FlagshipColors.inkMuted(isNothing),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tab.label,
                        color = if (active) FlagshipColors.primaryText(isNothing) else FlagshipColors.inkMuted(isNothing),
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
