package dev.tuyo.argos

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Navegar. Abre el navegador, mira lo que hay y aprende el texto util.
 * Pregunta antes, como todo.
 */
object Navegar {

    private val TEMAS = listOf(
        "anime recomendado", "manga nuevo", "trucos kotlin",
        "como funciona android", "curiosidades de japon", "historia del anime"
    )

    fun tema(): String = TEMAS.random()

    fun abrir(c: Context, consulta: String): Boolean = runCatching {
        val u = "https://duckduckgo.com/?q=" + Uri.encode(consulta)
        val i = Intent(Intent.ACTION_VIEW, Uri.parse(u))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        c.startActivity(i)
        true
    }.getOrDefault(false)

    /** Lee lo que hay en pantalla, aprende y devuelve el resumen. */
    fun leer(c: Context): String? {
        val p = Hand.inst?.pantalla() ?: return null
        val lineas = p.split('\n')
            .mapNotNull { l ->
                val i = l.indexOf('"')
                val j = l.lastIndexOf('"')
                if (i >= 0 && j > i) l.substring(i + 1, j).trim() else null
            }
            .filter { it.length in 20..120 }
            .distinct()

        if (lineas.isEmpty()) return null
        val texto = lineas.take(8).joinToString(". ")
        Lengua.mete(c, texto)
        return lineas.take(2).joinToString(". ").take(220)
    }
}
