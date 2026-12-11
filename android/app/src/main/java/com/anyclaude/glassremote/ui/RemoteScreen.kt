package com.anyclaude.glassremote.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anyclaude.glassremote.ConnState
import com.anyclaude.glassremote.RemoteViewModel
import kotlin.math.abs

private data class Tab(val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("Trackpad", Icons.Rounded.TouchApp),
    Tab("Keyboard", Icons.Rounded.Keyboard),
    Tab("Media", Icons.Rounded.MusicNote),
    Tab("System", Icons.Rounded.PowerSettingsNew),
)

@Composable
fun RemoteScreen(vm: RemoteViewModel, conn: ConnState.Connected) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        vm.client.notices.collect { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ConnectionPill(conn, Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp))
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "tab",
            ) { t ->
                when (t) {
                    0 -> TrackpadTab(vm)
                    1 -> KeyboardTab(vm, conn.os)
                    2 -> MediaTab(vm, conn.os)
                    else -> SystemTab(vm, conn)
                }
            }
        }
        LiquidTabBar(tab, onSelect = { tab = it }, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
    }
}

@Composable
private fun ConnectionPill(conn: ConnState.Connected, modifier: Modifier = Modifier) {
    GlassPanel(modifier, shape = PillShape) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            PulsingDot(GlassColors.Teal)
            Spacer(Modifier.width(10.dp))
            Text(conn.name, color = GlassColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(6.dp))
            Text(osLabel(conn.os), color = GlassColors.TextTertiary, fontSize = 13.sp)
        }
    }
}

/**
 * Floating capsule tab bar. The selected-tab lens slides with a spring and
 * stretches while it moves, like a drop of liquid.
 */
@Composable
private fun LiquidTabBar(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val pos = remember { Animatable(selected.toFloat()) }
    LaunchedEffect(selected) {
        pos.animateTo(selected.toFloat(), spring(dampingRatio = 0.68f, stiffness = 380f))
    }
    GlassPanel(modifier.fillMaxWidth().height(72.dp), shape = PillShape) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(6.dp)) {
            val itemWidth = maxWidth / tabs.size
            val stretch = 1f + (abs(pos.value - selected) * 0.35f).coerceAtMost(0.35f)
            Box(
                Modifier
                    .offset(x = itemWidth * pos.value)
                    .width(itemWidth)
                    .fillMaxHeight()
                    .graphicsLayer { scaleX = stretch; scaleY = 1f / (0.5f + stretch / 2f) }
                    .glass(PillShape, blur = false, tint = Color.White.copy(alpha = 0.16f), highlight = 1.6f)
            )
            Row(Modifier.fillMaxSize()) {
                tabs.forEachIndexed { i, t ->
                    val isSel = i == selected
                    GlassButton(
                        onClick = { onSelect(i) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        shape = PillShape,
                        bare = true,
                        contentDescription = t.label,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                t.icon, null,
                                tint = if (isSel) Color.White else GlassColors.TextTertiary,
                                modifier = Modifier.size(24.dp),
                            )
                            Text(
                                t.label,
                                color = if (isSel) Color.White else GlassColors.TextTertiary,
                                fontSize = 11.sp, fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }
}
