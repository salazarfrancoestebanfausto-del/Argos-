package dev.tuyo.argos

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Consulta. Cuando no sabe algo y hay red lo busca, lo aprende y contesta.
 * Orden: diccionario para palabras, enciclopedia para conceptos, citas para frases.
 * Sin red no intenta nada.
 */
object Saber {

    private const val WIKI = "https://es.wikipedia.org/w/api.php"
    private const val DICC = "https://es.wiktionary.org/w/api.php"
    private const val CITAS = "https://es.wikiquote.org/w/api.php"

    fun hayRed(c: Context): Boolean = runCatching {
        val cm = c.getSystemService(ConnectivityManager::class.java) ?: return false
        val r = cm.activeNetwork ?: return false
        val cap = cm.getNetworkCapabilities(r) ?: return false
        cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)

    fun responde(c: Context, pregunta: String): String? {
        val limpio = pregunta.trim()
        if (limpio.isBlank()) return null

        val palabra = limpio.split(" ").size <= 2

        if (palabra) definicion(c, limpio)?.let { return it }
        articulo(c, limpio)?.let { return it }
        cita(c, limpio)?.let { return it }
        if (!palabra) definicion(c, limpio)?.let { return it }
        return null
    }

    private fun definicion(c: Context, palabra: String): String? {
        val u = DICC + "?action=query&format=json&prop=extracts&explaintext=1" +
            "&exintro=1&exchars=500&titles=" + URLEncoder.encode(palabra, "UTF-8")
        val t = trozo(u, "pages") ?: return null
        if (t.length < 40) return null
        Lengua.mete(c, t)
        return "«" + palabra + "»: " + t.take(220)
    }

    private fun articulo(c: Context, tema: String): String? {
        val u = WIKI + "?action=query&format=json&prop=extracts&exintro=1&explaintext=1" +
            "&exchars=700&generator=search&gsrsearch=" +
            URLEncoder.encode(tema, "UTF-8") + "&gsrlimit=1&gsrnamespace=0"
        val t = trozo(u, "pages") ?: return null
        if (t.length < 80) return null
        Lengua.mete(c, t)
        return t.split(". ").take(2).joinToString(". ").take(260)
    }

    private fun cita(c: Context, tema: String): String? {
        val u = CITAS + "?action=query&format=json&prop=extracts&explaintext=1" +
            "&exchars=400&generator=search&gsrsearch=" +
            URLEncoder.encode(tema, "UTF-8") + "&gsrlimit=1&gsrnamespace=0"
        val t = trozo(u, "pages") ?: return null
        if (t.length < 40) return null
        Lengua.mete(c, t)
        return t.split(". ").first().take(200)
    }

    private fun trozo(u: String, caja: String): String? {
        val json = Red.baja(u) ?: return null
        val paginas = JSONObject(json).optJSONObject("query")
            ?.optJSONObject(caja) ?: return null
        val claves = paginas.keys()
        if (!claves.hasNext()) return null
        val p = paginas.optJSONObject(claves.next()) ?: return null
        return p.optString("extract")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}