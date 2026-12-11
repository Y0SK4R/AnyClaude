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
import org.json.JSONArray
import org.json.JSONObject

/** A computer the app has connected to before, with its PIN, for one-tap reconnecting. */
data class SavedComputer(val label: String, val host: String, val port: Int, val pin: String, val os: String) {
    val key get() = "$host:$port"
    /** Tailscale addresses live in 100.64.0.0/10. */
    val isRemote get() = isTailscaleAddress(host)
}

fun isTailscaleAddress(host: String): Boolean {
    val parts = host.split(".")
    if (parts.size != 4 || parts[0] != "100") return false
    val second = parts[1].toIntOrNull() ?: return false
    return second in 64..127
}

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

    var saved by mutableStateOf(loadSaved())
        private set

    private var scanJob: Job? = null

    private fun loadSaved(): List<SavedComputer> = runCatching {
        val arr = JSONArray(prefs.getString("saved", "[]"))
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            SavedComputer(o.getString("label"), o.getString("host"), o.getInt("port"), o.getString("pin"), o.optString("os"))
        }
    }.getOrDefault(emptyList())

    private fun storeSaved(list: List<SavedComputer>) {
        saved = list
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("label", it.label).put("host", it.host).put("port", it.port).put("pin", it.pin).put("os", it.os))
        }
        prefs.edit { putString("saved", arr.toString()) }
    }

    /** Remember a computer after a successful connection; the newest goes first. */
    private fun rememberComputer(c: ConnState.Connected) {
        val pin = prefs.getString("pin", null) ?: return
        val where = if (isTailscaleAddress(c.host)) "Remote" else "Wi-Fi"
        val entry = SavedComputer("${c.name} · $where", c.host, c.port, pin, c.os)
        storeSaved(listOf(entry) + saved.filter { it.key != entry.key })
    }

    fun forget(computer: SavedComputer) {
        storeSaved(saved.filter { it.key != computer.key })
    }

    fun connectSaved(computer: SavedComputer) = connect(computer.host, computer.port, computer.pin)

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
                        rememberComputer(s)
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
        if (forget) {
            val host = prefs.getString("host", null)
            val port = prefs.getInt("port", DEFAULT_PORT)
            storeSaved(saved.filter { it.key != "$host:$port" })
            prefs.edit { remove("pin") }
        }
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
