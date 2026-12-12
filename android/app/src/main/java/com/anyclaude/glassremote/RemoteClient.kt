package com.anyclaude.glassremote

import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import javax.net.SocketFactory

const val DEFAULT_PORT = 47800

private object NoDelaySocketFactory : SocketFactory() {
    private val base = SocketFactory.getDefault()
    private fun Socket.noDelay() = apply { tcpNoDelay = true }
    override fun createSocket(): Socket = base.createSocket().noDelay()
    override fun createSocket(host: String, port: Int): Socket = base.createSocket(host, port).noDelay()
    override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int): Socket =
        base.createSocket(host, port, localHost, localPort).noDelay()
    override fun createSocket(host: InetAddress, port: Int): Socket = base.createSocket(host, port).noDelay()
    override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress, localPort: Int): Socket =
        base.createSocket(address, port, localAddress, localPort).noDelay()
}

sealed interface ConnState {
    data object Idle : ConnState
    data class Connecting(val host: String) : ConnState
    data class Connected(val host: String, val port: Int, val name: String, val os: String) : ConnState
    data class Failed(val message: String) : ConnState
}

data class FoundComputer(val name: String, val host: String, val port: Int, val os: String)

/** Talks to glass_remote_server.py over a WebSocket. Every command is one small JSON message. */
class RemoteClient {
    private val http = OkHttpClient.Builder()
        // Send every tiny pointer message at once instead of letting TCP batch
        // them (Nagle's algorithm), which made the cursor move in jumps.
        .socketFactory(NoDelaySocketFactory)
        .connectTimeout(5, TimeUnit.SECONDS)
        .pingInterval(10, TimeUnit.SECONDS)
        .build()

    private var socket: WebSocket? = null
    private val _state = MutableStateFlow<ConnState>(ConnState.Idle)
    val state: StateFlow<ConnState> = _state
    private val _notices = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val notices: SharedFlow<String> = _notices

    fun connect(host: String, port: Int, pin: String) {
        socket?.cancel()
        _state.value = ConnState.Connecting(host)
        val request = Request.Builder().url("ws://$host:$port").build()
        socket = http.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send(JSONObject().put("t", "auth").put("pin", pin).toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (webSocket !== socket) return
                val msg = runCatching { JSONObject(text) }.getOrNull() ?: return
                when (msg.optString("t")) {
                    "auth_ok" -> _state.value = ConnState.Connected(
                        host, port, msg.optString("name", host), msg.optString("os", "")
                    )
                    "auth_fail" -> {
                        _state.value = ConnState.Failed("Wrong PIN. Check the PIN shown on your computer.")
                        webSocket.close(1000, null)
                    }
                    "error" -> _notices.tryEmit(msg.optString("msg", "Something went wrong"))
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (webSocket !== socket) return
                socket = null
                val wasConnected = _state.value is ConnState.Connected
                _state.value = ConnState.Failed(
                    if (wasConnected) "Connection lost."
                    else "Couldn't reach $host:$port. Is the server running on the same Wi-Fi?"
                )
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (webSocket !== socket) return
                socket = null
                if (_state.value is ConnState.Connected) _state.value = ConnState.Idle
            }
        })
    }

    fun disconnect() {
        socket?.close(1000, "bye")
        socket = null
        _state.value = ConnState.Idle
    }

    private fun send(type: String, build: JSONObject.() -> Unit = {}) {
        if (_state.value !is ConnState.Connected) return
        socket?.send(JSONObject().put("t", type).apply(build).toString())
    }

    fun move(dx: Int, dy: Int) = send("move") { put("dx", dx); put("dy", dy) }
    fun click(button: String = "left", count: Int = 1) = send("click") { put("b", button); put("n", count) }
    fun buttonDown(button: String = "left") = send("down") { put("b", button) }
    fun buttonUp(button: String = "left") = send("up") { put("b", button) }
    fun scroll(dx: Float, dy: Float) = send("scroll") { put("dx", dx.toDouble()); put("dy", dy.toDouble()) }
    fun text(s: String) = send("text") { put("s", s) }
    fun key(k: String, mods: List<String> = emptyList()) = send("key") { put("k", k); put("mods", JSONArray(mods)) }
    fun media(action: String) = send("media") { put("a", action) }
    fun power(action: String) = send("power") { put("a", action) }
}

/** Broadcasts a discovery packet on the Wi-Fi network and collects replies from servers. */
suspend fun discoverComputers(context: Context, port: Int = DEFAULT_PORT, timeoutMs: Long = 1500): List<FoundComputer> =
    withContext(Dispatchers.IO) {
        val found = linkedMapOf<String, FoundComputer>()
        runCatching {
            DatagramSocket().use { socket ->
                socket.broadcast = true
                socket.soTimeout = 250
                val payload = "GLASSREMOTE_DISCOVER".toByteArray()
                for (address in broadcastAddresses(context)) {
                    runCatching { socket.send(DatagramPacket(payload, payload.size, address, port + 1)) }
                }
                val deadline = System.currentTimeMillis() + timeoutMs
                val buf = ByteArray(1024)
                while (System.currentTimeMillis() < deadline) {
                    val packet = DatagramPacket(buf, buf.size)
                    try {
                        socket.receive(packet)
                    } catch (_: SocketTimeoutException) {
                        continue
                    }
                    val json = runCatching { JSONObject(String(packet.data, 0, packet.length)) }.getOrNull() ?: continue
                    val host = packet.address.hostAddress ?: continue
                    found[host] = FoundComputer(
                        name = json.optString("name", host),
                        host = host,
                        port = json.optInt("port", port),
                        os = json.optString("os", ""),
                    )
                }
            }
        }
        found.values.toList()
    }

@Suppress("DEPRECATION")
private fun broadcastAddresses(context: Context): List<InetAddress> {
    val list = mutableListOf(InetAddress.getByName("255.255.255.255"))
    runCatching {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val dhcp = wifi.dhcpInfo
        if (dhcp != null && dhcp.ipAddress != 0) {
            val broadcast = (dhcp.ipAddress and dhcp.netmask) or dhcp.netmask.inv()
            val bytes = ByteArray(4) { i -> (broadcast shr (i * 8) and 0xFF).toByte() }
            list += InetAddress.getByAddress(bytes)
        }
    }
    return list
}
