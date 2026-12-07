package dev.tuyo.argos

import android.content.Context

/**
 * Amigdala. La alarma.
 *
 * Cuando algo falla no se queda quieta: mira por que fallo, lo apunta y
 * devuelve el remedio. Si los golpes se acumulan, corta la tarea en vez
 * de insistir a ciegas.
 */
object Amigdala {

    const val NADA = 0
    const val ATRAS = 1
    const val ESPERA = 2
    const val OTRO = 3
    const val INVESTIGA = 4
    const val PARA = 5

    private const val PREFS = "amigdala"
    private const val TOPE = 4

    private fun p(c: Context) = c.getSharedPreferences(PREFS, 0)

    fun despeja(c: Context) { p(c).edit().putInt("golpes", 0).apply() }

    fun golpes(c: Context): Int = p(c).getInt("golpes", 0)

    /** Clasifica el fallo. */
    fun causa(hubo: Boolean, cands: Int, igual: Boolean, appCambio: Boolean): String = when {
        hubo -> "sirvio"
        appCambio -> "cambio de app"
        cands == 0 -> "sin botones"
        igual -> "pantalla quieta"
        else -> "sin efecto"
    }

    /** Apunta el golpe y dice que hacer. */
    fun fallo(c: Context, causa: String): Int {
        val q = p(c)
        val n = q.getInt("golpes", 0) + 1
        q.edit()
            .putInt("golpes", n)
            .putInt("c|" + causa, q.getInt("c|" + causa, 0) + 1)
            .apply()
        if (n >= TOPE) return PARA
        return when (causa) {
            "sin botones" -> INVESTIGA
            "pantalla quieta" -> ESPERA
            "cambio de app" -> ATRAS
            "sin efecto" -> if (n % 2 == 0) OTRO else ESPERA
            else -> OTRO
        }
    }

    /** Lo que mas le hace fallar, para el informe. */
    fun peor(c: Context): String? {
        var mejor: String? = null
        var max = 0
        for ((k, v) in p(c).all) {
            if (!k.startsWith("c|")) continue
            val n = (v as? Int) ?: continue
            if (n > max) {
                max = n
                mejor = k.removePrefix("c|")
            }
        }
        return if (max < 2) null else mejor
    }

    fun limpia(c: Context) { p(c).edit().clear().apply() }

    /** Frase honesta segun el golpe. */
    fun dice(causa: String): String = when (causa) {
        "sin botones" -> "Aquí no veo botones. Miro."
        "pantalla quieta" -> "No se movió. Pruebo otra cosa."
        "cambio de app" -> "Me fui a otra app. Vuelvo."
        else -> "Eso no hizo nada. Cambio."
    }
}
