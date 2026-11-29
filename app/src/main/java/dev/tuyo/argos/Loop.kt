package dev.tuyo.argos

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.TextView
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

object Loop {

    @Volatile var corriendo = false
    var ultimaAccion = ""
    var ultimoPkg: String? = null
    private val deshacer = ArrayDeque<() -> Unit>()
    private val abiertas = HashSet<String>()

    fun retroceder() {
        val d = deshacer.removeFirstOrNull() ?: return
        runCatching { d() }
        val c = Hand.inst ?: return
        Memoria.corregir(c, ultimoPkg, ultimaAccion)
    }

    fun lanzar(c: Context, t: String, log: TextView?, alTerminar: (() -> Unit)? = null) {
        val h = Handler(Looper.getMainLooper())
        val decir = { s: String -> h.post { log?.text = s }; Unit }

        if (corriendo) { decir("ocupado"); return }

        val rap = Router.rapido(c, t)
        if (rap != null) {
            decir("› " + rap + " (rápido)")
            alTerminar?.invoke()
            return
        }

        corriendo = true
        deshacer.clear()
        abiertas.clear()
        val reglas = Rules.load(c)
        Thread {
            try {
                var paso = 0
                var sinEfecto = 0
                val hecho = StringBuilder()
                while (corriendo && paso < 10) {
                    paso++

                    val fg = Hand.inst?.fg()
                    if (fg != null && fg != "dev.tuyo.argos" && fg !in abiertas &&
                        !Ajustes.dejaPasar(c, fg)) {
                        decir("app no permitida: " + fg)
                        Mouth.say("App no permitida")
                        break
                    }
                    if (Ajustes.caliente(c)) {
                        decir("caliente, espero")
                        Thread.sleep(3000)
                    }

                    decir("paso " + paso + ": mirando…")
                    val antes = Hand.inst?.pantalla() ?: ""
                    if (antes.isBlank()) { decir("no puedo leer la pantalla"); break }

                    val ver = Ojo.hayVision(c)
                    val b64 = if (ver) {
                        ScreenCapture.grab()?.let { ScreenCapture.b64(it) } ?: ""
                    } else ""

                    decir("paso " + paso + ": pensando…")
                    val raw = Model.call(c, antes, b64, reglas, t, hecho.toString())
                    if (raw == null) { decir("el modelo no responde"); Mouth.say("El modelo no responde"); break }
                    val a = Action.parse(raw)
                    if (a == null) { decir("JSON raro: " + raw.take(70)); break }

                    decir("› " + a.describe())
                    if (a.type == "done" || a.type == "ask") {
                        decir("✓ " + a.text)
                        Mouth.say(a.text)
                        break
                    }

                    var ok = false
                    val latch = CountDownLatch(1)
                    h.post { Consentimiento.pedir(c, a) { r -> ok = r; latch.countDown() } }
                    latch.await(14, TimeUnit.SECONDS)
                    if (!ok) { decir("negado"); Mouth.say("Negado"); break }

                    ejecutar(c, a)
                    Thread.sleep(750)

                    val despues = Hand.inst?.pantalla() ?: ""
                    if (despues == antes && a.type != "back" && a.type != "type") {
                        sinEfecto++
                        hecho.append(a.type).append(" (sin efecto) ")
                        if (sinEfecto >= 3) {
                            decir("la pantalla no reacciona")
                            Mouth.say("La pantalla no reacciona")
                            break
                        }
                        decir("no cambió, reintento")
                        ejecutar(c, a)
                        Thread.sleep(750)
                    } else {
                        sinEfecto = 0
                        hecho.append(a.type).append(' ')
                    }
                    Memoria.ver(c, Hand.inst?.fg(), a.type)
                    Animo.paso(c)
                    Thread.sleep(Animo.espera(c))
                }
                Animo.saciado(c)
                decir("fin")
            } catch (e: Exception) {
                decir("error: " + e.javaClass.simpleName)
            } finally {
                corriendo = false
                h.post { alTerminar?.invoke() }
            }
        }.start()
    }

    private fun ejecutar(c: Context, a: Action) {
        val m = c.resources.displayMetrics
        val w = m.widthPixels
        val hh = m.heightPixels
        ultimaAccion = a.type
        ultimoPkg = Hand.inst?.fg()
        if (a.type == "tap") {
            deshacer.addFirst { Hand.inst?.back() }
            Hand.inst?.tap(a.px(w).toFloat(), a.py(hh).toFloat()) {}
        }
        if (a.type == "swipe") {
            val pr = a.text.split(",").mapNotNull { it.trim().toIntOrNull() }
            if (pr.size == 2) Hand.inst?.swipe(a.px(w).toFloat(), a.py(hh).toFloat(),
                pr[0] * w / 1000f, pr[1] * hh / 1000f) {}
        }
        if (a.type == "type") {
            deshacer.addFirst { Hand.inst?.type("") }
            Hand.inst?.type(a.text)
        }
        if (a.type == "back") {
            deshacer.addFirst { }
            Hand.inst?.back()
        }
        if (a.type == "open") {
            deshacer.addFirst { Hand.inst?.back() }
            val cn = Opener.resolve(a.text)
            if (cn != null) {
                Opener.fire(c, cn)
                Thread.sleep(900)
                Hand.inst?.fg()?.let { abiertas.add(it) }
            }
        }
    }
}
