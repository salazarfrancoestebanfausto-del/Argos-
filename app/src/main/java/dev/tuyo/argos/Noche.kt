package dev.tuyo.argos

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import java.util.Calendar

/**
 * Noche. Estudia con la pantalla apagada, de noche.
 *
 * Se engancha al apagado, pide un candado parcial para que el telefono no
 * duerma a media descarga y suelta hasta diez temas. Se apaga sola.
 */
object Noche {

    private const val TOPE = 10
    private var puesto = false
    private var candado: PowerManager.WakeLock? = null

    fun engancha(c: Context) {
        if (puesto) return
        puesto = true
        val app = c.applicationContext
        val r = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, i: Intent?) {
                if (i?.action == Intent.ACTION_SCREEN_OFF) arranca(app)
            }
        }
        runCatching { app.registerReceiver(r, IntentFilter(Intent.ACTION_SCREEN_OFF)) }
    }

    private fun deNoche(): Boolean {
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return h >= 22 || h < 6
    }

    private fun arranca(c: Context) {
        if (!deNoche()) return
        val pm = c.getSystemService(PowerManager::class.java) ?: return
        Thread {
            runCatching {
                candado = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "argos:noche")
                candado?.acquire(15 * 60 * 1000L)
                val n = Escuela.suelta(c, TOPE)
                if (n > 0) Decir.say(c, Escuela.hoy(c))
            }
            runCatching { if (candado?.isHeld == true) candado?.release() }
        }.start()
    }
}
