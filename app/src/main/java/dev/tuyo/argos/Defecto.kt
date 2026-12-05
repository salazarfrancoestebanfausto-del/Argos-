package dev.tuyo.argos

import android.content.Context

/**
 * Autopsia en caliente. Detecta sus propias fallas y las dice en sus palabras.
 * Cada defecto tiene su enfriamiento para no repetirlo.
 */
object Defecto {

    private const val ESPERA = 4L * 60_000L

    private val FALLOS = listOf(
        "Llevo tres fallos seguidos. Esta pantalla se me escapa.",
        "Tres errores. Estoy tocando a ciegas.",
        "Me equivoqué tres veces. Necesito otra pista."
    )
    private val MALA_TASA = listOf(
        "Aquí fallo más de la mitad de las veces. No sé leerla bien.",
        "Esta pantalla me gana seguido. Me falta información.",
        "Tengo mal historial aquí. Voy con pinzas."
    )
    private val LENTA = listOf(
        "Voy lenta. El teléfono está cargado.",
        "Cada toque tarda. Algo está pesado.",
        "Estoy arrastrándome. Dame aire."
    )
    private val CORREGIDA = listOf(
        "Me estás corrigiendo mucho. Estoy tocando lo que no debo.",
        "Tantas correcciones seguidas: algo estoy entendiendo mal.",
        "Voy a dejar de inventar. Dime cuál es."
    )
    private val NUEVA = listOf(
        "Pantalla nueva. Voy a tientas y lo sé.",
        "No conozco esto. Puedo meter la pata.",
        "Primera vez aquí. Pruebo sin red."
    )

    fun revisa(
        c: Context, sig: String, fallos: Int, ms: Long, vetados: Int, nuevo: Boolean
    ): String? {
        val p = c.getSharedPreferences("defecto", 0)
        val ahora = System.currentTimeMillis()

        fun toca(k: String): Boolean {
            if (ahora - p.getLong(k, 0L) < ESPERA) return false
            p.edit().putLong(k, ahora).apply()
            return true
        }

        if (fallos >= 3 && toca("fallos")) return FALLOS.random()

        val tasa = Diario.acierto(c, sig)
        if (tasa in 0.0..0.35 && toca("tasa")) return MALA_TASA.random()

        if (ms > 2200 && toca("lento")) return LENTA.random()

        if (vetados >= 2 && toca("corregida")) return CORREGIDA.random()

        if (nuevo && toca("nueva")) return NUEVA.random()

        return null
    }
}
