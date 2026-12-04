package dev.tuyo.argos

import android.content.Context

/**
 * Fuentes de vocabulario. Dominio publico, Project Gutenberg.
 * Se rota una por dia para no cargar todo de golpe.
 */
object Fuentes {

    private val LISTA = listOf(
        "https://www.gutenberg.org/cache/epub/29506/pg29506.txt",
        "https://www.gutenberg.org/cache/epub/15532/pg15532.txt"
    )

    private const val HORAS = 20L * 3600L * 1000L

    /** La fuente de hoy, rotando por dia. */
    fun hoy(c: Context): String {
        val dia = (System.currentTimeMillis() / 86400000L) % LISTA.size
        return LISTA[dia.toInt()]
    }

    /** Toca nutrir si nunca se hizo o si paso mas de un dia. */
    fun toca(c: Context): Boolean {
        val u = c.getSharedPreferences("lengua", 0).getLong("ultima", 0L)
        return System.currentTimeMillis() - u > HORAS
    }

    fun hecho(c: Context) {
        c.getSharedPreferences("lengua", 0).edit()
            .putLong("ultima", System.currentTimeMillis()).apply()
    }

    fun cuantas(): Int = LISTA.size
}
