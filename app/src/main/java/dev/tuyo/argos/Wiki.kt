package dev.tuyo.argos

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Cultura general desde Wikipedia en espanol (CC BY-SA 4.0).
 * Se pide por tema, rotando uno por dia, y se aprende el texto.
 */
object Wiki {

    private val TEMAS = listOf(
        "anime", "manga", "seiyuu", "cultura japonesa", "videojuegos",
        "programacion", "algoritmos", "inteligencia artificial", "matematicas",
        "ciencia", "fisica", "historia universal", "filosofia", "biologia",
        "literatura universal", "idiomas", "astronomia", "musica"
    )

    private const val BASE = "https://es.wikipedia.org/w/api.php"

    fun tema(c: Context): String {
        val dia = (System.currentTimeMillis() / 86400000L) % TEMAS.size
        return TEMAS[dia.toInt()]
    }

    /** Baja un lote del tema y lo aprende. Llamar desde un hilo. */
    fun nutrir(c: Context, avance: (String) -> Unit): Boolean {
        val t = tema(c)
        avance("buscando " + t)
        val texto = runCatching { lote(t) }.getOrNull() ?: return false
        if (texto.length < 20000) return false
        avance("leyendo")
        return Lengua.aprende(c, texto, avance)
    }

    private fun lote(tema: String): String {
        val u = BASE + "?action=query&format=json&prop=extracts&explaintext=1" +
            "&exchars=2500&exsectionformat=plain&generator=search" +
            "&gsrsearch=" + URLEncoder.encode(tema, "UTF-8") +
            "&gsrlimit=20&gsrnamespace=0"

        val cn = URL(u).openConnection() as HttpURLConnection
        cn.connectTimeout = 20000
        cn.readTimeout = 40000
        cn.setRequestProperty("User-Agent", "Argos/1 (app personal; contacto local)")
        val json = try {
            cn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            cn.disconnect()
        }

        val raiz = JSONObject(json).optJSONObject("query") ?: return ""
        val paginas = raiz.optJSONObject("pages") ?: return ""

        val sb = StringBuilder()
        val claves = paginas.keys()
        while (claves.hasNext()) {
            val p = paginas.optJSONObject(claves.next()) ?: continue
            var t = p.optString("extract")
            if (t.length < 400) continue
            t = t.replace(Regex("={2,}[^=\\n]+={2,}"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (t.isBlank()) continue
            sb.append(t).append("\n\n")
        }
        return sb.toString()
    }
}