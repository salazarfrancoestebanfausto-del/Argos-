package dev.tuyo.argos

import android.content.Context
import android.content.Intent
import android.net.Uri

object Atajos {

    private fun numero(t: String): String? {
        val d = t.filter { it.isDigit() }
        if (d.length < 7) return null
        if (d.length == 10 && d.startsWith("3")) return "57" + d
        if (d.length == 12 && d.startsWith("57")) return d
        if (d.length > 12) return d.take(12)
        return d
    }

    private fun texto(original: String, quitar: List<String>): String? {
        var s = original
        for (q in quitar) {
            val i = s.indexOf(q, 0, true)
            if (i >= 0) { s = s.substring(0, i) + " " + s.substring(i + q.length); break }
        }
        val r = s.trim().trim(',', '.', ':', '-', ' ')
        return r.takeIf { it.length >= 2 }
    }

    private fun uri(c: Context, u: String): Boolean = runCatching {
        c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess

    fun probar(c: Context, cmd: String): String? {
        val t = cmd.lowercase()

        val wa = t.contains("whatsapp") || t.contains("wasap") || t.contains("wsp")
        if (wa) {
            val n = numero(t)
            if (n != null && uri(c, "https://wa.me/" + n)) return "chat de " + n
        }

        if (t.startsWith("llama") || t.startsWith("marca") || t.contains("llamar a")) {
            val n = numero(t)
            if (n != null && uri(c, "tel:" + n)) return "marcando " + n
        }

        if (t.contains("youtube") || t.contains("you tube")) {
            val q = texto(cmd, listOf("busca en youtube", "buscar en youtube",
                "pon en youtube", "abre youtube y busca", "youtube"))
            if (q != null && uri(c, "https://www.youtube.com/results?search_query=" + Uri.encode(q)))
                return "buscando en YouTube: " + q
        }

        if (t.startsWith("como llego") || t.startsWith("como llegar") ||
            t.startsWith("ruta a") || t.startsWith("mapa de")) {
            val q = texto(cmd, listOf("como llego a", "como llegar a", "ruta a", "mapa de"))
            if (q != null && uri(c, "geo:0,0?q=" + Uri.encode(q))) return "ruta a " + q
        }

        if (t.startsWith("correo a") || t.startsWith("escribe a")) {
            val q = texto(cmd, listOf("correo a", "escribe a"))
            val dir = q?.substringBefore(" ")?.trim()
            if (dir != null && dir.contains("@") && uri(c, "mailto:" + dir))
                return "correo a " + dir
        }

        return null
    }
}
