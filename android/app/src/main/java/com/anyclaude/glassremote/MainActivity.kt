package com.anyclaude.glassremote

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.anyclaude.glassremote.ui.ConnectScreen
import com.anyclaude.glassremote.ui.GlassColors
import com.anyclaude.glassremote.ui.LiquidBackground
import com.anyclaude.glassremote.ui.LocalHapticsEnabled
import com.anyclaude.glassremote.ui.LocalHazeState
import com.anyclaude.glassremote.ui.RemoteScreen
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { GlassRemoteApp() }
    }
}

@Composable
fun GlassRemoteApp(vm: RemoteViewModel = viewModel()) {
    val haze = rememberHazeState()
    val state by vm.client.state.collectAsStateWithLifecycle()

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = GlassColors.Blue,
            background = GlassColors.Base,
            surface = GlassColors.Base,
        )
    ) {
        CompositionLocalProvider(
            LocalHazeState provides haze,
            LocalHapticsEnabled provides vm.haptics,
        ) {
            Box(Modifier.fillMaxSize()) {
                LiquidBackground(Modifier.hazeSource(haze))
                AnimatedContent(
                    targetState = state is ConnState.Connected,
                    transitionSpec = {
                        (fadeIn() + scaleIn(initialScale = 0.96f)) togetherWith fadeOut()
                    },
                    label = "root",
                ) { connected ->
                    val s = state
                    if (connected && s is ConnState.Connected) RemoteScreen(vm, s)
                    else ConnectScreen(vm, state)
                }
            }
        }
    }
}
