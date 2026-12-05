package dev.tuyo.argos

import android.content.Context

/**
 * Eleccion. Convierte la pantalla en candidatos y sortea uno.
 * Lo vetado y lo parecido a la orden pesan.
 */
object Eleccion {

    class Cand(val clave: String, val texto: String, val x: Int, val y: Int)

    fun candidatos(pantalla: String): List<Cand> {
        val l = ArrayList<Cand>()
        for (linea in pantalla.split('\n')) {
            if (!linea.contains("[accion]")) continue
            val i = linea.indexOf('"')
            val j = linea.lastIndexOf('"')
            val txt = if (i >= 0 && j > i) linea.substring(i + 1, j).trim() else ""
            val a = linea.indexOf('(')
            val b = linea.indexOf(',')
            val d = linea.indexOf(')')
            if (a < 0 || b < a || d < b) continue
            val x = linea.substring(a + 1, b).trim().toIntOrNull() ?: continue
            val y = linea.substring(b + 1, d).trim().toIntOrNull() ?: continue
            val clave = if (txt.isNotBlank()) norm(txt) else "#" + x + "," + y
            l.add(Cand(clave, txt, x, y))
        }
        return l
    }

    private fun norm(t: String): String =
        t.lowercase().replace(Regex("[^a-zñáéíóúü0-9]+"), " ").trim().take(28)

    fun elige(
        c: Context, ctx: String, cands: List<Cand>, orden: String,
        fg: String?, nuevo: Boolean, erratica: Boolean, vetados: Set<String>
    ): Cand? {
        if (cands.isEmpty()) return null
        if (cands.size == 1) return cands[0]
        val palabras = orden.lowercase()
            .split(Regex("[^a-zñáéíóúü]+"))
            .filter { it.length > 3 }
        val inicio = fg != null && Ajustes.esInicio(c, fg)

        var base = cands
        if (inicio) {
            val conNombre = cands.filter { cd ->
                val t = cd.texto.lowercase()
                palabras.any { t.contains(it) }
            }
            if (conNombre.isNotEmpty()) base = conNombre
        }

        if (vetados.isNotEmpty()) {
            val libres = base.filter { it.clave !in vetados }
            if (libres.isNotEmpty()) base = libres
        }

        val cur = Curio.nivel(c)
        val foco = if (vetados.isEmpty()) 1.0 else 1.8
        val peso = (if (inicio) 1.5 else 0.4) * (1.0 + cur) * foco
        val extra = if (nuevo) 0.5 * cur else 0.0

        val puntos = base.map { cd ->
            val t = cd.texto.lowercase()
            val cruce = palabras.count { t.contains(it) }
            Valor.puntaje(c, ctx, cd.clave) + cruce * peso + extra
        }
        val ordenados = base.indices.sortedByDescending { puntos[it] }.map { base[it] }
        if (!erratica && Curio.explora(c) && vetados.isEmpty()) {
            return ordenados.take(3).random()
        }
        return ordenados.first()
    }
}
