package dev.tuyo.argos

import android.content.Context
import okhttp3.Request

object Ojo {

    @Volatile private var vision = false
    @Volatile private var ultimo = 0L

    fun hayVision(c: Context): Boolean {
        val ahora = System.currentTimeMillis()
        if (ahora - ultimo < 60_000) return vision
        ultimo = ahora
        vision = runCatching {
            val base = Config.url(c).substringBefore("/v1/")
            val peticion = Request.Builder().url(base + "/props").get().build()
            Model.cliente.newCall(peticion).execute().use { r ->
                val txt = r.body?.string() ?: ""
                txt.contains("\"vision\":true") || txt.contains("\"vision\": true")
            }
        }.getOrDefault(false)
        return vision
    }
}
