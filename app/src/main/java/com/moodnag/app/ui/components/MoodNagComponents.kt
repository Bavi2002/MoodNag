package com.moodnag.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.moodnag.app.model.AppTheme
import com.moodnag.app.model.MascotAura
import com.moodnag.app.model.MascotMood
import com.moodnag.app.model.Persona
import com.moodnag.app.ui.mascot.MascotCanvas
import com.moodnag.app.ui.theme.LocalMoodNagThemeSpec
import kotlin.math.roundToInt

data class NavTabSpec<T>(
    val value: T,
    val label: String,
    val icon: ImageVector
)

@Composable
fun MoodNagThemedToast(
    snackbarData: SnackbarData,
    modifier: Modifier = Modifier
) {
    val spec = LocalMoodNagThemeSpec.current
    val pillShape = RoundedCornerShape(50)
    val actionLabel = snackbarData.visuals.actionLabel
    val isWarning = snackbarData.visuals.message.startsWith("Need ") ||
        snackbarData.visuals.message.startsWith("Max ") ||
        snackbarData.visuals.message.contains("off", ignoreCase = true)

    val accentColor = if (isWarning) spec.meltdownAccent else spec.primary
    val containerBg = if (spec.theme.isDark) spec.surfaceVariant else spec.surface
    val borderTint = accentColor.copy(alpha = 0.5f)

    Box(
        modifier = modifier
            .padding(horizontal = 24.dp)
            .height(IntrinsicSize.Min),
        contentAlignment = Alignment.Center
    ) {
        if (spec.comicShadowOffset > 0.dp) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = 2.dp, y = 2.dp)
                    .clip(pillShape)
                    .background(borderTint)
            )
        }
        Surface(
            shape = pillShape,
            color = containerBg,
            border = BorderStroke(spec.borderWidth, borderTint),
            shadowElevation = if (spec.comicShadowOffset > 0.dp) 0.dp else 6.dp,
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = snackbarData.visuals.message,
                    style = MaterialTheme.typography.labelLarge,
                    color = spec.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (actionLabel != null) {
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.labelLarge,
                        color = spec.textSecondary
                    )
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.clickable { snackbarData.performAction() }
                    )
                }
            }
        }
    }
}

@Composable
fun <T> FloatingBottomBar(
    tabs: List<NavTabSpec<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val spec = LocalMoodNagThemeSpec.current
    val haptics = LocalHapticFeedback.current
    val dockShape = RoundedCornerShape(30.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = dockShape,
            color = spec.surface.copy(alpha = if (spec.theme.isDark) 0.96f else 0.98f),
            border = BorderStroke(
                width = if (spec.theme == AppTheme.CARTOON_POP) 2.dp else 1.dp,
                color = if (spec.theme == AppTheme.CARTOON_POP) {
                    spec.borderColor
                } else {
                    spec.borderColor.copy(alpha = 0.45f)
                }
            ),
            shadowElevation = if (spec.theme == AppTheme.CARTOON_POP) 4.dp else 10.dp,
            tonalElevation = 4.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val isSelected = tab.value == selected
                    val pillColor by animateColorAsState(
                        targetValue = if (isSelected) spec.primary else Color.Transparent,
                        animationSpec = tween(220),
                        label = "nav_pill"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) spec.onPrimary else spec.textSecondary,
                        animationSpec = tween(220),
                        label = "nav_content"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(pillColor)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(tab.value)
                            }
                            .padding(horizontal = 4.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = tab.label,
                            color = contentColor,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SteppedDailyGoalTrack(
    goal: Int,
    onSelectGoal: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val spec = LocalMoodNagThemeSpec.current
    val haptics = LocalHapticFeedback.current
    var trackWidthPx by remember { mutableIntStateOf(1) }

    fun stepFromX(xPx: Float): Int {
        val ratio = (xPx / trackWidthPx.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        return (1 + (ratio * 4f).roundToInt()).coerceIn(1, 5)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .onSizeChanged { trackWidthPx = it.width }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val next = stepFromX(offset.x)
                        if (next != goal) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectGoal(next)
                        }
                    }
                }
                .pointerInput(goal) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val next = stepFromX(change.position.x)
                        if (next != goal) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectGoal(next)
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .padding(horizontal = 16.dp)
            ) {
                val y = size.height / 2f
                val stepWidth = size.width / 4f
                val activeX = stepWidth * (goal - 1)

                drawLine(
                    color = spec.surfaceVariant,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 8.dp.toPx(),
                    cap = StrokeCap.Round
                )
                if (activeX > 0f) {
                    drawLine(
                        color = spec.primary,
                        start = Offset(0f, y),
                        end = Offset(activeX, y),
                        strokeWidth = 8.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                for (i in 0..4) {
                    val x = stepWidth * i
                    val stepNum = i + 1
                    val filled = stepNum <= goal
                    val isCurrent = stepNum == goal
                    drawCircle(
                        color = if (filled) spec.primary else spec.surface,
                        radius = if (isCurrent) 12.dp.toPx() else 7.dp.toPx(),
                        center = Offset(x, y)
                    )
                    if (!filled) {
                        drawCircle(
                            color = spec.borderColor.copy(alpha = 0.45f),
                            radius = 7.dp.toPx(),
                            center = Offset(x, y),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    } else if (isCurrent) {
                        drawCircle(
                            color = spec.onPrimary,
                            radius = 4.dp.toPx(),
                            center = Offset(x, y)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            (1..5).forEach { point ->
                val selected = point == goal
                Surface(
                    color = if (selected) spec.primary else Color.Transparent,
                    shape = CircleShape,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            if (point != goal) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectGoal(point)
                            }
                        }
                ) {
                    Text(
                        text = "$point",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                        color = if (selected) spec.onPrimary else spec.textSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ActiveDoneSwitcherBar(
    isDoneSelected: Boolean,
    activeCount: Int,
    doneCount: Int,
    onSelectDone: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val spec = LocalMoodNagThemeSpec.current
    val haptics = LocalHapticFeedback.current
    val outerShape = RoundedCornerShape(18.dp)
    val thumbShape = RoundedCornerShape(14.dp)
    val thumbColor by animateColorAsState(
        targetValue = if (isDoneSelected) spec.secondary else spec.primary,
        animationSpec = tween(220),
        label = "switcher_thumb_color"
    )
    val thumbContentColor by animateColorAsState(
        targetValue = if (isDoneSelected) spec.onSecondary else spec.onPrimary,
        animationSpec = tween(220),
        label = "switcher_thumb_fg"
    )

    Box(modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        if (spec.comicShadowOffset > 0.dp) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = 2.dp, y = 2.dp)
                    .clip(outerShape)
                    .background(spec.borderColor)
            )
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = outerShape,
            color = spec.surface,
            border = BorderStroke(
                width = if (spec.theme == AppTheme.CARTOON_POP) 2.dp else 1.dp,
                color = if (spec.theme == AppTheme.CARTOON_POP) spec.borderColor else spec.borderColor.copy(alpha = 0.28f)
            ),
            shadowElevation = if (spec.comicShadowOffset > 0.dp) 0.dp else 3.dp
        ) {
            var containerWidthPx by remember { mutableIntStateOf(0) }
            val slideFraction by animateFloatAsState(
                targetValue = if (isDoneSelected) 1f else 0f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "switcher_slide"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp)
                    .onSizeChanged { containerWidthPx = it.width }
            ) {
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (containerWidthPx * 0.5f * slideFraction).roundToInt(),
                                y = 0
                            )
                        }
                        .fillMaxWidth(0.5f)
                        .height(44.dp)
                        .clip(thumbShape)
                        .background(thumbColor)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val tabs = listOf(
                        Triple(false, "Active" to activeCount, Icons.Rounded.Checklist),
                        Triple(true, "Done" to doneCount, Icons.Rounded.TaskAlt)
                    )
                    tabs.forEach { (tabIsDone, labelPair, icon) ->
                        val (label, count) = labelPair
                        val selected = isDoneSelected == tabIsDone
                        val contentTint = if (selected) thumbContentColor else spec.textSecondary
                        val badgeBg = if (selected) {
                            thumbContentColor.copy(alpha = 0.22f)
                        } else {
                            spec.surfaceVariant
                        }
                        val badgeFg = if (selected) thumbContentColor else spec.textPrimary

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(thumbShape)
                                .clickable {
                                    if (!selected) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectDone(tabIsDone)
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = contentTint,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = contentTint,
                                maxLines = 1
                            )
                            Surface(
                                color = badgeBg,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "$count",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = badgeFg,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun <T> MoodNagSegmentedBar(
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color? = null,
    activeContentColor: Color? = null
) {
    val spec = LocalMoodNagThemeSpec.current
    val resolvedActive = activeColor ?: spec.primary
    val resolvedOnActive = activeContentColor ?: spec.onPrimary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(spec.surfaceVariant.copy(alpha = 0.72f))
            .border(1.dp, spec.borderColor.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEach { (value, label) ->
            val isSelected = value == selected
            val bg by animateColorAsState(
                targetValue = if (isSelected) resolvedActive else Color.Transparent,
                animationSpec = tween(180),
                label = "seg_bg"
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) resolvedOnActive else spec.textSecondary,
                animationSpec = tween(180),
                label = "seg_fg"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg)
                    .clickable { onSelect(value) }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun MoodNagCard(
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    borderColor: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val spec = LocalMoodNagThemeSpec.current
    val shape = RoundedCornerShape(spec.cardCornerRadius)
    val resolvedBg = containerColor ?: spec.surface
    val resolvedBorder = borderColor ?: spec.borderColor

    Box(modifier = modifier.height(IntrinsicSize.Min)) {
        if (spec.comicShadowOffset > 0.dp) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = spec.comicShadowOffset, y = spec.comicShadowOffset)
                    .clip(shape)
                    .background(spec.borderColor)
            )
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
                ),
            shape = shape,
            color = resolvedBg,
            border = BorderStroke(spec.borderWidth, resolvedBorder),
            tonalElevation = if (spec.theme == AppTheme.SOFT_AESTHETIC) 2.dp else 0.dp,
            shadowElevation = if (spec.theme == AppTheme.SOFT_AESTHETIC) 4.dp else 0.dp
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content
            )
        }
    }
}

@Composable
fun MascotMoodBanner(
    mood: MascotMood,
    persona: Persona,
    quote: String,
    streakCount: Int,
    modifier: Modifier = Modifier,
    equippedAura: MascotAura = MascotAura.NONE
) {
    val spec = LocalMoodNagThemeSpec.current
    val isOverdue = mood == MascotMood.OVERDUE

    val bgStart by animateColorAsState(
        targetValue = if (isOverdue) spec.meltdownBgStart else spec.bannerGradientStart,
        animationSpec = tween(420),
        label = "banner_start"
    )
    val bgEnd by animateColorAsState(
        targetValue = if (isOverdue) spec.meltdownBgEnd else spec.bannerGradientEnd,
        animationSpec = tween(420),
        label = "banner_end"
    )
    val moodAccent by animateColorAsState(
        targetValue = spec.moodAccent(mood),
        animationSpec = tween(350),
        label = "mood_accent"
    )
    val shape = RoundedCornerShape(spec.cardCornerRadius)
    val liveEmoji = persona.emojiForMood(mood)

    Box(modifier = modifier.height(IntrinsicSize.Min)) {
        if (spec.comicShadowOffset > 0.dp) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = spec.comicShadowOffset, y = spec.comicShadowOffset)
                    .clip(shape)
                    .background(spec.borderColor)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Brush.linearGradient(listOf(bgStart, bgEnd)))
                .border(
                    width = spec.borderWidth,
                    color = if (isOverdue && spec.theme != AppTheme.CARTOON_POP) spec.meltdownAccent else spec.borderColor,
                    shape = shape
                )
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = spec.surface.copy(alpha = if (spec.theme.isDark) 0.24f else 0.45f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        MascotCanvas(
                            mood = mood,
                            theme = spec.theme,
                            persona = persona,
                            equippedAura = equippedAura,
                            modifier = Modifier.size(62.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            color = moodAccent,
                            shape = RoundedCornerShape(50),
                            border = if (spec.theme == AppTheme.CARTOON_POP) {
                                BorderStroke(1.dp, spec.borderColor)
                            } else null
                        ) {
                            Text(
                                text = "$liveEmoji ${mood.label}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = spec.surface.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, spec.borderColor.copy(alpha = 0.25f))
                        ) {
                            Text(
                                text = "$liveEmoji ${persona.characterName}",
                                color = spec.textPrimary,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(spec.surface.copy(alpha = 0.92f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = "Streak",
                                tint = if (streakCount > 0) Color(0xFFF97316) else spec.textSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (streakCount > 0) "${streakCount}d" else "0d",
                                color = spec.textPrimary,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Surface(
                        color = spec.surface.copy(alpha = if (spec.theme.isDark) 0.84f else 0.95f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, spec.borderColor.copy(alpha = 0.18f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            AnimatedContent(targetState = quote, label = "banner_quote") { currentQuote ->
                                Text(
                                    text = currentQuote,
                                    color = spec.textPrimary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    fontStyle = if (spec.theme == AppTheme.SOFT_AESTHETIC) FontStyle.Italic else FontStyle.Normal
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StreakMotivationCard(
    currentStreak: Int,
    todayCompleted: Int,
    dailyGoal: Int,
    streakShields: Int,
    diamonds: Int,
    pendingGenericToday: Int,
    weeklyDaysMask: Int,
    isAtRiskToday: Boolean,
    todayDayIndex: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spec = LocalMoodNagThemeSpec.current
    val goalProgress by animateFloatAsState(
        targetValue = (todayCompleted.toFloat() / dailyGoal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(450),
        label = "goal_ring"
    )
    val happyColor = spec.moodAccent(MascotMood.HAPPY)
    val trackColor = spec.surfaceVariant

    val motivationHint = when {
        pendingGenericToday > 0 -> "Finish all $pendingGenericToday daily tasks to keep streak"
        isAtRiskToday -> "Finish 1 task today to save ${currentStreak}d"
        todayCompleted >= dailyGoal -> "Goal hit · +25 💎 earned"
        currentStreak > 0 -> "${currentStreak}d active · Tap for shop"
        else -> "Finish tasks to earn 💎 & streak"
    }

    MoodNagCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = 14.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(48.dp)) {
                        val stroke = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = stroke
                        )
                        if (goalProgress > 0f) {
                            drawArc(
                                color = if (isAtRiskToday || pendingGenericToday > 0) Color(0xFFF97316) else happyColor,
                                startAngle = -90f,
                                sweepAngle = 360f * goalProgress,
                                useCenter = false,
                                style = stroke
                            )
                        }
                    }
                    Text(
                        text = "$todayCompleted/$dailyGoal",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = spec.textPrimary
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = if (currentStreak > 0) Color(0xFFF97316) else spec.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when {
                                isAtRiskToday -> "Save ${currentStreak}d streak"
                                currentStreak > 0 -> "${currentStreak}d streak"
                                else -> "Start streak"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isAtRiskToday) Color(0xFFEA580C) else spec.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = motivationHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = spec.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PillTag(
                        text = "💎 $diamonds",
                        containerColor = spec.primary.copy(alpha = 0.14f),
                        contentColor = spec.primary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(spec.secondary.copy(alpha = if (streakShields > 0) 0.16f else 0.08f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "Streak shield",
                            tint = if (streakShields > 0) spec.secondary else spec.textSecondary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "$streakShields",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (streakShields > 0) spec.secondary else spec.textSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = spec.borderColor.copy(alpha = 0.12f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")
                dayLetters.forEachIndexed { idx, letter ->
                    val active = (weeklyDaysMask and (1 shl idx)) != 0
                    val isToday = idx == todayDayIndex
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    active -> happyColor
                                    isToday -> spec.primary.copy(alpha = 0.16f)
                                    else -> spec.surfaceVariant
                                }
                            )
                            .then(
                                if (isToday && !active) {
                                    Modifier.border(1.5.dp, spec.primary, CircleShape)
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = letter,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                active -> Color.White
                                isToday -> spec.primary
                                else -> spec.textSecondary
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PillTag(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    borderColor: Color? = null
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = CircleShape,
        border = borderColor?.let { BorderStroke(1.dp, it) }
    ) {
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}
