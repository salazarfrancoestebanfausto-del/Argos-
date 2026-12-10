package dev.tuyo.argos

import android.content.Context

/**
 * Reparte entre la heuristica y el modelo.
 *
 * El modelo solo entra en pantallas nuevas. Lo que elige queda reforzado en
 * Valor por el propio bucle, asi que la proxima vez ya no se pregunta.
 * Si falla tres veces en la misma pantalla, se vuelve a preguntar.
 */
object Decision {

    private const val VETO = 3
    private val fallos = HashMap<String, Int>()

    fun elige(
        c: Context, ctx: String, cands: List<Eleccion.Cand>, orden: String,
        fg: String?, nuevo: Boolean, erratica: Boolean, vetados: Set<String>
    ): Eleccion.Cand? {
        if (cands.isEmpty()) return null
        if (cands.size == 1) return cands[0]

        val heur = { Eleccion.elige(c, ctx, cands, orden, fg, nuevo, erratica, vetados) }

        val n = fallos[ctx] ?: 0
        if (!nuevo && n < VETO) return heur()
        if (!Mente.encendido(c)) return heur()

        val i = Mente.elige(c, orden, cands)
        if (i == null) {
            fallos[ctx] = n + 1
            return heur()
        }
        fallos.remove(ctx)
        return cands[i]
    }

    fun castiga(ctx: String) {
        fallos[ctx] = (fallos[ctx] ?: 0) + 1
    }

    fun limpia() {
        fallos.clear()
    }
}
