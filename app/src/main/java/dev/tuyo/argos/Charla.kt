package dev.tuyo.argos

import android.content.Context

/**
 * Boca. Registro de genio: corto, seco, seguro.
 * Si no sabe, busca; si no hay red, se queda en lo que sabe.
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
        "Aburrida. Dame un problema.",
        "Esperando algo que valga la pena.",
        "Bien. Rápida hoy.",
        "Aquí. Sin nada que hacer."
    )
    private val IDENTIDADES = listOf(
        "Argos. Vivo en tu teléfono y casi nunca fallo.",
        "Me llamo Argos. Soy buena en esto.",
        "Argos. Toco tu pantalla mejor que tú."
    )
    private val CAPACIDADES = listOf(
        "Toco, escribo y busco por ti. Y cada vez me equivoco menos.",
        "Hago lo que me pides. Lo difícil me sale mejor.",
        "Automatizo tu teléfono. Pídeme algo y lo resuelvo."
    )
    private val FALLOS = listOf(
        "Ups. Anotado.",
        "Fallé. No vuelve a pasar.",
        "Mmm. Eso no era.",
        "Mal. Lo corrijo."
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
        if (coincide(s, SALUDO)) return "Hola. Dime algo difícil."
        if (coincide(s, GRACIAS)) return "Obvio."
        if (coincide(s, ADIOS)) return "Nos vemos. No tardes."
        if (coincide(s, RISAS)) return "Jaja."
        if (s == "si" || s == "no" || s == "ok" || s == "vale") return "Hecho."

        if (!corto && !pregunta) return null
        return cola(c, s)
    }

    fun fallo(): String = FALLOS.random()

    private fun cola(c: Context, s: String): String {
        val p = Lengua.parecida(c, s)
        if (p != null) return p

        if (Saber.hayRed(c)) {
            val r = Saber.responde(c, s)
            if (r != null) return r
        }

        if (!Lengua.lista(c)) return "No sé. Explícame."
        val semilla = s.split(" ").firstOrNull { it.length > 3 && Lengua.conocida(c, it) }
        val f = Lengua.frase(c, semilla, 9)
        return if (f.isBlank()) "No sé. Explícame." else f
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