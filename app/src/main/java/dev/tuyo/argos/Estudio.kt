package dev.tuyo.argos

import android.content.Context
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Estudio propio. Estudia sola, elige por campos, lleva cuenta de lo leido
 * y deja escrito lo que aprendio hoy.
 *
 * El cupo diario existe para que no se coma los datos ni la bateria.
 */
object Estudio {

    private const val PREFS = "estudio"
    private const val TOPE_DIA = 6

    private val CAMPOS = listOf(
        "programacion kotlin", "inteligencia artificial", "aritmetica",
        "psicologia", "historia de la humanidad", "telefonos moviles",
        "computadoras", "automoviles", "construccion de casas",
        "electricidad", "redes", "bases de datos"
    )

    private fun p(c: Context) = c.getSharedPreferences(PREFS, 0)

    private fun hoy(): String = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

    fun cupo(c: Context): Int {
        val q = p(c)
        if (q.getString("dia", "") != hoy()) return TOPE_DIA
        return (TOPE_DIA - q.getInt("n", 0)).coerceAtLeast(0)
    }

    private fun gasta(c: Context) {
        val q = p(c)
        val n = if (q.getString("dia", "") == hoy()) q.getInt("n", 0) + 1 else 1
        q.edit().putString("dia", hoy()).putInt("n", n).apply()
    }

    fun leido(c: Context, tema: String): Boolean =
        p(c).getStringSet("leido", emptySet())?.contains(tema.lowercase()) == true

    private fun apunta(c: Context, tema: String) {
        val s = HashSet(p(c).getStringSet("leido", emptySet()) ?: emptySet<String>())
        s.add(tema.lowercase())
        p(c).edit().putStringSet("leido", s).apply()
    }

    private fun apuntaHoy(c: Context, tema: String) {
        val q = p(c)
        val l = if (q.getString("hoyDia", "") == hoy())
            (q.getString("hoy", "") ?: "").split("|").filter { it.isNotBlank() }.toMutableList()
        else mutableListOf()
        l.add(tema)
        q.edit().putString("hoyDia", hoy()).putString("hoy", l.joinToString("|")).apply()
    }

    /** Lo que aprendio hoy, en una frase. */
    fun hoy(c: Context): String {
        val q = p(c)
        if (q.getString("hoyDia", "") != hoy()) return "Hoy todavía no he estudiado nada."
        val l = (q.getString("hoy", "") ?: "").split("|").filter { it.isNotBlank() }
        if (l.isEmpty()) return "Hoy todavía no he estudiado nada."
        return "Hoy aprendí de " + l.joinToString(", ") + "."
    }

    /** Lee sola un tema nuevo, si le queda cupo. Devuelve el tema, o nulo. */
    fun solo(c: Context): String? {
        if (cupo(c) <= 0) return null
        val todos = (CAMPOS + Libros.temas() + Gut.temas()).filter { !leido(c, it) }
        if (todos.isEmpty()) return null
        val tema = todos.random()
        val n = if (tema in Gut.temas()) Gut.aprende(c, tema) else Libros.aprende(c, tema)
        if (n == 0) return null
        apunta(c, tema)
        apuntaHoy(c, tema)
        gasta(c)
        return tema
    }

    /** Varios temas seguidos. Devuelve cuantos salieron. */
    fun sesion(c: Context): Int {
        var n = 0
        var vueltas = 0
        while (cupo(c) > 0 && vueltas < 8) {
            vueltas++
            if (solo(c) == null) break
            n++
        }
        return n
    }

    /** Una vez al dia, sin que se lo pidan. */
    fun siToca(c: Context) {
        val q = p(c)
        if (q.getString("ultimo", "") == hoy()) return
        if (cupo(c) <= 0) return
        q.edit().putString("ultimo", hoy()).apply()
        Thread {
            val n = sesion(c)
            if (n > 0) Decir.say(c, hoy(c))
        }.start()
    }

    /** Lo que tenga sobre un tema. Nulo si no sabe nada. */
    fun de(c: Context, tema: String): String? {
        val w = tema.lowercase().trim().split(" ").firstOrNull { it.length > 3 } ?: return null
        if (!Lengua.conocida(c, w)) return null
        val a = Lengua.frase(c, w, 12)
        if (a.isBlank()) return null
        return "De eso tengo: " + a.take(220)
    }

    /** Traduce al espanol. Nulo si no hay red o falla. */
    fun traduce(c: Context, texto: String): String? {
        if (texto.isBlank() || !Saber.hayRed(c)) return null
        return runCatching {
            val u = "https://translate.googleapis.com/translate_a/single?client=gtx" +
                "&sl=auto&tl=es&dt=t&q=" + URLEncoder.encode(texto.take(600), "UTF-8")
            val cn = URL(u).openConnection() as HttpURLConnection
            cn.connectTimeout = 12000
            cn.readTimeout = 12000
            cn.setRequestProperty("User-Agent", "Argos/1.0")
            val js = cn.inputStream.bufferedReader().use { it.readText() }
            cn.disconnect()
            val trozos = JSONArray(js).getJSONArray(0)
            val sb = StringBuilder()
            for (i in 0 until trozos.length()) {
                sb.append(trozos.getJSONArray(i).optString(0))
            }
            sb.toString().trim().ifBlank { null }
        }.getOrNull()
    }
}