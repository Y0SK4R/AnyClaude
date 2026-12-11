package com.anyclaude.glassremote.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anyclaude.glassremote.ConnState
import com.anyclaude.glassremote.DEFAULT_PORT
import com.anyclaude.glassremote.FoundComputer
import com.anyclaude.glassremote.RemoteViewModel
import com.anyclaude.glassremote.SavedComputer

@Composable
fun ConnectScreen(vm: RemoteViewModel, state: ConnState) {
    var selected by remember { mutableStateOf<FoundComputer?>(null) }
    var manual by remember { mutableStateOf(false) }
    var address by remember { mutableStateOf(vm.lastHost ?: "") }

    DisposableEffect(Unit) {
        vm.startScanning()
        onDispose { vm.stopScanning() }
    }

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(36.dp))
        Text("Glass Remote", color = GlassColors.TextPrimary, fontSize = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp)
        Spacer(Modifier.height(6.dp))
        Text(
            "Control your computer from your phone.",
            color = GlassColors.TextSecondary, fontSize = 17.sp,
        )
        Spacer(Modifier.height(28.dp))

        StatusBanner(state)

        if (vm.saved.isNotEmpty()) {
            GlassPanel(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.History, null, tint = GlassColors.TextSecondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Saved", color = GlassColors.TextSecondary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(14.dp))
                    vm.saved.forEachIndexed { i, pc ->
                        if (i > 0) Spacer(Modifier.height(10.dp))
                        SavedRow(pc, onConnect = { vm.connectSaved(pc) }, onForget = { vm.forget(pc) })
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        // Discovered computers
        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Wifi, null, tint = GlassColors.TextSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("On this Wi-Fi", color = GlassColors.TextSecondary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    if (vm.scanning || vm.discovered.isEmpty()) PulsingDot()
                }
                Spacer(Modifier.height(14.dp))
                if (vm.discovered.isEmpty()) {
                    Text(
                        "Looking for computers running the Glass Remote server…",
                        color = GlassColors.TextTertiary, fontSize = 15.sp,
                        modifier = Modifier.padding(vertical = 10.dp),
                    )
                }
                vm.discovered.forEach { pc ->
                    ComputerRow(pc, selected = selected?.host == pc.host) {
                        selected = pc; manual = false
                    }
                    Spacer(Modifier.height(10.dp))
                }
                GlassButton(
                    onClick = { manual = !manual; selected = null },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(18.dp),
                    active = manual,
                    tint = Color.White.copy(alpha = 0.05f),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Edit, null, tint = GlassColors.TextSecondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Enter address manually", color = GlassColors.TextSecondary, fontSize = 15.sp)
                    }
                }
            }
        }

        AnimatedVisibility(manual, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column {
                Spacer(Modifier.height(14.dp))
                GlassTextField(
                    value = address,
                    onValueChange = { address = it.trim() },
                    placeholder = "192.168.1.20  or  100.x.x.x (Tailscale)",
                    keyboardType = KeyboardType.Uri,
                )
            }
        }

        val target: Pair<String, Int>? = when {
            selected != null -> selected!!.host to selected!!.port
            manual && address.isNotBlank() -> parseAddress(address)
            else -> null
        }

        AnimatedVisibility(target != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column {
                Spacer(Modifier.height(18.dp))
                PinEntry(
                    title = selected?.name ?: target?.first ?: "",
                    connecting = state is ConnState.Connecting,
                    // Only jump to the PIN after tapping a found computer; while the
                    // address is being typed, focus must stay in the address field.
                    autoFocus = selected != null,
                ) { pin -> target?.let { vm.connect(it.first, it.second, pin) } }
            }
        }

        Spacer(Modifier.height(18.dp))
        GlassPanel(Modifier.fillMaxWidth(), tint = Color.White.copy(alpha = 0.04f)) {
            Column(Modifier.padding(18.dp)) {
                Text("First time?", color = GlassColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Run the Glass Remote server on your computer:\n" +
                        "pip install -r requirements.txt\npython glass_remote_server.py\n\n" +
                        "It shows a 6-digit PIN. Keep your phone and computer on the same Wi-Fi.\n\n" +
                        "Away from home? Install Tailscale on both, then enter the computer's " +
                        "Remote address (100.x.x.x) manually. It's saved after the first time.",
                    color = GlassColors.TextSecondary, fontSize = 14.sp, lineHeight = 20.sp,
                )
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun SavedRow(pc: SavedComputer, onConnect: () -> Unit, onForget: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        GlassButton(
            onClick = onConnect,
            modifier = Modifier.weight(1f).height(68.dp),
            shape = RoundedCornerShape(20.dp),
            tint = if (pc.isRemote) GlassColors.Violet.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.08f),
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).glass(RoundedCornerShape(12.dp), blur = false, tint = Color.White.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (pc.isRemote) Icons.Rounded.Public else Icons.Rounded.Wifi, null,
                        tint = Color.White, modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(pc.label, color = GlassColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(
                        if (pc.isRemote) "Tailscale · ${pc.host}" else "${osLabel(pc.os)} · ${pc.host}",
                        color = GlassColors.TextTertiary, fontSize = 13.sp,
                    )
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        GlassButton(
            onClick = onForget,
            modifier = Modifier.size(44.dp),
            shape = Circle,
            tint = Color.White.copy(alpha = 0.06f),
            contentDescription = "Forget ${pc.label}",
        ) { Icon(Icons.Rounded.Close, null, tint = GlassColors.TextSecondary, modifier = Modifier.size(18.dp)) }
    }
}

private fun parseAddress(s: String): Pair<String, Int>? {
    val host = s.substringBefore(":").ifBlank { return null }
    val port = s.substringAfter(":", "").toIntOrNull() ?: DEFAULT_PORT
    return host to port
}

@Composable
private fun StatusBanner(state: ConnState) {
    val text = when (state) {
        is ConnState.Connecting -> "Connecting to ${state.host}…"
        is ConnState.Failed -> state.message
        else -> null
    }
    AnimatedVisibility(text != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        Column {
            GlassPanel(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                tint = if (state is ConnState.Failed) GlassColors.Danger.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.08f),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (state is ConnState.Connecting) { PulsingDot(); Spacer(Modifier.width(12.dp)) }
                    Text(text ?: "", color = GlassColors.TextPrimary, fontSize = 15.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun ComputerRow(pc: FoundComputer, selected: Boolean, onClick: () -> Unit) {
    GlassButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(68.dp),
        shape = RoundedCornerShape(20.dp),
        active = selected,
        tint = if (selected) GlassColors.Blue.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).glass(RoundedCornerShape(12.dp), blur = false, tint = Color.White.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (pc.os == "Darwin") Icons.Rounded.Laptop else Icons.Rounded.Computer, null,
                    tint = Color.White, modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(pc.name, color = GlassColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text("${osLabel(pc.os)} · ${pc.host}", color = GlassColors.TextTertiary, fontSize = 13.sp)
            }
        }
    }
}

fun osLabel(os: String) = when (os) {
    "Darwin" -> "macOS"
    "" -> "Computer"
    else -> os
}

@Composable
private fun PinEntry(title: String, connecting: Boolean, autoFocus: Boolean, onSubmit: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(title, autoFocus) { if (autoFocus) runCatching { focus.requestFocus() } }
    // A finished attempt that didn't take us to the remote screen failed: clear for a retry.
    LaunchedEffect(connecting) { if (!connecting && pin.length == 6) pin = "" }

    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Enter the PIN shown on", color = GlassColors.TextSecondary, fontSize = 15.sp)
            Text(title, color = GlassColors.TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            Box {
                // The real input is invisible; the six glass cells mirror it.
                BasicTextField(
                    value = pin,
                    onValueChange = { v ->
                        pin = v.filter(Char::isDigit).take(6)
                        if (pin.length == 6) onSubmit(pin)
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { if (pin.length == 6) onSubmit(pin) }),
                    modifier = Modifier.matchParentSizeSafe().alpha(0f).focusRequester(focus),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(6) { i ->
                        val filled = i < pin.length
                        Box(
                            Modifier
                                .size(width = 44.dp, height = 56.dp)
                                .glass(
                                    RoundedCornerShape(14.dp), blur = false,
                                    tint = if (i == pin.length) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.08f),
                                    highlight = if (i == pin.length) 1.6f else 1f,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (filled) Box(Modifier.size(12.dp).background(Color.White, Circle))
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            GlassButton(
                onClick = { if (pin.length == 6) onSubmit(pin) else runCatching { focus.requestFocus() } },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = PillShape,
                tint = GlassColors.Blue.copy(alpha = if (pin.length == 6) 0.55f else 0.25f),
            ) {
                Text(
                    if (connecting) "Connecting…" else "Connect",
                    color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

// BoxScope.matchParentSize is only reachable inside BoxScope; this keeps the call site tidy.
@Composable
private fun Modifier.matchParentSizeSafe(): Modifier = this.then(Modifier.fillMaxWidth().height(56.dp))

@Composable
fun PulsingDot(color: Color = GlassColors.Teal) {
    val a by rememberInfiniteTransition(label = "pulse").animateFloat(
        0.3f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse), label = "a",
    )
    Box(Modifier.size(9.dp).alpha(a).background(color, Circle))
}

@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    GlassPanel(modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Box(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            if (value.isEmpty()) Text(placeholder, color = GlassColors.TextTertiary, fontSize = 16.sp)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                cursorBrush = SolidColor(Color.White),
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
