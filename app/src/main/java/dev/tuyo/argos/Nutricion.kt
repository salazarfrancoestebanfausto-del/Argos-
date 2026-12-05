package dev.tuyo.argos

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * Hambre de lengua. Una vez por dia, con wifi, lee un libro y un lote de
 * enciclopedia. Aprende sola, sin que el dueno tenga que acordarse.
 */
object Nutricion {

    @Volatile
    private var andando = false

    fun siToca(c: Context, aviso: ((String) -> Unit)? = null) {
        if (andando) return
        if (!Fuentes.toca(c)) return
        if (!esWifi(c)) { aviso?.invoke("sin wifi, no leo"); return }

        andando = true
        Thread {
            try {
                aviso?.invoke("buscando texto")
                val libro = Fuentes.hoy(c)
                val a = Lengua.nutrir(c, libro) { aviso?.invoke(it) }
                if (a) Fuentes.hecho(c)

                Thread.sleep(5000)
                aviso?.invoke("cultura general")
                Wiki.nutrir(c) { aviso?.invoke(it) }
                Fuentes.hecho(c)
            } catch (e: Exception) {
                aviso?.invoke("no pude leer: " + e.javaClass.simpleName)
            } finally {
                andando = false
            }
        }.start()
    }

    private fun esWifi(c: Context): Boolean = runCatching {
        val cm = c.getSystemService(ConnectivityManager::class.java) ?: return true
        val red = cm.activeNetwork ?: return false
        val cap = cm.getNetworkCapabilities(red) ?: return false
        cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }.getOrDefault(true)
}
