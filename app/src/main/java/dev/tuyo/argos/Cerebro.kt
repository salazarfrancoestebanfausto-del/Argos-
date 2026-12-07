package dev.tuyo.argos

import android.content.Context

/**
 * Cerebro. Reparte lo que se le dice a los modulos.
 *
 * Cada orden nueva se anade aqui y en su propio archivo. Los archivos
 * que ya funcionan no se tocan. Devuelve la frase a decir, o nulo si no
 * es asunto suyo.
 */
object Cerebro {

    fun atiende(c: Context, t: String): String? {
        val s = t.lowercase().trim()
        if (s.isBlank()) return null
        val w = s.replace("á", "a").replace("é", "e").replace("í", "i")
            .replace("ó", "o").replace("ú", "u")

        Escuela.siToca(c)
        Noche.engancha(c)

        Abre.orden(c, w)?.let { return it }

        Escuela.orden(c, w)?.let { return it }

        return null
    }
}