package dev.tuyo.argos

import android.content.Context
import android.content.Intent
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer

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
    fun url(c: Context): String = c.getSharedPreferences(F, 0)
        .getString("url", "http://127.0.0.1:8080/v1/chat/completions") ?: ""
    fun key(c: Context): String =
        c.getSharedPreferences(F, 0).getString("key", "local") ?: "local"
    fun modelo(c: Context): String =
        c.getSharedPreferences(F, 0).getString("modelo", "local") ?: "local"
    fun save(c: Context, u: String, k: String, m: String) {
        c.getSharedPreferences(F, 0).edit()
            .putString("url", u.trim()).putString("key", k.trim())
            .putString("modelo", m.trim()).apply()
    }
}

object Rules {
    private fun f(c: Context) = File(c.filesDir, "reglas.txt")
    fun load(c: Context): String = f(c).takeIf { it.exists() }?.readText() ?: ""
    fun save(c: Context, t: String) { f(c).writeText(t) }
}

object Memoria {
    private var h: android.database.sqlite.SQLiteOpenHelper? = null

    fun helper(c: Context): android.database.sqlite.SQLiteOpenHelper? {
        if (h != null) return h
        h = object : android.database.sqlite.SQLite
