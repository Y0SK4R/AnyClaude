package com.anyclaude.glassremote.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

/** The backdrop every glass surface blurs. Provided once at the root. */
val LocalHazeState = staticCompositionLocalOf<HazeState> { error("No HazeState provided") }

/** Whether controls should buzz on press. */
val LocalHapticsEnabled = staticCompositionLocalOf { true }

object GlassColors {
    val Base = Color(0xFF0A0C18)
    val Blue = Color(0xFF4F7BFF)
    val Violet = Color(0xFF9B5CFF)
    val Pink = Color(0xFFFF5FA2)
    val Teal = Color(0xFF2FE0C8)
    val Amber = Color(0xFFFFB547)
    val Danger = Color(0xFFFF5A5F)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xB3FFFFFF)
    val TextTertiary = Color(0x73FFFFFF)
}

/**
 * Slowly drifting colour fields behind the glass. Glass only looks like glass
 * when there is something colourful under it to bend and blur.
 */
@Composable
fun LiquidBackground(modifier: Modifier = Modifier) {
    val t by rememberInfiniteTransition(label = "bg").animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(28_000, easing = LinearEasing), RepeatMode.Restart),
        label = "bgPhase",
    )
    Canvas(modifier.fillMaxSize().background(GlassColors.Base)) {
        val w = size.width
        val h = size.height
        val r = maxOf(w, h)
        fun blob(color: Color, cx: Float, cy: Float, radius: Float, alpha: Float) {
            val c = Offset(cx * w, cy * h)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * 0.35f), Color.Transparent),
                    center = c, radius = radius,
                ),
                radius = radius, center = c,
            )
        }
        blob(GlassColors.Blue, 0.15f + 0.12f * sin(t), 0.12f + 0.06f * cos(t), r * 0.62f, 0.85f)
        blob(GlassColors.Violet, 0.90f + 0.08f * cos(t * 2), 0.38f + 0.10f * sin(t), r * 0.55f, 0.75f)
        blob(GlassColors.Pink, 0.30f + 0.15f * cos(t), 0.78f + 0.06f * sin(t * 2), r * 0.50f, 0.65f)
        blob(GlassColors.Teal, 0.85f + 0.06f * sin(t * 3), 0.95f + 0.04f * cos(t), r * 0.42f, 0.55f)
    }
}

/**
 * The glass material: blurred, lightly tinted backdrop, a soft specular sheen
 * from the top, and a bright rim that fades around the edge like light caught
 * on a lens.
 *
 * Use [blur] = true for surfaces that sit directly on the background, and
 * false for controls inside another glass surface (cheaper, and avoids a
 * double-frosted look).
 */
@Composable
fun Modifier.glass(
    shape: Shape,
    blur: Boolean = true,
    tint: Color = Color.White.copy(alpha = 0.07f),
    highlight: Float = 1f,
    blurRadius: Dp = 28.dp,
): Modifier {
    val base = this.clip(shape)
    val surface = if (blur) {
        base.hazeEffect(
            state = LocalHazeState.current,
            style = HazeStyle(
                backgroundColor = GlassColors.Base,
                tints = listOf(HazeTint(tint)),
                blurRadius = blurRadius,
                noiseFactor = 0.04f,
            ),
        )
    } else {
        base.background(tint)
    }
    return surface
        .drawBehind {
            // Top sheen.
            drawRect(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.13f * highlight),
                    0.45f to Color.White.copy(alpha = 0.02f * highlight),
                    1f to Color.Transparent,
                )
            )
            // Faint glow pooling at the bottom edge, as light passes through.
            drawRect(
                Brush.verticalGradient(
                    0.75f to Color.Transparent,
                    1f to Color.White.copy(alpha = 0.05f * highlight),
                )
            )
        }
        .border(
            width = 1.dp,
            brush = Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.55f * highlight),
                0.35f to Color.White.copy(alpha = 0.10f * highlight),
                0.65f to Color.White.copy(alpha = 0.06f * highlight),
                1f to Color.White.copy(alpha = 0.30f * highlight),
            ),
            shape = shape,
        )
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(30.dp),
    blur: Boolean = true,
    tint: Color = Color.White.copy(alpha = 0.07f),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.glass(shape, blur = blur, tint = tint), content = content)
}

/**
 * A glass control that squishes and brightens under the finger.
 * With [repeat] = true it fires on press and keeps firing while held
 * (for arrows, backspace, volume).
 */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    blur: Boolean = false,
    tint: Color = Color.White.copy(alpha = 0.10f),
    active: Boolean = false,
    repeat: Boolean = false,
    bare: Boolean = false,
    contentDescription: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        if (pressed) 0.92f else 1f,
        spring(dampingRatio = 0.45f, stiffness = 700f),
        label = "press",
    )
    val haptic = LocalHapticFeedback.current
    val hapticsOn = LocalHapticsEnabled.current
    val click by rememberUpdatedState(onClick)
    val scope = rememberCoroutineScope()
    val fill = when {
        pressed -> tint.copy(alpha = (tint.alpha + 0.16f).coerceAtMost(1f))
        active -> tint.copy(alpha = (tint.alpha + 0.20f).coerceAtMost(1f))
        else -> tint
    }
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(if (bare) Modifier else Modifier.glass(shape, blur = blur, tint = fill, highlight = if (pressed || active) 1.5f else 1f))
            .semantics { role = Role.Button; contentDescription?.let { this.contentDescription = it } }
            .pointerInput(repeat) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        var repeater: Job? = null
                        if (repeat) {
                            if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            click()
                            repeater = scope.launch {
                                delay(380)
                                while (true) {
                                    click(); delay(55)
                                }
                            }
                        }
                        tryAwaitRelease()
                        repeater?.cancel()
                        pressed = false
                    },
                    onTap = {
                        if (!repeat) {
                            if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            click()
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

val PillShape = RoundedCornerShape(percent = 50)
val Circle = CircleShape

