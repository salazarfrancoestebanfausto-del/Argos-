package dev.tuyo.argos

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Limite. Tope diario de acciones que hace sin que se lo pidan.
 * Sin tope, en una semana la apagas.
 */
object Limite {

    private const val F = "limite"
    private const val TOPE = 8
    private val dia = SimpleDateFormat("yyyyMMdd", Locale.US)

    private fun hoy(): String = dia.format(Date())

    fun tope(c: Context): Int =
        c.getSharedPreferences(F, 0).getInt("tope", TOPE)

    fun fijar(c: Context, n: Int) {
        c.getSharedPreferences(F, 0).edit().putInt("tope", n.coerceIn(0, 50)).apply()
    }

    fun hechas(c: Context): Int {
        val p = c.getSharedPreferences(F, 0)
        if (p.getString("dia", "") != hoy()) {
            p.edit().putString("dia", hoy()).putInt("n", 0).apply()
            return 0
        }
        return p.getInt("n", 0)
    }

    fun puede(c: Context): Boolean = hechas(c) < tope(c)

    fun anota(c: Context) {
        val p = c.getSharedPreferences(F, 0)
        val n = hechas(c) + 1
        p.edit().putString("dia", hoy()).putInt("n", n).apply()
    }

    fun queda(c: Context): Int = (tope(c) - hechas(c)).coerceAtLeast(0)
}
