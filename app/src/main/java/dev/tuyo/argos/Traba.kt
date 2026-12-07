package dev.tuyo.argos

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Traba. Lo que mas le falla, dicho por ella.
 *
 * Lee la cuenta de Amigdala y lo suelta una vez al dia o cuando se le
 * pregunta. Si no hay datos suficientes, se calla.
 */
object Traba {

    private fun hoy(): String = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

    fun texto(c: Context): String? {
        val peor = Amigdala.peor(c) ?: return null
        val n = Amigdala.golpes(c)
        return "Lo que más me traba es: " + peor + ". Van " + n + " golpes seguidos."
    }

    fun siToca(c: Context) {
        val p = c.getSharedPreferences("traba", 0)
        if (p.getString("dia", "") == hoy()) return
        p.edit().putString("dia", hoy()).apply()
        val t = texto(c) ?: return
        Decir.say(c, t)
    }

    fun orden(c: Context, w: String): String? {
        if (w == "que te traba" || w == "que te falla" || w == "en que fallas") {
            return texto(c) ?: "Nada anotado. Todavía no me he trabado."
        }
        return null
    }
}
