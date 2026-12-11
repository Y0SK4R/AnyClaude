package com.anyclaude.glassremote.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anyclaude.glassremote.RemoteViewModel
import kotlin.math.max
import kotlin.math.min

private const val LONG_PRESS_MS = 420L
private const val TAP_MAX_MS = 280L
private const val SCROLL_DP_PER_NOTCH = 16f

/**
 * One finger moves the pointer, tap clicks, two-finger tap right-clicks,
 * three-finger tap middle-clicks, two fingers scroll, and press-and-hold
 * then drag selects or moves things.
 */
@Composable
fun TrackpadTab(vm: RemoteViewModel) {
    val client = vm.client
    val sensitivity by rememberUpdatedState(vm.sensitivity)
    val natural by rememberUpdatedState(vm.naturalScroll)
    val haptic = LocalHapticFeedback.current
    val hapticsOn by rememberUpdatedState(LocalHapticsEnabled.current)
    val touches = remember { mutableStateListOf<Offset>() }
    var dragging by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        GlassPanel(Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(34.dp)) {
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        val slop = viewConfiguration.touchSlop
                        val remainder = floatArrayOf(0f, 0f)
                        fun moveBy(d: Offset) {
                            val dx = d.x / density
                            val dy = d.y / density
                            val speed = kotlin.math.sqrt(dx * dx + dy * dy)
                            val gain = sensitivity * (1f + min(speed, 30f) * 0.07f)
                            remainder[0] += dx * gain * density / 1.5f
                            remainder[1] += dy * gain * density / 1.5f
                            val ix = remainder[0].toInt()
                            val iy = remainder[1].toInt()
                            if (ix != 0 || iy != 0) {
                                remainder[0] -= ix; remainder[1] -= iy
                                client.move(ix, iy)
                            }
                        }

                        awaitEachGesture {
                            val first = awaitFirstDown(requireUnconsumed = false)
                            val start = first.uptimeMillis
                            var lastTime = start
                            var maxPointers = 1
                            var travelled = 0f
                            var drag = false
                            touches.clear(); touches.add(first.position)

                            while (true) {
                                val waitingForHold = !drag && maxPointers == 1 && travelled < slop
                                val event = if (waitingForHold) {
                                    withTimeoutOrNull(max(1L, LONG_PRESS_MS - (lastTime - start))) { awaitPointerEvent() }
                                } else awaitPointerEvent()

                                if (event == null) {
                                    // Held still: start a drag (mouse button down).
                                    drag = true; dragging = true
                                    if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    client.buttonDown("left")
                                    continue
                                }

                                val down = event.changes.filter { it.pressed }
                                lastTime = event.changes.maxOf { it.uptimeMillis }
                                maxPointers = max(maxPointers, down.size)
                                touches.clear(); down.forEach { touches.add(it.position) }
                                if (down.isEmpty()) break

                                if (down.size == 1) {
                                    val d = down[0].position - down[0].previousPosition
                                    travelled += d.getDistance()
                                    if (maxPointers == 1 || drag) moveBy(d)
                                } else {
                                    var sum = Offset.Zero
                                    down.forEach { sum += it.position - it.previousPosition }
                                    val avg = sum / down.size.toFloat()
                                    travelled += avg.getDistance()
                                    if (down.size == 2) {
                                        val sign = if (natural) 1f else -1f
                                        client.scroll(
                                            -sign * avg.x / density / SCROLL_DP_PER_NOTCH,
                                            sign * avg.y / density / SCROLL_DP_PER_NOTCH,
                                        )
                                    }
                                }
                                event.changes.forEach { it.consume() }
                            }

                            touches.clear()
                            val duration = lastTime - start
                            if (drag) {
                                client.buttonUp("left")
                                dragging = false
                            } else if (travelled < slop * 1.5f && duration < TAP_MAX_MS + 120) {
                                if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                when {
                                    maxPointers >= 3 -> client.click("middle")
                                    maxPointers == 2 -> client.click("right")
                                    else -> client.click("left")
                                }
                            }
                        }
                    },
            ) {
                // Glowing fingertips under the glass.
                Canvas(Modifier.fillMaxSize()) {
                    touches.forEach { p ->
                        val glow = if (dragging) GlassColors.Pink else GlassColors.Teal
                        drawCircle(
                            Brush.radialGradient(
                                listOf(Color.White.copy(alpha = 0.55f), glow.copy(alpha = 0.35f), Color.Transparent),
                                center = p, radius = 70.dp.toPx(),
                            ),
                            radius = 70.dp.toPx(), center = p,
                        )
                    }
                }
                if (touches.isEmpty()) {
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Trackpad", color = GlassColors.TextTertiary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Tap to click · two-finger tap to right-click\nTwo fingers to scroll · hold, then drag",
                            color = GlassColors.TextTertiary.copy(alpha = 0.35f), fontSize = 13.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 19.sp,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().height(64.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassButton(
                onClick = { client.click("left") },
                modifier = Modifier.weight(1f).fillMaxSize(),
                shape = RoundedCornerShape(topStart = 26.dp, bottomStart = 26.dp, topEnd = 12.dp, bottomEnd = 12.dp),
                blur = true,
            ) { Text("Left", color = GlassColors.TextSecondary, fontSize = 15.sp, fontWeight = FontWeight.Medium) }
            GlassButton(
                onClick = { client.click("left", 2) },
                modifier = Modifier.weight(0.7f).fillMaxSize(),
                shape = RoundedCornerShape(12.dp),
                blur = true,
            ) { Text("Double", color = GlassColors.TextSecondary, fontSize = 15.sp, fontWeight = FontWeight.Medium) }
            GlassButton(
                onClick = { client.click("right") },
                modifier = Modifier.weight(1f).fillMaxSize(),
                shape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp, topEnd = 26.dp, bottomEnd = 26.dp),
                blur = true,
            ) { Text("Right", color = GlassColors.TextSecondary, fontSize = 15.sp, fontWeight = FontWeight.Medium) }
        }
    }
}
