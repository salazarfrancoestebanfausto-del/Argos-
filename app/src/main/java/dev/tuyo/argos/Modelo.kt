package dev.tuyo.argos

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Modelo. Una boca de verdad, sin clave ni registro.
 *
 * Se presenta como navegador para que el servicio no la rechace. Si el
 * primero falla, prueba otro. Con el interruptor apagado no hace nada.
 */
object Modelo {

    private const val BASE = "https://text.pollinations.ai/"
    private const val UA =
        "Mozilla/5.0 (Linux; Android 15; Infinix X6728) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    private val MODELOS = listOf("openai", "mistral")

    fun encendido(c: Context): Boolean =
        c.getSharedPreferences("ser", 0).getBoolean("ia", true)

    fun responde(c: Context, pregunta: String, contexto: String?): String? {
        if (!encendido(c)) return null
        if (pregunta.isBlank() || !Saber.hayRed(c)) return null

        val p = "Responde en español, en dos frases cortas y sin adornos. " +
            (if (!contexto.isNullOrBlank()) "Usa esto: $contexto " else "") +
            "Pregunta: $pregunta"

        for (m in MODELOS) {
            val r = pide(p, m)
            if (r != null) return r
        }
        return null
    }

    private fun pide(p: String, m: String): String? = runCatching {
        val u = BASE + URLEncoder.encode(p, "UTF-8") + "?model=" + m
        val cn = URL(u).openConnection() as HttpURLConnection
        cn.connectTimeout = 12000
        cn.readTimeout = 20000
        cn.setRequestProperty("User-Agent", UA)
        cn.setRequestProperty("Accept", "text/plain")
        val t = cn.inputStream.bufferedReader().use { it.readText() }.trim()
        cn.disconnect()
        if (t.length < 10 || t.startsWith("<")) null
        else t.replace(Regex("\\s+"), " ").take(500)
    }.getOrNull()
}