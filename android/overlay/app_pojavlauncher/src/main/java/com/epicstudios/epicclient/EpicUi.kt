package com.epicstudios.epicclient

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/** Shared pieces of the launcher's screens. The colors follow src/renderer/styles.css on PC. */
internal val EpicOrange = Color(0xFFF59E0B)
internal val EpicCardShape = RoundedCornerShape(16.dp)
private val EpicButtonShape = RoundedCornerShape(12.dp)

@Composable
internal fun epicPanel(): Color = MaterialTheme.colorScheme.surfaceContainerHigh

@Composable
internal fun epicLine(): Color = MaterialTheme.colorScheme.outlineVariant

@Composable
internal fun epicMuted(): Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)

@Composable
internal fun epicGradient(): Brush {
    val accent = MaterialTheme.colorScheme.primary
    return remember(accent) { Brush.horizontalGradient(listOf(accent, EpicOrange)) }
}

/** Slides and fades in once, a little later for each [index]. */
internal fun Modifier.epicEnter(index: Int = 0): Modifier = composed {
    val progress = remember { Animatable(if (EpicPrefs.animations.value) 0f else 1f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 320, delayMillis = index.coerceAtMost(8) * 45, easing = FastOutSlowInEasing))
    }
    graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 22.dp.toPx()
    }
}

/** Clickable that shrinks a little under the finger. */
internal fun Modifier.epicClickable(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }.clickable(source, ripple(), enabled = enabled, onClick = onClick)
}

@Composable
internal fun EpicCard(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .then(if (onClick != null) Modifier.epicClickable(onClick = onClick) else Modifier)
            .clip(EpicCardShape)
            .background(epicPanel())
            .border(1.dp, if (selected) MaterialTheme.colorScheme.primary else epicLine(), EpicCardShape),
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) { content() }
    }
}

/** The big gradient button ("Play", "New instance"), or a quiet outlined one. */
@Composable
internal fun EpicButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    quiet: Boolean = false,
    enabled: Boolean = true,
    large: Boolean = false,
    onClick: () -> Unit,
) {
    val color = if (quiet) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .epicClickable(enabled = enabled, onClick = onClick)
            .clip(EpicButtonShape)
            .then(
                if (quiet) Modifier
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .border(1.dp, epicLine(), EpicButtonShape)
                else Modifier.background(epicGradient())
            )
            .padding(horizontal = if (large) 26.dp else 16.dp, vertical = if (large) 13.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        content = {
            icon?.let {
                Icon(modifier = Modifier.size(if (large) 22.dp else 18.dp), imageVector = it, contentDescription = null, tint = color)
            }
            Text(
                text = text,
                color = color,
                maxLines = 1,
                style = if (large) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    )
}

@Composable
internal fun EpicBadge(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Text(
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        text = text,
        color = color,
        maxLines = 1,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold
    )
}

/** "Epic Client" with the first word in the brand gradient. */
@Composable
internal fun EpicWordmark(style: TextStyle, modifier: Modifier = Modifier) {
    val gradient = epicGradient()
    Text(
        modifier = modifier,
        text = buildAnnotatedString {
            withStyle(SpanStyle(brush = gradient)) { append("Epic") }
            append(" Client")
        },
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        style = style,
        fontWeight = FontWeight.Bold
    )
}

@Composable
internal fun EpicSection(title: String, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = title,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        actions()
    }
}

/** A row of small choices, like the filters on the New instance page. */
@Composable
internal fun EpicChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Text(
        modifier = modifier
            .epicClickable(onClick = onClick)
            .clip(CircleShape)
            .background(if (selected) accent.copy(alpha = 0.18f) else epicPanel())
            .border(1.dp, if (selected) accent else epicLine(), CircleShape)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        text = text,
        color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        style = MaterialTheme.typography.labelLarge
    )
}
