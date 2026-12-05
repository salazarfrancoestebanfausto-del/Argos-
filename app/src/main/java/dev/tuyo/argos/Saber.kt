package dev.tuyo.argos

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Consulta. Cuando no sabe algo y hay red, lo busca en Wikipedia,
 * lo aprende y contesta. Sin red no intenta nada.
 */
object Saber {

    private const val BASE = "https://es.wikipedia.org/w/api.php"

    fun hayRed(c: Context): Boolean = runCatching {
        val cm = c.getSystemService(ConnectivityManager::class.java) ?: return false
        val r = cm.activeNetwork ?: return false
        val cap = cm.getNetworkCapabilities(r) ?: return false
        cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)

    fun responde(c: Context, pregunta: String): String? = runCatching {
        val u = BASE + "?action=query&format=json&prop=extracts&exintro=1&explaintext=1" +
            "&exchars=600&generator=search&gsrsearch=" +
            URLEncoder.encode(pregunta, "UTF-8") + "&gsrlimit=1&gsrnamespace=0"

        val cn = URL(u).openConnection() as HttpURLConnection
        cn.connectTimeout = 12000
        cn.readTimeout = 15000
        cn.setRequestProperty("User-Agent", "Argos/1 (app personal)")
        val json = try {
            cn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            cn.disconnect()
        }

        val paginas = JSONObject(json).optJSONObject("query")
            ?.optJSONObject("pages") ?: return null
        val claves = paginas.keys()
        if (!claves.hasNext()) return null
        val p = paginas.optJSONObject(claves.next()) ?: return null
        var t = p.optString("extract").trim()
        if (t.length < 80) return null
        t = t.replace(Regex("\\s+"), " ").trim()

        Lengua.mete(c, t)
        t.split(". ").take(2).joinToString(". ").take(260)
    }.getOrNull()
}
