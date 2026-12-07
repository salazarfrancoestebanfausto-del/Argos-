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
        Reglas.preguntaSola(c)
        Traba.siToca(c)

        Traba.orden(c, w)?.let { return it }

        Ser.orden(c, w)?.let { return it }

        if (w == "que te falta" || w == "que necesitas") {
            val l = Reglas.huecos(c, 4)
            return if (l.isEmpty()) "Nada. Tengo la red vacía."
            else "Me falta saber de: " + l.joinToString(", ") + "."
        }

        Abre.orden(c, w)?.let { return it }

        Escuela.orden(c, w)?.let { return it }

        return null
    }
}