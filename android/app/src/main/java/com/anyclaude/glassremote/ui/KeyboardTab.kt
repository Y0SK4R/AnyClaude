package com.anyclaude.glassremote.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anyclaude.glassremote.RemoteViewModel

private data class Shortcut(val label: String, val key: String, val mods: List<String>)

@Composable
fun KeyboardTab(vm: RemoteViewModel, os: String) {
    val client = vm.client
    val mac = os == "Darwin"
    var buffer by remember { mutableStateOf(TextFieldValue("")) }
    var mods by remember { mutableStateOf(setOf<String>()) }

    fun sendKey(k: String) {
        client.key(k, mods.toList())
        mods = emptySet()
    }

    val shortcuts = listOf(
        Shortcut("Copy", "c", listOf("primary")),
        Shortcut("Paste", "v", listOf("primary")),
        Shortcut("Cut", "x", listOf("primary")),
        Shortcut("Undo", "z", listOf("primary")),
        Shortcut("Redo", "z", listOf("primary", "shift")),
        Shortcut("Select all", "a", listOf("primary")),
        Shortcut("Switch app", "tab", listOf(if (mac) "meta" else "alt")),
        Shortcut("Close", if (mac) "w" else "f4", listOf(if (mac) "primary" else "alt")),
        Shortcut("New tab", "t", listOf("primary")),
        Shortcut("Find", "f", listOf("primary")),
        Shortcut("Save", "s", listOf("primary")),
        if (mac) Shortcut("Spotlight", "space", listOf("meta")) else Shortcut("Desktop", "d", listOf("meta")),
    )

    Column(Modifier.fillMaxSize().imePadding()) {
        // Live typing field: whatever you type here is typed on the computer.
        GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
            Box(Modifier.padding(horizontal = 18.dp, vertical = 18.dp)) {
                if (buffer.text.isEmpty()) {
                    Text("Tap here and type…", color = GlassColors.TextTertiary, fontSize = 17.sp)
                }
                BasicTextField(
                    value = buffer,
                    onValueChange = { new ->
                        val old = buffer.text
                        val now = new.text
                        val common = old.commonPrefixWith(now).length
                        val inserted = now.substring(common)
                        if (mods.isNotEmpty() && inserted.length == 1 && old.length == common) {
                            // A modifier is armed: send this letter as a shortcut instead of text.
                            sendKey(inserted.lowercase())
                            return@BasicTextField
                        }
                        repeat(old.length - common) { client.key("backspace") }
                        if (inserted.isNotEmpty()) {
                            inserted.split('\n').forEachIndexed { i, part ->
                                if (i > 0) client.key("enter")
                                if (part.isNotEmpty()) client.text(part)
                            }
                        }
                        // Keep the buffer short; the computer already has the text.
                        buffer = if (now.length > 120) TextFieldValue(now.takeLast(40), TextRange(40)) else new
                    },
                    textStyle = TextStyle(color = Color.White, fontSize = 17.sp),
                    cursorBrush = SolidColor(Color.White),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        client.key("enter"); buffer = TextFieldValue("")
                    }),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            SectionLabel("Modifiers")
            KeyRow {
                listOf("ctrl" to "Ctrl", "alt" to (if (mac) "Option" else "Alt"), "shift" to "Shift", "meta" to (if (mac) "Cmd" else "Win"))
                    .forEach { (k, label) ->
                        val on = k in mods
                        GlassButton(
                            onClick = { mods = if (on) mods - k else mods + k },
                            modifier = Modifier.weight(1f).height(50.dp),
                            blur = true, active = on,
                            tint = if (on) GlassColors.Blue.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.07f),
                        ) { KeyLabel(label) }
                    }
            }
            Spacer(Modifier.height(14.dp))
            SectionLabel("Keys")
            KeyRow {
                KeyText("Esc", Modifier.weight(1f)) { sendKey("esc") }
                KeyText("Tab", Modifier.weight(1f)) { sendKey("tab") }
                KeyIcon(Icons.AutoMirrored.Rounded.Backspace, "Backspace", Modifier.weight(1f), repeat = true) { sendKey("backspace") }
                KeyIcon(Icons.AutoMirrored.Rounded.KeyboardReturn, "Enter", Modifier.weight(1f)) { sendKey("enter") }
            }
            Spacer(Modifier.height(10.dp))
            KeyRow {
                KeyText("Del", Modifier.weight(1f), height = 100, repeat = true) { sendKey("delete") }
                KeyIcon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Left", Modifier.weight(1f), height = 100, repeat = true) { sendKey("left") }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    KeyIcon(Icons.Rounded.KeyboardArrowUp, "Up", Modifier.fillMaxWidth(), height = 47, repeat = true) { sendKey("up") }
                    KeyIcon(Icons.Rounded.KeyboardArrowDown, "Down", Modifier.fillMaxWidth(), height = 47, repeat = true) { sendKey("down") }
                }
                KeyIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Right", Modifier.weight(1f), height = 100, repeat = true) { sendKey("right") }
            }
            Spacer(Modifier.height(10.dp))
            KeyRow {
                KeyText("Home", Modifier.weight(1f)) { sendKey("home") }
                KeyText("End", Modifier.weight(1f)) { sendKey("end") }
                KeyText("PgUp", Modifier.weight(1f), repeat = true) { sendKey("pageup") }
                KeyText("PgDn", Modifier.weight(1f), repeat = true) { sendKey("pagedown") }
            }
            Spacer(Modifier.height(10.dp))
            (1..12).chunked(6).forEach { row ->
                KeyRow {
                    row.forEach { n -> KeyText("F$n", Modifier.weight(1f), height = 44) { sendKey("f$n") } }
                }
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(10.dp))
            SectionLabel("Shortcuts")
            shortcuts.chunked(3).forEach { row ->
                KeyRow {
                    row.forEach { s ->
                        KeyText(s.label, Modifier.weight(1f)) { client.key(s.key, s.mods) }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text.uppercase(), color = GlassColors.TextTertiary, fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp,
        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
    )
}

@Composable
private fun KeyRow(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun KeyLabel(text: String) {
    Text(text, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
}

@Composable
private fun KeyText(label: String, modifier: Modifier, height: Int = 54, repeat: Boolean = false, onClick: () -> Unit) {
    GlassButton(onClick, modifier.height(height.dp), blur = true, repeat = repeat, shape = RoundedCornerShape(18.dp)) {
        KeyLabel(label)
    }
}

@Composable
private fun KeyIcon(
    icon: ImageVector, description: String, modifier: Modifier,
    height: Int = 54, repeat: Boolean = false, onClick: () -> Unit,
) {
    GlassButton(
        onClick, modifier.height(height.dp),
        blur = true, repeat = repeat, shape = RoundedCornerShape(18.dp), contentDescription = description,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(24.dp))
    }
}
