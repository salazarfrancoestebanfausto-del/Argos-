package dev.tuyo.argos

import java.net.HttpURLConnection
import java.net.URL

/** Red. Un solo sitio para bajar cosas, con tope de tamano y cortesia. */
object Red {

    private const val MAX = 400_000
    private const val UA =
        "Mozilla/5.0 (Linux; Android 15; Infinix X6728) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    private var ultima = 0L

    fun baja(u: String): String? = runCatching {
        val espera = 1200L - (System.currentTimeMillis() - ultima)
        if (espera > 0) Thread.sleep(espera)
        ultima = System.currentTimeMillis()

        val cn = URL(u).openConnection() as HttpURLConnection
        cn.connectTimeout = 12000
        cn.readTimeout = 18000
        cn.setRequestProperty("User-Agent", UA)
        cn.setRequestProperty("Accept", "application/json, text/plain, */*")
        cn.setRequestProperty("Accept-Language", "es")
        try {
            val t = cn.inputStream.bufferedReader().use { it.readText() }
            if (t.length > MAX) t.take(MAX) else t
        } finally {
            cn.disconnect()
        }
    }.getOrNull()
}