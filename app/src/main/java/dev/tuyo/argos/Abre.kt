package dev.tuyo.argos

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder

/**
 * Navegador. Abre la busqueda en el navegador que el usuario tenga puesto
 * por defecto. No usa visor propio: sale a la app de verdad.
 *
 * De paso busca el texto por detras y lo dice, para no dejarlo solo en
 * abrir la pestana.
 */
object Abre {

    fun google(c: Context, q: String): Boolean = runCatching {
        val u = "https://www.google.com/search?hl=es&q=" + URLEncoder.encode(q, "UTF-8")
        val i = Intent(Intent.ACTION_VIEW, Uri.parse(u))
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        c.startActivity(i)
        true
    }.getOrDefault(false)

    /** Orden: "busca en google X", "ve a google X" o "googlea X". */
    fun orden(c: Context, w: String): String? {
        val q = when {
            w.startsWith("busca en google ") -> w.removePrefix("busca en google ").trim()
            w.startsWith("ve a google ") -> w.removePrefix("ve a google ").trim()
            w.startsWith("googlea ") -> w.removePrefix("googlea ").trim()
            else -> return null
        }
        if (q.isBlank()) return "¿Qué busco?"
        Thread {
            val r = Busca.texto(c, q)
            if (r != null) Decir.say(c, "Esto encontré: " + r.take(220))
        }.start()
        if (!google(c, q)) return "No encontré navegador."
        return "Abro Google con eso."
    }
}
