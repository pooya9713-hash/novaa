package com.nova.assistant.ai

import com.nova.assistant.core.Action
import com.nova.assistant.data.NovaSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * OpenAI-compatible chat client. The model never executes anything: it only returns JSON which is mapped onto
 * the whitelisted [Action] set and then validated + confirmed by NovaBrain.
 */
class AIEngine {
    private val history = ArrayList<Pair<String, String>>()

    fun clearHistory() = history.clear()

    private fun urlAllowed(u: String): Boolean {
        val l = u.lowercase()
        return l.startsWith("https://") || l.startsWith("http://localhost") || l.startsWith("http://127.0.0.1") ||
            l.startsWith("http://10.") || l.startsWith("http://192.168.")
    }

    private fun systemPrompt(st: NovaSettings) = st.systemPrompt + """

Respond ONLY with one JSON object, no markdown. Schema:
{"action":"chat|send_sms|call|set_alarm|reminder|open_app|time","contact":"","text":"","hour":0,"minute":0,"app":"","reply":"short spoken reply"}
Use "chat" for normal conversation. Never invent contacts or numbers. Keep "reply" short."""

    suspend fun interpret(st: NovaSettings, apiKey: String, userText: String): Result<Action> = withContext(Dispatchers.IO) {
        runCatching {
            require(urlAllowed(st.baseUrl)) { "insecure_url" }
            val msgs = JSONArray().put(JSONObject().put("role", "system").put("content", systemPrompt(st)))
            history.takeLast(10).forEach { (r, c) -> msgs.put(JSONObject().put("role", r).put("content", c)) }
            msgs.put(JSONObject().put("role", "user").put("content", userText))
            val body = JSONObject().put("model", st.model).put("messages", msgs).put("temperature", 0.3)

            val conn = (URL(st.baseUrl.trimEnd('/') + "/chat/completions").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; connectTimeout = 10000; readTimeout = 25000; doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $apiKey")
            }
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream).bufferedReader().use { it.readText() }
            conn.disconnect()
            check(code in 200..299) { "http_$code" }
            val content = JSONObject(text).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
            val action = parseAction(content)
            history.add("user" to userText)
            history.add("assistant" to content)
            action
        }
    }

    companion object {
        fun parseAction(content: String): Action {
            val s = content.indexOf('{'); val e = content.lastIndexOf('}')
            if (s < 0 || e <= s) return Action.Chat(content.trim())
            return try {
                val o = JSONObject(content.substring(s, e + 1))
                val reply = o.optString("reply")
                when (o.optString("action")) {
                    "send_sms" -> Action.SendSms(o.optString("contact"), o.optString("text").ifBlank { null })
                    "call" -> Action.Call(o.optString("contact"))
                    "set_alarm" -> Action.SetAlarm(o.optInt("hour", -1), o.optInt("minute", 0))
                    "reminder" -> Action.Reminder(o.optString("text"))
                    "open_app" -> Action.OpenApp(o.optString("app"))
                    "time" -> Action.ShowTime
                    else -> Action.Chat(reply.ifBlank { content.trim() })
                }
            } catch (e: Exception) { Action.Chat(content.trim()) }
        }
    }
}
