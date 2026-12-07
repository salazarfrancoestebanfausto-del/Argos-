package dev.tuyo.argos

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Escuela. Estudia sola por campos y deja constancia de lo aprendido hoy.
 *
 * Todo vive aqui: los campos, el cupo, el registro y la frase del dia.
 * Hacia fuera solo expone `orden` y `siToca`.
 */
object Escuela {

    private const val PREFS = "escuela"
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

    /** Anota algo aprendido fuera de la escuela. */
    fun aprendi(c: Context, tema: String) {
        val t = tema.trim()
        if (t.isBlank()) return
        apuntaHoy(c, t)
        apunta(c, t)
    }

    /** Lo que aprendio hoy, en una frase. */
    fun hoy(c: Context): String {
        val q = p(c)
        if (q.getString("hoyDia", "") != hoy()) return "Hoy todavía no he estudiado nada."
        val l = (q.getString("hoy", "") ?: "").split("|").filter { it.isNotBlank() }
        if (l.isEmpty()) return "Hoy todavía no he estudiado nada."
        return "Hoy aprendí de " + l.joinToString(", ") + "."
    }

    /** Un tema nuevo, si le queda cupo. Devuelve el tema, o nulo. */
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

    /** Ordenes de estudio. Devuelve la frase, o nulo. */
    fun orden(c: Context, w: String): String? {
        if (w == "estudia" || w == "estudia algo") {
            Thread {
                val n = sesion(c)
                Decir.say(c, if (n == 0) "Hoy ya estudié bastante." else hoy(c))
            }.start()
            return "Me pongo a estudiar."
        }
        if (w == "que aprendiste hoy" || w == "que aprendiste") return hoy(c)
        return null
    }
}