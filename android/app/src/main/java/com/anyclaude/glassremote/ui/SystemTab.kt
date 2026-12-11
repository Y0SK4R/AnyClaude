package com.anyclaude.glassremote.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.anyclaude.glassremote.ConnState
import com.anyclaude.glassremote.RemoteViewModel

private data class PowerAction(val id: String, val label: String, val icon: ImageVector, val confirm: String?, val color: Color)

@Composable
fun SystemTab(vm: RemoteViewModel, conn: ConnState.Connected) {
    var pending by remember { mutableStateOf<PowerAction?>(null) }
    val actions = listOf(
        PowerAction("lock", "Lock", Icons.Rounded.Lock, null, GlassColors.Blue),
        PowerAction("sleep", "Sleep", Icons.Rounded.Bedtime, "Put ${conn.name} to sleep?", GlassColors.Violet),
        PowerAction("restart", "Restart", Icons.Rounded.RestartAlt, "Restart ${conn.name}? Unsaved work may be lost.", GlassColors.Amber),
        PowerAction("shutdown", "Shut down", Icons.Rounded.PowerSettingsNew, "Shut down ${conn.name}? Unsaved work may be lost.", GlassColors.Danger),
    )

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SectionLabel("Power")
        actions.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { a ->
                    GlassButton(
                        onClick = { if (a.confirm == null) vm.client.power(a.id) else pending = a },
                        modifier = Modifier.weight(1f).height(108.dp),
                        shape = RoundedCornerShape(28.dp), blur = true,
                        tint = a.color.copy(alpha = 0.14f),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(44.dp).glass(Circle, blur = false, tint = a.color.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center,
                            ) { Icon(a.icon, null, tint = Color.White, modifier = Modifier.size(24.dp)) }
                            Spacer(Modifier.height(10.dp))
                            Text(a.label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        Spacer(Modifier.height(10.dp))
        SectionLabel("Trackpad")
        GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp)) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Pointer speed", color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Text("%.1f×".format(vm.sensitivity), color = GlassColors.TextTertiary, fontSize = 15.sp)
                }
                Spacer(Modifier.height(14.dp))
                GlassSlider(vm.sensitivity, 0.5f..4f, vm::updateSensitivity)
                Spacer(Modifier.height(18.dp))
                SettingSwitch("Natural scrolling", vm.naturalScroll, vm::updateNaturalScroll)
                Spacer(Modifier.height(14.dp))
                SettingSwitch("Haptic feedback", vm.haptics, vm::updateHaptics)
            }
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel("Connection")
        GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp)) {
            Column(Modifier.padding(18.dp)) {
                Text(conn.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text("${osLabel(conn.os)} · ${conn.host}:${conn.port}", color = GlassColors.TextTertiary, fontSize = 14.sp)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassButton(
                        onClick = { vm.disconnect(forget = false) },
                        modifier = Modifier.weight(1f).height(50.dp), shape = PillShape,
                    ) { Text("Disconnect", color = Color.White, fontSize = 15.sp) }
                    GlassButton(
                        onClick = { vm.disconnect(forget = true) },
                        modifier = Modifier.weight(1f).height(50.dp), shape = PillShape,
                        tint = GlassColors.Danger.copy(alpha = 0.22f),
                    ) { Text("Forget PIN", color = Color.White, fontSize = 15.sp) }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    pending?.let { a ->
        GlassConfirmDialog(
            title = a.label,
            message = a.confirm ?: "",
            confirmLabel = a.label,
            confirmColor = a.color,
            onConfirm = { vm.client.power(a.id); pending = null },
            onDismiss = { pending = null },
        )
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
        GlassSwitch(checked, onChange)
    }
}

@Composable
fun GlassSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val knob by animateDpAsState(if (checked) 24.dp else 2.dp, spring(dampingRatio = 0.6f, stiffness = 500f), label = "knob")
    Box(
        Modifier
            .size(width = 58.dp, height = 34.dp)
            .glass(PillShape, blur = false, tint = if (checked) GlassColors.Teal.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.10f))
            .pointerInput(checked) { detectTapGestures { onChange(!checked) } },
    ) {
        Box(
            Modifier
                .offset(x = knob, y = 2.dp)
                .size(width = 32.dp, height = 30.dp)
                .glass(PillShape, blur = false, tint = Color.White.copy(alpha = 0.92f), highlight = 1.4f)
        )
    }
}

@Composable
fun GlassSlider(value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val latest by rememberUpdatedState(onChange)
    BoxWithConstraints(Modifier.fillMaxWidth().height(32.dp)) {
        val widthPx = constraints.maxWidth.toFloat()
        val trackWidth = maxWidth
        val fraction = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
        fun setFromX(x: Float) {
            val f = (x / widthPx).coerceIn(0f, 1f)
            latest(range.start + f * (range.endInclusive - range.start))
        }
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(widthPx) { detectTapGestures { setFromX(it.x) } }
                .pointerInput(widthPx) { detectHorizontalDragGestures { change, _ -> setFromX(change.position.x) } },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.fillMaxWidth().height(8.dp).glass(PillShape, blur = false, tint = Color.White.copy(alpha = 0.10f)))
            Box(
                Modifier.fillMaxWidth(fraction).height(8.dp)
                    .background(
                        androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(GlassColors.Blue, GlassColors.Teal)),
                        PillShape,
                    )
            )
            Box(
                Modifier
                    .offset(x = (trackWidth - 44.dp) * fraction)
                    .size(width = 44.dp, height = 28.dp)
                    .glass(PillShape, blur = false, tint = Color.White.copy(alpha = 0.9f), highlight = 1.4f)
            )
        }
    }
}

@Composable
fun GlassConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    confirmColor: Color,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        // Dialogs live in their own window, so the in-app blur can't reach the
        // backdrop; a deeper tint keeps the glass readable there.
        Box(
            Modifier
                .fillMaxWidth()
                .glass(RoundedCornerShape(32.dp), blur = false, tint = Color(0xE61B1F33), highlight = 1.2f)
        ) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(message, color = GlassColors.TextSecondary, fontSize = 15.sp, lineHeight = 21.sp)
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassButton(onDismiss, Modifier.weight(1f).height(50.dp), shape = PillShape) {
                        Text("Cancel", color = Color.White, fontSize = 16.sp)
                    }
                    GlassButton(
                        onConfirm, Modifier.weight(1f).height(50.dp), shape = PillShape,
                        tint = confirmColor.copy(alpha = 0.6f),
                    ) { Text(confirmLabel, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}
