package com.nova.assistant.robot

import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject

/** JSON wire protocol for the future ESP32 robot (see docs/ESP32_PROTOCOL.md). Pure functions, unit-tested. */
object RobotProtocol {
    const val VERSION = 1

    private fun base(type: String) = JSONObject().put("v", VERSION).put("type", type)

    fun drive(left: Float, right: Float, speed: Float): String =
        base("drive").put("left", left.toDouble()).put("right", right.toDouble()).put("speed", speed.toDouble()).toString()

    fun head(pan: Float, tilt: Float): String = base("head").put("pan", pan.toDouble()).put("tilt", tilt.toDouble()).toString()

    fun arm(joints: List<Float>): String {
        val a = JSONArray(); joints.forEach { a.put(it.toDouble()) }
        return base("arm").put("joints", a).toString()
    }

    fun gripper(v: Float): String = base("gripper").put("value", v.toDouble()).toString()
    fun ping(): String = base("ping").toString()

    data class Telemetry(val battery: Float, val distanceCm: Float)

    fun parseTelemetry(json: String): Telemetry? = try {
        val o = JSONObject(json)
        if (o.optString("type") == "telemetry")
            Telemetry(o.getDouble("battery").toFloat(), o.getDouble("distance_cm").toFloat())
        else null
    } catch (e: Exception) { null }
}

/** WebSocket client for the real robot. DISABLED by default: connect() refuses until [enabled] is set true. */
class RobotLink(private val client: OkHttpClient = OkHttpClient()) {
    val connected = MutableStateFlow(false)
    val lastTelemetry = MutableStateFlow<RobotProtocol.Telemetry?>(null)
    @Volatile var enabled: Boolean = false
    private var ws: WebSocket? = null

    fun connect(url: String): Boolean {
        if (!enabled) return false
        if (!(url.startsWith("ws://") || url.startsWith("wss://"))) return false
        disconnect()
        ws = client.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) { connected.value = true }
            override fun onMessage(webSocket: WebSocket, text: String) { RobotProtocol.parseTelemetry(text)?.let { lastTelemetry.value = it } }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { connected.value = false }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { connected.value = false }
        })
        return true
    }

    fun send(json: String): Boolean = ws?.send(json) == true

    fun disconnect() { ws?.close(1000, null); ws = null; connected.value = false }
}
