package dev.tuyo.argos

import android.content.Context

/**
 * Lo que se le atraveso. Guarda el tema pendiente, cuantas veces fallo con el
 * y las explicaciones que le diste, para no preguntar lo mismo en circulo.
 *
 * Nada de esto la hace entender: solo evita que repita.
 */
object Tema {

    private const val PREFS = "tema"
    private const val VENCE = 5 * 60 * 1000L
    private const val TOPE = 400

    private fun p(c: Context) = c.getSharedPreferences(PREFS, 0)

    /** Apunta el tema y suma un fallo. */
    fun marca(c: Context, termino: String) {
        val t = limpia(termino).take(60)
        if (t.isBlank()) return
        val n = veces(c, t) + 1
        p(c).edit()
            .putString("pend", t)
            .putLong("pendTs", System.currentTimeMillis())
            .putInt("v|" + t, n)
            .apply()
    }

    /** El tema que quedo abierto, si no vencio. */
    fun pendiente(c: Context): String? {
        val t = p(c).getString("pend", null) ?: return null
        val ts = p(c).getLong("pendTs", 0L)
        if (System.currentTimeMillis() - ts > VENCE) {
            limpia(c)
            return null
        }
        return t
    }

    fun limpia(c: Context) {
        p(c).edit().remove("pend").remove("pendTs").apply()
    }

    /** Cuantas veces fallo ya con ese tema. */
    fun veces(c: Context, termino: String): Int =
        p(c).getInt("v|" + limpia(termino), 0)

    /** Guarda lo que te explico, para devolverselo si vuelve. */
    fun guarda(c: Context, termino: String, explicacion: String) {
        val t = limpia(termino).take(60)
        if (t.isBlank()) return
        p(c).edit().putString("e|" + t, explicacion.take(TOPE)).apply()
    }

    fun sabe(c: Context, termino: String): String? =
        p(c).getString("e|" + limpia(termino), null)

    /** La palabra mas larga de la frase, que es lo que se le atraganto. */
    fun terminoDe(frase: String): String {
        val l = limpia(frase).split(" ").filter { it.length > 3 }
        return l.maxByOrNull { it.length } ?: limpia(frase)
    }

    fun olvidar(c: Context) {
        p(c).edit().clear().apply()
    }

    private fun limpia(t: String): String =
        t.lowercase()
            .replace(Regex("[^a-zñáéíóúü ]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}
