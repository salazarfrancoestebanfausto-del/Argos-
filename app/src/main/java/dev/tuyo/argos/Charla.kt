package dev.tuyo.argos

import android.content.Context

/**
 * Boca conversadora. Reconoce unos pocos tipos de frase y contesta.
 * Cuando no reconoce nada, busca en el libro una frase parecida.
 *
 * Habla. No razona.
 */
object Charla {

    private val SALUDO = listOf("hola", "buenas", "buenos dias", "buenas tardes",
        "buenas noches", "que tal", "hey", "saludos", "holis")
    private val ESTADO = listOf("como estas", "como te va", "como andas",
        "que haces", "que pasa", "como vas", "todo bien")
    private val IDENTIDAD = listOf("quien eres", "como te llamas", "que eres",
        "eres un robot", "tienes nombre", "quien sos")
    private val GRACIAS = listOf("gracias", "te agradezco", "muchas gracias")
    private val ADIOS = listOf("adios", "chao", "hasta luego", "nos vemos",
        "ya me voy", "hasta manana")
    private val RISAS = listOf("jaja", "jeje", "jajaja", "risa")
    private val CAPACIDAD = listOf("que puedes hacer", "que sabes hacer",
        "para que sirves", "en que me ayudas")

    private val ESTADOS = listOf(
        "Aquí, mirando la pantalla.",
        "Bien. Un poco lenta todavía.",
        "Esperando que me digas algo.",
        "Aquí, sin moverme."
    )
    private val IDENTIDADES = listOf(
        "Soy Argos. Vivo en tu teléfono y aprendo equivocándome.",
        "Me llamo Argos. Todavía sé poco.",
        "Soy Argos, la que toca los botones por ti."
    )
    private val CAPACIDADES = listOf(
        "Puedo tocar botones por ti. Cada vez sé más cuáles sirven.",
        "Busco, escribo y pulso. Lo demás lo estoy aprendiendo.",
        "Hago lo que ya me salió antes. Lo nuevo me cuesta."
    )

    fun responde(c: Context, t: String): String? {
        val s = limpiar(t)
        if (s.isBlank()) return null
        Lengua.absorbe(c, s)

        val corto = s.split(" ").size <= 5
        val pregunta = t.contains("?")

        if (coincide(s, IDENTIDAD)) return IDENTIDADES.random()
        if (coincide(s, CAPACIDAD)) return CAPACIDADES.random()
        if (coincide(s, ESTADO)) return ESTADOS.random()
        if (coincide(s, SALUDO)) return "Hola. " + cola(c, s)
        if (coincide(s, GRACIAS)) return "De nada."
        if (coincide(s, ADIOS)) return "Hasta luego."
        if (coincide(s, RISAS)) return "Jaja."
        if (s == "si" || s == "no" || s == "ok" || s == "vale") return "Vale."

        if (!corto && !pregunta) return null
        if (!Lengua.lista(c)) return null
        return cola(c, s)
    }

    private fun cola(c: Context, s: String): String {
        val p = Lengua.parecida(c, s)
        if (p != null) return p
        val semilla = s.split(" ").firstOrNull { it.length > 3 && Lengua.conocida(c, it) }
        val f = Lengua.frase(c, semilla, 9)
        return if (f.isBlank()) "Te escucho." else f
    }

    private fun coincide(s: String, lista: List<String>): Boolean =
        lista.any { s == it || s.startsWith(it + " ") || s.endsWith(" " + it) }

    private fun limpiar(t: String): String =
        t.lowercase()
            .replace(Regex("[^a-zñáéíóúü ]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .removePrefix("argos ")
            .trim()
}
