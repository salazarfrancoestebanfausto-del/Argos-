package dev.tuyo.argos

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Busqueda abierta, sin clave ni registro. DuckDuckGo primero, Google de
 * respaldo. Devuelve texto plano recortado, no enlaces.
 */
object Busca {

    private const val UA = "Mozilla/5.0 (Linux; Android 15) Argos/1.0"

    fun texto(c: Context, q: String): String? {
        if (q.isBlank() || !Saber.hayRed(c)) return null
        val e = URLEncoder.encode(q, "UTF-8")
        return ddg(e) ?: google(e)
    }

    private fun ddg(e: String): String? = baja(
        "https://html.duckduckgo.com/html/?q=" + e
    ) { html ->
        Regex("result__snippet[^>]*>(.*?)</a>", RegexOption.DOT_MATCHES_ALL)
            .findAll(html).map { limpia(it.groupValues[1]) }
            .filter { it.length > 60 }.take(4).joinToString(" ").take(900).ifBlank { null }
    }

    private fun google(e: String): String? = baja(
        "https://www.google.com/search?hl=es&num=5&q=" + e
    ) { html ->
        Regex("<span[^>]*>([^<]{80,400})</span>")
            .findAll(html).map { limpia(it.groupValues[1]) }
            .filter { !it.startsWith("http") }.take(4).joinToString(" ").take(900).ifBlank { null }
    }

    private fun baja(u: String, saca: (String) -> String?): String? = runCatching {
        val cn = URL(u).openConnection() as HttpURLConnection
        cn.connectTimeout = 12000
        cn.readTimeout = 15000
        cn.setRequestProperty("User-Agent", UA)
        cn.setRequestProperty("Accept-Language", "es")
        val html = cn.inputStream.bufferedReader().use { it.readText() }
        cn.disconnect()
        saca(html)
    }.getOrNull()

    private fun limpia(t: String): String =
        t.replace(Regex("<[^>]+>"), " ")
            .replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'")
            .replace("&nbsp;", " ").replace("&aacute;", "á").replace("&eacute;", "é")
            .replace("&iacute;", "í").replace("&oacute;", "ó").replace("&uacute;", "ú")
            .replace("&ntilde;", "ñ")
            .replace(Regex("\\s+"), " ").trim()
}
