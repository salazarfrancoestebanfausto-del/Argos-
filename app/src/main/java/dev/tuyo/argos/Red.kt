package dev.tuyo.argos

import java.net.HttpURLConnection
import java.net.URL

/** Red. Un solo sitio para bajar cosas, con tope de tamano y cortesia. */
object Red {

    private const val MAX = 400_000
    private var ultima = 0L

    fun baja(u: String): String? = runCatching {
        val espera = 1200L - (System.currentTimeMillis() - ultima)
        if (espera > 0) Thread.sleep(espera)
        ultima = System.currentTimeMillis()

        val cn = URL(u).openConnection() as HttpURLConnection
        cn.connectTimeout = 12000
        cn.readTimeout = 18000
        cn.setRequestProperty("User-Agent", "Argos/1 (app personal)")
        try {
            val t = cn.inputStream.bufferedReader().use { it.readText() }
            if (t.length > MAX) t.take(MAX) else t
        } finally {
            cn.disconnect()
        }
    }.getOrNull()
}
