package dev.tuyo.argos

import android.content.Context

/**
 * Ser. Lo que el usuario escribio sobre ella en el panel.
 *
 * Se usa para presentarse y para saber su nombre. Si no hay nada escrito,
 * devuelve nulo y contesta Charla como siempre.
 */
object Ser {

    private fun texto(c: Context): String =
        c.getSharedPreferences("ser", 0).getString("texto", "")?.trim().orEmpty()

    fun hay(c: Context): Boolean = texto(c).isNotBlank()

    fun nombre(c: Context): String? {
        val m = Regex("me llamo ([a-zñáéíóúü ]{2,20})", RegexOption.IGNORE_CASE)
            .find(texto(c)) ?: return null
        return m.groupValues[1].trim().split(" ").firstOrNull()
    }

    /** Presentacion armada con lo que escribio. */
    fun quien(c: Context): String? {
        val t = texto(c)
        if (t.isBlank()) return null
        val primera = t.split(Regex("[.\\n]"))
            .map { it.trim() }
            .firstOrNull { it.length > 12 }
            ?: return null
        return primera.take(220)
    }

    /** Ordenes sobre ella misma. */
    fun orden(c: Context, w: String): String? {
        if (!hay(c)) return null
        if (w == "quien eres" || w == "como eres" || w == "que eres" ||
            w == "como te llamas" || w == "tienes nombre") {
            return quien(c)
        }
        return null
    }
}
