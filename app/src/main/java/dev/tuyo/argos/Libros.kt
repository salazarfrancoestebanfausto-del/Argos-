package dev.tuyo.argos

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Libros de Google. Trae texto abierto para que Lengua lo absorba.
 *
 * Sin clave y sin registro: es material de lectura, no un cerebro.
 * Solo devuelve numeros y temas; lo que aprende queda en la base de Lengua.
 */
object Libros {

    private const val BASE = "https://www.googleapis.com/books/v1/volumes"

    private val TEMAS = listOf(
        "historia del peru", "cocina peruana", "filosofia", "astronomia",
        "biologia", "geografia", "poesia", "novela peruana", "matematica",
        "musica", "anatomia", "economia", "derecho", "literatura"
    )

    /** Aprende de un tema concreto. Devuelve cuantas letras absorbio, o 0. */
    fun aprende(c: Context, tema: String): Int {
        val t = tema.trim()
        if (t.length < 3) return 0
        if (!Saber.hayRed(c)) return 0

        val texto = runCatching {
            val u = BASE + "?q=" + URLEncoder.encode(t, "UTF-8") +
                "&langRestrict=es&maxResults=5&printType=books" +
                "&fields=items(volumeInfo(description))"

            val cn = URL(u).openConnection() as HttpURLConnection
            cn.connectTimeout = 12000
            cn.readTimeout = 12000
            cn.setRequestProperty("User-Agent", "Argos/1.0")
            val cuerpo = cn.inputStream.bufferedReader().use { it.readText() }
            cn.disconnect()

            val items = JSONObject(cuerpo).optJSONArray("items") ?: return 0
            val sb = StringBuilder()
            for (i in 0 until minOf(items.length(), 5)) {
                val d = items.optJSONObject(i)
                    ?.optJSONObject("volumeInfo")
                    ?.optString("description")
                    .orEmpty()
                if (d.length > 120) {
                    sb.append(d.replace(Regex("\\s+"), " ").take(1400)).append(' ')
                }
            }
            sb.toString().trim()
        }.getOrDefault("")

        if (texto.length < 200) return 0
        Lengua.mete(c, texto)
        return texto.length
    }

    /** Toma un tema al azar y aprende sola. Devuelve el tema, o nulo. */
    fun solo(c: Context): String? {
        val tema = TEMAS.random()
        return if (aprende(c, tema) > 0) tema else null
    }

    fun temas(): List<String> = TEMAS
}
