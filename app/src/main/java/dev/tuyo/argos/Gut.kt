package dev.tuyo.argos

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Libros enteros de dominio publico, via Gutendex.
 *
 * Texto largo de verdad, para que Lengua tenga de donde sacar. Corta la
 * cabecera y el pie de Gutenberg y se queda con el cuerpo.
 */
object Gut {

    private const val BUSCA = "https://gutendex.com/books"
    private const val TOPE = 120_000

    private val TEMAS = listOf(
        "quijote", "lorca", "becquer", "galdos", "clarin", "valera",
        "poesia espanola", "cuentos", "teatro", "fabula", "refranes"
    )

    fun temas(): List<String> = TEMAS

    /** Busca, baja y aprende. Devuelve cuantas letras absorbio, o 0. */
    fun aprende(c: Context, tema: String): Int {
        val t = tema.trim()
        if (t.length < 3) return 0
        if (!Saber.hayRed(c)) return 0
        val texto = baja(t)
        if (texto.length < 3000) return 0
        Lengua.mete(c, texto)
        return texto.length
    }

    /** Toma un tema al azar y aprende sola. Devuelve el tema, o nulo. */
    fun solo(c: Context): String? {
        val tema = TEMAS.random()
        return if (aprende(c, tema) > 0) tema else null
    }

    private fun baja(tema: String): String = runCatching {
        val u = BUSCA + "?search=" + URLEncoder.encode(tema, "UTF-8") + "&languages=es"
        val cn = URL(u).openConnection() as HttpURLConnection
        cn.connectTimeout = 12000
        cn.readTimeout = 20000
        cn.setRequestProperty("User-Agent", "Argos/1.0")
        val js = cn.inputStream.bufferedReader().use { it.readText() }
        cn.disconnect()

        val res = JSONObject(js).optJSONArray("results") ?: return ""
        var enlace: String? = null
        for (i in 0 until minOf(res.length(), 5)) {
            val f = res.optJSONObject(i)?.optJSONObject("formats") ?: continue
            val k = f.keys()
            while (k.hasNext()) {
                val clave = k.next()
                if (clave.startsWith("text/plain")) {
                    enlace = f.optString(clave)
                    break
                }
            }
            if (enlace != null) break
        }
        val e = enlace ?: return ""

        val cd = URL(e).openConnection() as HttpURLConnection
        cd.connectTimeout = 12000
        cd.readTimeout = 25000
        cd.setRequestProperty("User-Agent", "Argos/1.0")
        val br = cd.inputStream.bufferedReader()
        val sb = StringBuilder()
        val buf = CharArray(4096)
        while (sb.length < TOPE) {
            val n = br.read(buf)
            if (n <= 0) break
            sb.append(buf, 0, n)
        }
        br.close()
        cd.disconnect()
        recorta(sb.toString())
    }.getOrDefault("")

    private fun recorta(t: String): String {
        var x = t
        val a = x.indexOf("*** START OF")
        if (a >= 0) x = x.substring((x.indexOf('\n', a).coerceAtLeast(a)) + 1)
        val b = x.indexOf("*** END OF")
        if (b > 0) x = x.substring(0, b)
        return x.replace(Regex("\\s+"), " ").trim()
    }
}