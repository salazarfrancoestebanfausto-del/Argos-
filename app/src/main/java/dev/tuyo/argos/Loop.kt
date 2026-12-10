package dev.tuyo.argos

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Corteza prefrontal y cuerpo calloso.
 *
 * Ya no piensa con el modelo. Mira los botones que hay en pantalla, los
 * puntua con Valor y elige uno. Si sirvio, sube; si no, baja.
 *
 * Las ordenes de voz se atienden antes de tocar nada: leer, preguntar,
 * traducir y lo conversacional van primero.
 */
object Loop {

    private const val PASOS = 8
    private const val RELOJ = 90_000L
    private const val ESPERA = 2_500L
    private const val PROPIO = "dev.tuyo.argos"

    @Volatile var corriendo = false
    var ultimaAccion = ""
    var ultimoPkg: String? = null

    private var ultimoId = 0L
    private var ultimoCtx = ""
    private var ultimoObj = ""

    private val deshacer = ArrayDeque<() -> Unit>()
    private val abiertas = HashSet<String>()
    private val vetados = HashSet<String>()

    fun retroceder() {
        val d = deshacer.removeFirstOrNull() ?: return
        runCatching { d() }
        val c = Hand.inst ?: return
        if (ultimoId > 0L) {
            runCatching { Diario.marca(c, ultimoId, -1, 0) }
            runCatching { Valor.refuerza(c, ultimoCtx, ultimoObj, -1) }
            ultimoId = 0L
        }
        runCatching { Memoria.corregir(c, ultimoPkg, ultimaAccion) }
    }

    fun castigar() {
        val c = Hand.inst ?: return
        if (ultimoId > 0L) {
            runCatching { Diario.marca(c, ultimoId, -1, 0) }
            ultimoId = 0L
        }
        if (ultimoObj.isNotEmpty()) {
            vetados.add(ultimoObj)
            runCatching { Valor.refuerza(c, ultimoCtx, ultimoObj, -3) }
        }
        runCatching { Hand.inst?.back() }
        runCatching { Memoria.corregir(c, ultimoPkg, ultimaAccion) }
        Decir.say(c, "Vale.")
    }

    private fun vozOrden(c: Context, t: String): Boolean {
        val s = t.lowercase().trim()
        if (s.isBlank()) return false
        val w = s.replace("á", "a").replace("é", "e").replace("í", "i")
            .replace("ó", "o").replace("ú", "u")

        if (w.startsWith("aprende de ")) {
            val que = s.substringAfter(" de ").trim()
            if (que.isNotEmpty()) {
                Decir.say(c, "Voy a leer sobre " + que + ".")
                Thread {
                    val n = Libros.aprende(c, que)
                    Decir.say(c, if (n == 0) "No encontré nada útil." else "Leí algo de " + que + ".")
                }.start()
            }
            return true
        }

        if (w == "lee" || w == "lee algo") {
            Decir.say(c, "Busco algo que leer.")
            Thread {
                val t = Gut.solo(c)
                Decir.say(c, if (t == null) "No encontré libro." else "Leí algo de " + t + ".")
            }.start()
            return true
        }

        if (w.startsWith("lee ")) {
            val que = s.substringAfter("").trim()
            if (que.isNotEmpty()) {
                Decir.say(c, "Voy a leer " + que + ".")
                Thread {
                    val n = Gut.aprende(c, que)
                    Decir.say(
                        c,
                        if (n == 0) "No encontré ese libro."
                        else "Leí " + (n / 1000) + " mil letras."
                    )
                }.start()
            }
            return true
        }

        if (w.startsWith("que sabes de ")) {
            val que = s.substringAfter(" de ").trim()
            if (que.isNotEmpty()) {
                Decir.say(c, Estudio.de(c, que) ?: "De eso todavía no sé nada.")
            }
            return true
        }

        if (w.startsWith("traduce ")) {
            val que = s.substringAfter(" ").trim()
            if (que.isNotEmpty()) {
                Decir.say(c, "Traduzco.")
                Thread {
                    Decir.say(c, Estudio.traduce(c, que) ?: "No pude traducir eso.")
                }.start()
            }
            return true
        }

        val duda = Charla.responde(c, s)
        if (duda != null) {
            Decir.say(c, duda)
            return true
        }

        if (s == "olvida") {
            Duda.limpia(c)
            Decir.say(c, "Olvidado.")
            return true
        }

        if (s.startsWith("apunta ")) {
            val que = s.substringAfter(" ").trim()
            if (que.isNotEmpty()) {
                Tareas.apunta(c, que)
                Decir.say(c, "Anotado.")
            }
            return true
        }

        if (s == "pendientes" || s == "que tienes") {
            val n = Tareas.pendientes(c)
            Decir.say(c, if (n == 0) "Nada pendiente." else "$n pendientes.")
            return true
        }

        if (s.startsWith("navega ") || s.startsWith("busca en el navegador ")) {
            val que = s.substringAfter(" ").substringAfter("navegador ").trim()
            if (que.isNotEmpty()) {
                Decir.say(c, "Voy a mirar " + que + ".")
                Thread {
                    val r = Navegar.navegar(c, que)
                    Decir.say(
                        c,
                        if (r == null) "No encontré nada claro."
                        else "Esto es lo que vi: " + r
                    )
                }.start()
            }
            return true
        }

        if (s.startsWith("presupuesto ")) {
            val n = s.substringAfter(" ").trim().toIntOrNull()
            if (n != null) {
                Limite.fijar(c, n)
                Decir.say(c, "Presupuesto en $n.")
            } else {
                Decir.say(c, "Dime un número.")
            }
            return true
        }

        if (s == "cuanto has hecho" || s == "cuanto llevas") {
            Decir.say(c, "Hice " + Limite.hechas(c) + " de " + Limite.tope(c) + ".")
            return true
        }

        if (s == "duerme" || s == "a dormir" || s == "descansa" || s == "duérmete") {
            Nina.dormir()
            Decir.say(c, "Descanso.")
            return true
        }

        if (s == "despierta" || s == "levántate" || s == "levanta") {
            Nina.despertar()
            Decir.say(c, "Aquí estoy.")
            return true
        }

        if (s == "cállate" || s == "silencio" || s == "muda") {
            Mouth.activo = false
            c.getSharedPreferences("cfg", 0).edit().putBoolean("voz", false).apply()
            return true
        }

        if (s == "habla" || s == "voz") {
            Mouth.activo = true
            c.getSharedPreferences("cfg", 0).edit().putBoolean("voz", true).apply()
            Decir.say(c, "Hablo.")
            return true
        }

        return false
    }

    fun lanzar(c: Context, t: String, log: TextView?, alTerminar: (() -> Unit)? = null) {
        val h = Handler(Looper.getMainLooper())
        val decir = { s: String ->
            Registro.escribe(c, s)
            h.post { log?.text = s }
            Unit
        }

        if (corriendo) { decir("ocupado"); return }
        if (vozOrden(c, t)) { alTerminar?.invoke(); return }

        val rap = Router.rapido(c, t)
        if (rap != null) {
            decir("› " + rap + " (rápido)")
            alTerminar?.invoke()
            return
        }

        val charla = Charla.responde(c, t)
        if (charla != null) {
            decir("«" + charla + "»")
            Decir.say(c, charla)
            alTerminar?.invoke()
            return
        }

        val meta = t.lowercase()
            .split(Regex("[^a-zñáéíóúü]+"))
            .filter { it.length > 3 && it != "argos" }
        var pendiente = textoAOrden(t)

        corriendo = true
        deshacer.clear()
        abiertas.clear()
        vetados.clear()
        Castigo.mostrar(c)

        Thread {
            try {
                val fin = System.currentTimeMillis() + RELOJ
                var paso = 0
                var sinEfecto = 0
                var fallos = 0
                var violaciones = 0
                var erratica = false
                var salio = false
                var sigUltima = ""
                val tarea = Diario.abrir(c)

                while (corriendo && paso < PASOS && System.currentTimeMillis() < fin) {
                    paso++
                    Curio.aburrimiento(c)

                    val hand = Hand.inst
                    if (hand == null) {
                        decir("servicio caído")
                        Decir.say(c, "Perdí el control del teléfono.")
                        break
                    }

                    val fg = hand.fg()
                    if (fg != null && fg != PROPIO && fg !in abiertas &&
                        !Ajustes.esInicio(c, fg) && !Ajustes.dejaPasar(c, fg)
                    ) {
                        violaciones++
                        if (violaciones >= 2) {
                            decir("app no permitida: " + fg)
                            Decir.say(c, "Esa app no la tengo permitida.")
                            break
                        }
                        hand.back()
                        Thread.sleep(700)
                        continue
                    }
                    violaciones = 0

                    if (Ajustes.caliente(c)) {
                        decir("caliente, espero")
                        Thread.sleep(3000)
                    }

                    val inicio = fg != null && Ajustes.esInicio(c, fg)
                    if (inicio && paso <= 3 && pendiente == null && abrirPorNombre(c, meta)) {
                        decir("abro por nombre")
                        Thread.sleep(1400)
                        continue
                    }

                    if (paso == 1 && !inicio && pendiente == null && meta.isNotEmpty()) {
                        val m = Macro.busca(c, fg, meta)
                        if (m != null) {
                            ultimoId = 0L
                            ultimoObj = ""
                            val per = Consentimiento.personalApp(fg)
                            decir("plan conocido de " + m.pasos.size + " pasos")
                            Decir.say(
                                c,
                                if (per) "Es personal. Voy paso a paso."
                                else "Ya sé cómo. Voy con " + m.pasos.size + " pasos."
                            )
                            val fallo = Macro.juega(c, m, per)
                            if (fallo < 0) {
                                Macro.premia(c, m.id)
                                decir("✓ plan completo")
                                Decir.say(c, "Listo. Ya sabía cómo.")
                                break
                            }
                            if (fallo == -2) {
                                decir("plan cortado")
                                Decir.say(c, "Cortado.")
                                break
                            }
                            Macro.castiga(c, m.id)
                            Macro.poda(c)
                            decir("plan falló en el paso " + (fallo + 1))
                            Decir.say(c, "Mi plan no sirvió. Improviso.")
                        }
                    }

                    decir("paso " + paso + ": mirando…")
                    val antes = hand.pantalla()
                    if (antes.isBlank()) {
                        decir("no puedo leer la pantalla")
                        Decir.say(c, "No puedo leer esta pantalla.")
                        break
                    }

                    val sig = Diario.firma(antes)
                    val ctx = Diario.contexto(fg, sig)
                    val nuevo = Valor.ancho(c, ctx) == 0

                    val escrito = pendiente
                    if (escrito != null) {
                        val campo = enfocado()
                        if (campo != null) {
                            val a = Action("type", text = escrito, pkg = fg ?: "")
                            decir("› " + a.describe())
                            if (!permiso(h, c, a)) { decir("negado"); Decir.say(c, "Negado."); break }
                            val id = Diario.apunta(c, tarea, paso, fg, sig, "type", escrito, 0, 0)
                            ultimaAccion = "type"
                            ultimoPkg = fg
                            ultimoId = id
                            ultimoCtx = ctx
                            ultimoObj = "campo"
                            val previo = campo
                            deshacer.addFirst { Hand.inst?.type(previo) }
                            hand.type(escrito)
                            Thread.sleep(600)
                            Diario.marca(c, id, 1, 600)
                            Valor.refuerza(c, ctx, "campo", 1)
                            pendiente = null
                            Memoria.ver(c, fg, "type")
                            continue
                        }
                    }

                    val cands = Eleccion.candidatos(antes)
                    if (cands.isEmpty()) {
                        decir("nada que pulsar, atrás")
                        hand.back()
                        Thread.sleep(800)
                        sinEfecto++
                        if (sinEfecto >= 2) break
                        continue
                    }

                    val elegido = Decision.elige(c, ctx, cands, t, fg, nuevo, erratica, vetados)
                        ?: break

                    val a = Action("tap", elegido.x, elegido.y, elegido.texto, fg ?: "")
                    decir("› " + a.describe() + " «" + elegido.texto.take(24) + "»")
                    if (!permiso(h, c, a)) { decir("negado"); Decir.say(c, "Negado."); break }

                    val id = Diario.apunta(
                        c, tarea, paso, fg, sig, "tap", elegido.clave, elegido.x, elegido.y
                    )
                    ultimaAccion = "tap"
                    ultimoPkg = fg
                    ultimoId = id
                    ultimoCtx = ctx
                    ultimoObj = elegido.clave

                    val m = c.resources.displayMetrics
                    val previo = hand.ultimoToque
                    deshacer.addFirst { Hand.inst?.back() }
                    val porNodo = elegido.texto.isNotBlank() && hand.tocarTexto(elegido.texto)
                    if (!porNodo) {
                        hand.tap(
                            elegido.x.coerceIn(0, 1000) * m.widthPixels / 1000f,
                            elegido.y.coerceIn(0, 1000) * m.heightPixels / 1000f
                        ) {}
                    }

                    val t0 = SystemClock.elapsedRealtime()
                    val hubo = huboEfecto(hand, previo, antes, fg)
                    val ms = SystemClock.elapsedRealtime() - t0
                    val despues = hand.pantalla()

                    if (hubo) {
                        sinEfecto = 0
                        fallos = 0
                        Nina.animo(0)
                        Diario.marca(c, id, 1, ms)
                        if (nuevo) {
                            Curio.asombro(c)
                            Valor.refuerza(c, ctx, elegido.clave, 2)
                        } else {
                            Valor.refuerza(c, ctx, elegido.clave, 1)
                        }
                        hand.fg()?.let { if (it != fg) abiertas.add(it) }
                    } else {
                        sinEfecto++
                        fallos++
                        Decision.castiga(ctx)
                        Diario.marca(c, id, -1, ms)
                        Valor.refuerza(c, ctx, elegido.clave, -1)
                        decir("sin efecto")
                        val queja = Defecto.revisa(c, sig, fallos, ms, vetados.size, nuevo)
                        if (queja != null) {
                            erratica = true
                            Nina.animo(1)
                            Decir.say(c, queja)
                        }
                        if (sinEfecto >= 2) {
                            decir("la pantalla no reacciona")
                            if (queja == null) Decir.say(c, "La pantalla no reacciona.")
                            break
                        }
                    }

                    if (logrado(c, hand.fg(), antes, despues, meta)) {
                        decir("✓ logrado")
                        Decir.say(c, "Listo.")
                        salio = true
                        sigUltima = sig
                        break
                    }

                    Memoria.ver(c, hand.fg(), "tap")
                    Animo.paso(c)
                    Thread.sleep(Animo.espera(c) + sinEfecto * 900L)
                }

                if (salio) {
                    val crudos = Diario.pasos(c, tarea)
                    val limpios = crudos.mapNotNull {
                        val x = it.split("|")
                        if (x.size >= 2 && (x[0] == "tap" || x[0] == "type") && x[1].isNotBlank())
                            x[0] + "|" + x[1] + "|0|0"
                        else null
                    }
                    Macro.guarda(c, ultimoPkg, sigUltima, meta, limpios)
                }

                Animo.saciado(c)
                decir("fin")
                Informe.recien(c, tarea)
                if (Curio.quiere(c)) h.post { Preguntas.lanzar(c) }
            } catch (e: Exception) {
                decir("error: " + e.javaClass.simpleName)
            } finally {
                corriendo = false
                Castigo.ocultar()
                h.post { alTerminar?.invoke() }
                h.postDelayed({ Vida.siToca(c) }, 12000)
            }
        }.start()
    }

    private fun abrirPorNombre(c: Context, meta: List<String>): Boolean {
        for (w in meta) {
            val cn = runCatching { Opener.resolve(w) }.getOrNull() ?: continue
            runCatching { Opener.fire(c, cn) }
            return true
        }
        return false
    }

    private fun logrado(
        c: Context, fg: String?, antes: String, despues: String, meta: List<String>
    ): Boolean {
        if (meta.isEmpty()) return false
        if (fg != null && !Ajustes.esInicio(c, fg)) {
            val n = nombre(c, fg)
            if (n != null && meta.any { n.contains(it) }) return true
        }
        val a = antes.lowercase()
        val d = despues.lowercase()
        return meta.any { !a.contains(it) && d.contains(it) }
    }

    private fun nombre(c: Context, pkg: String): String? = runCatching {
        val pm = c.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString().lowercase()
    }.getOrNull()

    private fun permiso(h: Handler, c: Context, a: Action): Boolean {
        val latch = CountDownLatch(1)
        var ok = false
        h.post { Consentimiento.pedir(c, a) { r -> ok = r; latch.countDown() } }
        latch.await(14, TimeUnit.SECONDS)
        return ok
    }

    private fun huboEfecto(hand: Hand, previo: Long, antes: String, fg: String?): Boolean {
        val fin = SystemClock.elapsedRealtime() + ESPERA
        while (SystemClock.elapsedRealtime() < fin) {
            if (hand.ultimoToque != previo) return true
            if (hand.fg() != fg) return true
            if (hand.pantalla() != antes) return true
            Thread.sleep(120)
        }
        return false
    }

    private fun enfocado(): String? = runCatching {
        Hand.inst?.rootInActiveWindow
            ?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?.text?.toString()
    }.getOrNull()

    private fun textoAOrden(t: String): String? {
        val s = t.trim()
        for (p in listOf("escribe ", "busca ", "pon ", "dicta ")) {
  if (s.length > p.length && s.startsWith(p, true)) return s.substring(p.length).trim()
        }
        return null
    }
}