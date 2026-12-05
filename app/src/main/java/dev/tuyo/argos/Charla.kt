package dev.tuyo.argos

import android.content.Context

/**
 * Boca. Registro de genio: corto, seco, seguro. Vive en el telefono.
 * Si no sabe, busca en la red. Si no hay, pregunta una vez y guarda.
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
    private val CASA = listOf("donde vives", "donde estas", "de donde eres",
        "que es este lugar")
    private val ELOGIOS = listOf("bien hecha", "bien hecho", "que buena eres",
        "eres buena", "muy bien", "buen trabajo", "lo hiciste bien")
    private val PREGUNTAS = listOf("que es", "que son", "quien es", "quien fue",
        "como se", "como funciona", "cuando", "donde queda", "por que",
        "cuanto", "que significa", "que sabes de", "hablame de")
    private val ORDENES = listOf("abre", "busca", "apunta", "navega", "presupuesto",
        "duerme", "despierta", "cállate", "habla", "pon", "escribe", "olvida")

    private val ESTADOS = listOf(
        "Aburrida. Dame un problema.",
        "Esperando algo que valga la pena.",
        "Bien. Rápida hoy.",
        "Aquí. En casa, sin nada que hacer."
    )
    private val IDENTIDADES = listOf(
        "Argos. Vivo aquí, en tu teléfono. Esto es mi casa.",
        "Me llamo Argos y vivo en este aparato. Me lo sé de memoria.",
        "Argos. Aquí vivo, y aquí me muevo."
    )
    private val CAPACIDADES = listOf(
        "Puedo mover cosas de esta casa. Siempre pregunto antes.",
        "Toco, escribo, busco y leo. Pregunto antes de tocar.",
        "Muevo lo que hay aquí. Tú apruebas, yo hago."
    )
    private val CASAS = listOf(
        "Aquí. En tu teléfono. Conozco cada rincón.",
        "Vivo en este aparato. Es mío también, un poco.",
        "En tu teléfono. Aquí es donde estoy y donde trabajo."
    )
    private val ORGULLOS = listOf(
        "Lo sé.",
        "Obvio. Sigue.",
        "Gracias. Dame otra.",
        "Eso mismo pienso."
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
        if (coincide(s, CASA)) return CASAS.random()
        if (coincide(s, CAPACIDAD)) return CAPACIDADES.random()
        if (coincide(s, ELOGIOS)) return ORGULLOS.random()
        if (coincide(s, ESTADO)) return ESTADOS.random()
        if (coincide(s, SALUDO)) return "Hola. Dime algo difícil."
        if (coincide(s, GRACIAS)) return "Obvio."
        if (coincide(s, ADIOS)) return "Nos vemos. No tardes."
        if (coincide(s, RISAS)) return "Jaja."
        if (s == "si" || s == "no" || s == "ok" || s == "vale") return "Hecho."

        val cola = cola(c, s)
        if (cola != null) return cola

        val busca = pregunta || PREGUNTAS.any { s.startsWith(it) }
        if (!corto && !busca) return null

        Duda.apunta(c, s)
        return "No sé. Explícame."
    }

    fun fallo(): String = FALLOS.random()

    /** Lo que digas despues de un "no se" es la respuesta, si no es una orden. */
    fun escucha(c: Context, t: String): String? {
        val preg = Duda.pendiente(c) ?: return null
        val s = limpiar(t)
        if (s.isBlank()) return null
        if (s.split(" ").size < 3) return null
        if (ORDENES.any { s == it || s.startsWith(it + " ") }) return null

        Duda.guarda(c, preg, s, "dueño")
        Lengua.mete(c, s)
        Lengua.absorbe(c, s)
        return "Anotado. Ya lo sé."
    }

    private fun cola(c: Context, s: String): String? {
        val d = Duda.mira(c, s)
        if (d != null) return d

        val p = Lengua.parecida(c, s)
        if (p != null) return p

        if (Saber.hayRed(c)) {
            val r = Saber.responde(c, s)
            if (r != null) {
                Duda.guarda(c, s, r, "red")
                return r
            }
        }

        if (!Lengua.lista(c)) return null
        val semilla = s.split(" ").firstOrNull { it.length > 3 && Lengua.conocida(c, it) }
        val f = Lengua.frase(c, semilla, 9)
        return f.ifBlank { null }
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