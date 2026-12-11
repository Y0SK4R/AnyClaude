package com.anyclaude.glassremote

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class RemoteViewModel(app: Application) : AndroidViewModel(app) {
    val client = RemoteClient()
    private val prefs = app.getSharedPreferences("glass_remote", Context.MODE_PRIVATE)

    var discovered by mutableStateOf<List<FoundComputer>>(emptyList())
        private set
    var scanning by mutableStateOf(false)
        private set

    var sensitivity by mutableFloatStateOf(prefs.getFloat("sensitivity", 1.6f))
        private set
    var naturalScroll by mutableStateOf(prefs.getBoolean("natural_scroll", true))
        private set
    var haptics by mutableStateOf(prefs.getBoolean("haptics", true))
        private set

    val lastHost: String? get() = prefs.getString("host", null)
    val lastName: String? get() = prefs.getString("name", null)

    private var scanJob: Job? = null

    init {
        // Reconnect to the last computer automatically.
        val host = prefs.getString("host", null)
        val pin = prefs.getString("pin", null)
        if (host != null && pin != null) client.connect(host, prefs.getInt("port", DEFAULT_PORT), pin)

        viewModelScope.launch {
            var wasConnected = false
            var retries = 0
            client.state.collect { s ->
                when (s) {
                    is ConnState.Connected -> {
                        wasConnected = true
                        retries = 0
                        prefs.edit { putString("name", s.name) }
                        stopScanning()
                    }
                    is ConnState.Failed -> {
                        // The link dropped (Wi-Fi blip, phone woke up): quietly retry a few times.
                        val h = prefs.getString("host", null)
                        val pin = prefs.getString("pin", null)
                        if (wasConnected && retries < 3 && h != null && pin != null) {
                            retries++
                            delay(1500L * retries)
                            client.connect(h, prefs.getInt("port", DEFAULT_PORT), pin)
                        } else {
                            wasConnected = false
                        }
                    }
                    ConnState.Idle -> wasConnected = false
                    is ConnState.Connecting -> Unit
                }
            }
        }
    }

    fun startScanning() {
        if (scanJob?.isActive == true) return
        scanJob = viewModelScope.launch {
            while (isActive) {
                scanning = true
                val found = discoverComputers(getApplication())
                // Keep previously seen computers briefly so the list doesn't flicker.
                discovered = (found + discovered).distinctBy { it.host }.take(8)
                scanning = false
                delay(2500)
            }
        }
    }

    fun stopScanning() {
        scanJob?.cancel()
        scanning = false
    }

    fun connect(host: String, port: Int, pin: String) {
        prefs.edit {
            putString("host", host); putInt("port", port); putString("pin", pin)
        }
        client.connect(host, port, pin)
    }

    fun disconnect(forget: Boolean) {
        if (forget) prefs.edit { remove("pin") }
        client.disconnect()
    }

    fun updateSensitivity(v: Float) {
        sensitivity = v; prefs.edit { putFloat("sensitivity", v) }
    }

    fun updateNaturalScroll(v: Boolean) {
        naturalScroll = v; prefs.edit { putBoolean("natural_scroll", v) }
    }

    fun updateHaptics(v: Boolean) {
        haptics = v; prefs.edit { putBoolean("haptics", v) }
    }

    override fun onCleared() {
        client.disconnect()
    }
}
