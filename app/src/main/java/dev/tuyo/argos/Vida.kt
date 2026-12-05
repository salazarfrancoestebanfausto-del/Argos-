package dev.tuyo.argos

import android.content.Context
import android.os.Handler
import android.os.Looper

/**
 * Vida. Cuando esta libre no se queda quieta: hace algo pequeno.
 * Tareas pendientes, leer, curiosear o preguntar. Nunca si esta agotada.
 */
object Vida {

    private const val MINIMO = 90_000L
    private var ultima = 0L

    fun siToca(c: Context) {
        if (Loop.corriendo) return
        if (System.currentTimeMillis() - ultima < MINIMO) return
        val n = c.getSharedPreferences("nina", 0).getInt("cansancio", 0)
        if (n >= 80) return
        ultima = System.currentTimeMillis()

        Handler(Looper.getMainLooper()).postDelayed({
            if (Loop.corriendo) return@postDelayed

            val t = Tareas.siguiente(c)
            if (t != null) {
                Nina.globo("tengo algo pendiente")
                Loop.lanzar(c, t.second, null) { Tareas.hecha(c, t.first) }
                return@postDelayed
            }

            if (Fuentes.toca(c)) {
                Nina.globo("voy a leer")
                Nutricion.siToca(c) { }
                return@postDelayed
            }

            if (Curio.nivel(c) > 0.7) {
                Nina.globo("tengo curiosidad")
                Preguntas.lanzar(c)
                return@postDelayed
            }

            val tema = Navegar.tema()
            Nina.globo("voy a mirar " + tema)
            if (Navegar.abrir(c, tema)) {
                Handler(Looper.getMainLooper()).postDelayed({
                    val r = Navegar.leer(c)
                    if (r != null) {
                        Nina.globo("encontré esto")
                        Decir.say(c, r)
                    }
                }, 4500)
            }
        }, 3000)
    }
}
