package dev.tuyo.argos

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Navegar. Abre el navegador, entra al primer resultado, baja y lee.
 * Devuelve un resumen. Aprende lo que lee.
 */
object Navegar {

    private val TEMAS = listOf(
        "anime recomendado", "manga nuevo", "trucos kotlin",
        "como funciona android", "curiosidades de japon", "historia del anime"
    )
    private val BASURA = listOf(
        "duckduckgo", "configuración", "ajustes", "privacidad", "cookies",
        "aceptar", "compartir", "imágenes", "vídeos", "noticias", "siguiente"
    )

    fun tema(): String = TEMAS.random()

    fun abrir(c: Context, consulta: String): Boolean = runCatching {
        val u = "https://html.duckduckgo.com/html/?q=" + Uri.encode(consulta)
        val i = Intent(Intent.ACTION_VIEW, Uri.parse(u))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        c.startActivity(i)
        true
    }.getOrDefault(false)

    /** Secuencia completa. Devuelve el resumen o null. */
    fun navegar(c: Context, consulta: String): String? {
        val hand = Hand.inst ?: return null
        if (!abrir(c, consulta)) return null
        Thread.sleep(4500)

        val res = resultados(c)
        if (res.isNotEmpty() && hand.tocarTexto(res.first())) {
            Thread.sleep(4500)
        }

        val texto = leerLargo(c)
        return resumen(texto)
    }

    /** Titulos de resultado que se pueden pulsar. */
    private fun resultados(c: Context): List<String> {
        val p = Hand.inst?.pantalla() ?: return emptyList()
        return p.split('\n')
            .mapNotNull { l ->
                if (!l.contains("[accion]")) return@mapNotNull null
                val i = l.indexOf('"')
                val j = l.lastIndexOf('"')
                if (i < 0 || j <= i) return@mapNotNull null
                val t = l.substring(i + 1, j).trim()
                if (t.length !in 18..90) return@mapNotNull null
                if (BASURA.any { t.lowercase().contains(it) }) return@mapNotNull null
                t
            }
            .distinct()
            .take(5)
    }

    /** Baja varias veces y junta el texto util. */
    private fun leerLargo(c: Context): String {
        val hand = Hand.inst ?: return ""
        val sb = StringBuilder()
        val m = c.resources.displayMetrics
        for (i in 0..3) {
            val p = hand.pantalla()
            for (l in p.split('\n')) {
                val a = l.indexOf('"')
                val b = l.lastIndexOf('"')
                if (a < 0 || b <= a) continue
                val t = l.substring(a + 1, b).trim()
                if (t.length in 30..200) sb.append(t).append(". ")
            }
            if (i < 3) {
                hand.swipe(
                    m.widthPixels / 2f, m.heightPixels * 0.75f,
                    m.widthPixels / 2f, m.heightPixels * 0.25f
                ) {}
                Thread.sleep(1300)
            }
        }
        val texto = sb.toString()
        if (texto.length > 200) Lengua.mete(c, texto)
        return texto
    }

    /** Dos frases con mas vocabulario distinto, que suelen ser las utiles. */
    private fun resumen(texto: String): String? {
        val frases = texto.split(". ")
            .map { it.trim() }
            .filter { it.length in 40..200 }
            .distinct()
        if (frases.isEmpty()) return null
        val mejores = frases
            .sortedByDescending { f -> f.lowercase().split(" ").distinct().size }
            .take(2)
        return mejores.joinToString(". ").take(300)
    }

    fun leer(c: Context): String? {
        val t = leerLargo(c)
        return resumen(t)
    }
}