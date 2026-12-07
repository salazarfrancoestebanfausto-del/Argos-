package dev.tuyo.argos

import android.content.Context

/**
 * Boca. Registro de genio: corto, seco, seguro. Vive en el telefono.
 *
 * Antes de preguntar investiga: lo que ya le explicaste y luego la red.
 * Solo si no hay nada pregunta, con frase distinta cada vez.
 *
 * Las ordenes nuevas pasan por Cerebro.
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

    private val ORDENES = listOf(
        "abre", "abreme", "ábreme", "cierra", "cierrame", "ciérrame",
        "toca", "pulsa", "presiona", "dale", "dele",
        "escribe", "busca", "ve", "vete", "entra", "sube", "baja",
        "pon", "ponte", "ponme", "quita", "saca", "sacame", "sácame",
        "manda", "mandame", "mándame", "pasa", "pasame", "pásame",
        "trae", "traeme", "tráeme", "dame", "haz", "hazme",
        "apunta", "anota", "guarda", "guardame", "guárdame",
        "olvida", "borra", "botame", "bótame", "llama", "llamame", "llámame",
        "apaga", "enciende", "prende", "copia", "pega", "desliza",
        "mueve", "muevete", "muévete", "revisa", "mira", "checa",
        "fijate", "fíjate", "escucha", "navega", "googlea", "traduce",
        "lee", "estudia", "duerme", "despierta", "descansa",
        "habla", "callate", "cállate", "silencio", "muda",
        "pendientes", "presupuesto", "cuanto", "cuánto"
    )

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

        if (s.split(" ").firstOrNull() !in ORDENES) {
            Expli.recibe(c, s)?.let { return it }
        }

        Cerebro.atiende(c, s)?.let { return it }

        val corto = s.split(" ").size <= 5
        val pregunta = t.contains("?")

        if (coincide(s, IDENTIDAD)) return IDENTIDADES.random()
        if (coincide(s, CASA)) return CASAS.random()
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

        Expli.busca(c, s)?.let { return it }

        return Expli.pide(c, s)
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