package dev.tuyo.argos

import android.content.Context

/**
 * Salida del bucle. Antes de preguntar, investiga: lo que ya le explicaste,
 * lo que puede deducir, la enciclopedia, el modelo y la web. Solo si no hay
 * nada pregunta.
 *
 * La pregunta se limpia antes de buscarla y todo lo que encuentra se
 * absorbe y se apunta en el dia.
 */
object Expli {

    private val PIDE = listOf(
        "Eso no lo tengo. ¿Me lo explicas?",
        "Lo busque y no salio. Explícamelo tú.",
        "Otra vez con esto. Dime tú y lo guardo.",
        "Me rindo con eso. Lo dejo anotado para después."
    )
    private val GRACIAS = listOf(
        "Ya. Lo guardo.",
        "Ahora sí. Anotado.",
        "Con eso me queda.",
        "Entendido. No lo vuelvo a preguntar."
    )

    /** Contesta sin molestar. Null si no hay nada. */
    fun busca(c: Context, frase: String): String? {
        val q = limpia(frase)
        if (q.length < 3) return null
        val t = Tema.terminoDe(q)
        if (t.isBlank()) return null

        Tema.sabe(c, t)?.let { return "Me lo explicaste: " + recorta(it) }

        Reglas.responde(c, frase)?.let { return it }

        if (!Saber.hayRed(c)) return null

        var r = Saber.responde(c, q)
        if (r == null && t != q) r = Saber.responde(c, t)
        if (r == null) r = Modelo.responde(c, q, null)
        if (r == null) r = Busca.texto(c, q)
        if (r == null) return null

        Escuela.aprendi(c, t)
        Tema.guarda(c, t, r)
        return r
    }

    /** Pregunta, ya sin nada que investigar. */
    fun pide(c: Context, frase: String): String {
        val t = Tema.terminoDe(limpia(frase))
        val n = Tema.veces(c, t)
        Tema.marca(c, t)
        return PIDE[n.coerceAtMost(PIDE.size - 1)]
    }

    /** Recibe tu explicacion del tema abierto, la aprende y la guarda. */
    fun recibe(c: Context, texto: String): String? {
        val t = Tema.pendiente(c) ?: return null
        if (texto.split(" ").size < 3) return null
        Lengua.absorbe(c, texto)
        Lengua.mete(c, texto)
        Reglas.aprende(c, texto)
        Tema.guarda(c, t, texto)
        Tema.limpia(c)
        return GRACIAS.random()
    }

    private fun limpia(t: String): String {
        var s = t.lowercase()
            .replace(Regex("[¿?¡!.,]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        for (p in listOf("dime ", "decime ", "explicame ", "cuentame ", "hablame de ",
            "que sabes de ", "sabes de ", "que es ", "que son ", "que significa ",
            "quien es ", "quien fue ", "sobre ")) {
            if (s.startsWith(p)) {
                s = s.substring(p.length).trim()
                break
            }
        }
        return s
    }

    private fun recorta(t: String): String =
        t.split(". ").first().take(160)
}