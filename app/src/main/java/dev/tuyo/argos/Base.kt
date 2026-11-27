package dev.tuyo.argos

import android.content.Context
import org.json.JSONObject
import java.io.File

data class Action(
    val type: String, val x: Int = 0, val y: Int = 0,
    val text: String = "", val pkg: String = ""
) {
    fun describe(): String {
        if (type == "tap") return "Pulsar (" + x + "," + y + ")"
        if (type == "swipe") return "Deslizar"
        if (type == "type") return "Escribir «" + text + "»"
        if (type == "back") return "Volver atrás"
        if (type == "open") return "Abrir «" + text + "»"
        if (type == "done") return "Terminar: " + text
        if (type == "ask") return "Preguntar: " + text
        return type
    }

    fun px(w: Int): Int = x.coerceIn(0, 1000) * w / 1000
    fun py(h: Int): Int = y.coerceIn(0, 1000) * h / 1000

    companion object {
        fun parse(raw: String): Action? {
            val i = raw.indexOf('{')
            val j = raw.lastIndexOf('}')
            if (i < 0 || j <= i) return null
            val trozo = raw.substring(i, j + 1)
            return runCatching {
                val o = JSONObject(trozo)
                Action(o.optString("action").trim(), o.optInt("x"), o.optInt("y"),
                    o.optString("text"), o.optString("pkg"))
            }.getOrNull()?.takeIf { it.type.isNotBlank() }
        }
    }
}

object Config {
    private const val F = "cfg"

    private fun ipLocal(): String = runCatching {
        java.net.NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<java.net.Inet4Address>()
            .first { it.hostAddress?.startsWith("192.168.") == true ||
                it.hostAddress?.startsWith("10.") == true }
            .hostAddress ?: "127.0.0.1"
    }.getOrDefault("127.0.0.1")

    fun url(c: Context): String {
        val manual = c.getSharedPreferences(F, 0).getString("url", "") ?: ""
        if (manual.isNotBlank()) return manual
        return "http://" + ipLocal() + ":8080/v1/chat/completions"
    }

    fun key(c: Context): String =
        c.getSharedPreferences(F, 0).getString("key", "local") ?: "local"

    fun modelo(c: Context): String =
        c.getSharedPreferences(F, 0).getString("modelo", "local") ?: "local"
}

object Rules {
    private fun f(c: Context) = File(c.filesDir, "reglas.txt")
    fun load(c: Context): String = f(c).takeIf { it.exists() }?.readText() ?: ""
    fun save(c: Context, t: String) { f(c).writeText(t) }
}
