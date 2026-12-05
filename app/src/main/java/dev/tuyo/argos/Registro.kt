package dev.tuyo.argos

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Registro en disco. Rota al pasar de tamano. */
object Registro {

    private const val MAX = 200_000
    private val hora = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private fun f(c: Context) = File(c.filesDir, "argos.log")

    fun escribe(c: Context, t: String) {
        runCatching {
            val x = f(c)
            if (x.length() > MAX) x.writeText("")
            x.appendText(hora.format(Date()) + "  " + t + "\n")
        }
    }

    fun lee(c: Context): String = runCatching { f(c).readText() }.getOrDefault("")

    fun limpia(c: Context) { runCatching { f(c).writeText("") } }
}