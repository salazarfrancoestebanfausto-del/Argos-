package dev.tuyo.argos

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.TextView
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

object Loop {

    @Volatile var corriendo = false

    fun lanzar(c: Context, t: String, log: TextView?) {
        if (corriendo) return
        val h = Handler(Looper.getMainLooper())
        val decir = { s: String -> h.post { log?.text = s }; Unit }

        val rap = Router.rapido(c, t)
        if (rap != null) { decir("› " + rap + " (rápido)"); return }

        if (!ScreenCapture.init(c)) { decir("falta permiso de captura"); return }

        corriendo = true
        val reglas = Rules.load(c)
        Thread {
            var paso = 0
            val hecho = StringBuilder()
            while (corriendo && paso < 12) {
                paso++
                val bmp = ScreenCapture.grab()
                if (bmp == null) { decir("sin captura"); break }
                val raw = Model.call(c, ScreenCapture.b64(bmp), reglas, t, hecho.toString())
                if (raw == null) { decir("modelo no responde"); break }
                val a = Action.parse(raw)
                if (a == null) { decir("JSON raro: " + raw.take(70)); break }
                decir("› " + a.describe())
                if (a.type == "done" || a.type == "ask") { decir("✓ " + a.text); break }

                var ok = false
                val latch = CountDownLatch(1)
                h.post { Consentimiento.pedir(c, a) { r -> ok = r; latch.countDown() } }
                latch.await(14, TimeUnit.SECONDS)
                if (!ok) { decir("negado"); break }

                val m = c.resources.displayMetrics
                val w = m.widthPixels
                val hh = m.heightPixels
                if (a.type == "tap") Hand.inst?.tap(a.px(w).toFloat(), a.py(hh).toFloat()) {}
                if (a.type == "swipe") {
                    val pr = a.text.split(",").mapNotNull { it.trim().toIntOrNull() }
                    if (pr.size == 2) Hand.inst?.swipe(a.px(w).toFloat(), a.py(hh).toFloat(),
                        pr[0] * w / 1000f, pr[1] * hh / 1000f) {}
                }
                if (a.type == "type") Hand.inst?.type(a.text)
                if (a.type == "back") Hand.inst?.back()
                if (a.type == "open") {
                    val cn = Opener.resolve(a.text)
                    if (cn != null) Opener.fire(c, cn)
                }
                Memoria.ver(c, Hand.inst?.fg(), a.type)
                hecho.append(a.type).append(' ')
                Thread.sleep(900)
            }
            corriendo = false
        }.start()
    }
}
