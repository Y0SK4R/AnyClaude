package com.anyclaude.glassremote.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anyclaude.glassremote.RemoteViewModel

@Composable
fun MediaTab(vm: RemoteViewModel, os: String) {
    val client = vm.client
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(34.dp)) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Now Playing", color = GlassColors.TextTertiary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(22.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    RoundIcon(Icons.Rounded.SkipPrevious, "Previous track", 72) { client.media("prev") }
                    GlassButton(
                        onClick = { client.media("play_pause") },
                        modifier = Modifier.size(112.dp),
                        shape = Circle,
                        tint = Color.White.copy(alpha = 0.18f),
                        contentDescription = "Play or pause",
                    ) {
                        Row {
                            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(40.dp))
                            Icon(Icons.Rounded.Pause, null, tint = Color.White, modifier = Modifier.size(40.dp))
                        }
                    }
                    RoundIcon(Icons.Rounded.SkipNext, "Next track", 72) { client.media("next") }
                }
                Spacer(Modifier.height(28.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    RoundIcon(Icons.AutoMirrored.Rounded.VolumeOff, "Mute", 56) { client.media("mute") }
                    GlassButton(
                        onClick = { client.media("vol_down") },
                        modifier = Modifier.size(width = 92.dp, height = 56.dp),
                        shape = PillShape, repeat = true, contentDescription = "Volume down",
                    ) { Icon(Icons.AutoMirrored.Rounded.VolumeDown, null, tint = Color.White) }
                    GlassButton(
                        onClick = { client.media("vol_up") },
                        modifier = Modifier.size(width = 92.dp, height = 56.dp),
                        shape = PillShape, repeat = true, contentDescription = "Volume up",
                    ) { Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = Color.White) }
                }
                Spacer(Modifier.height(10.dp))
                Text("Hold a volume button to keep changing it", color = GlassColors.TextTertiary, fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth()) { SectionLabel("Presentation") }
        Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassButton(
                onClick = { client.key("left") },
                modifier = Modifier.weight(1f).fillMaxSize(),
                shape = RoundedCornerShape(30.dp), blur = true, contentDescription = "Previous slide",
            ) { SlideLabel(Icons.Rounded.ChevronLeft, "Back") }
            GlassButton(
                onClick = { client.key("right") },
                modifier = Modifier.weight(1.4f).fillMaxSize(),
                shape = RoundedCornerShape(30.dp), blur = true,
                tint = GlassColors.Blue.copy(alpha = 0.22f), contentDescription = "Next slide",
            ) { SlideLabel(Icons.Rounded.ChevronRight, "Next") }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().height(54.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassButton(
                onClick = {
                    if (os == "Darwin") client.key("enter", listOf("meta", "shift")) else client.key("f5")
                },
                modifier = Modifier.weight(1f).fillMaxSize(), blur = true, shape = PillShape,
            ) { Text("Start slideshow", color = Color.White, fontSize = 15.sp) }
            GlassButton(
                onClick = { client.key("esc") },
                modifier = Modifier.weight(1f).fillMaxSize(), blur = true, shape = PillShape,
            ) { Text("End", color = Color.White, fontSize = 15.sp) }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SlideLabel(icon: ImageVector, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(44.dp))
        Text(label, color = GlassColors.TextSecondary, fontSize = 14.sp)
    }
}

@Composable
private fun RoundIcon(icon: ImageVector, description: String, sizeDp: Int, onClick: () -> Unit) {
    GlassButton(onClick, Modifier.size(sizeDp.dp), shape = Circle, contentDescription = description) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size((sizeDp * 0.45f).dp))
    }
}
