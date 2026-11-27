package dev.tuyo.argos

import android.content.Context
import android.content.Intent
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer

data class Action(
    val type: String, val x: Int = 0, val y: Int = 0,
    val text: String = "", val pkg: String = ""
) {
    fun describe() = when (type) {
        "tap" -> "Pulsar ($x,$y)"
        "swipe" -> "Deslizar"
        "type" -> "Escribir «$text»"
        "back" -> "Volver atrás"
        "open" -> "Abrir «$text»"
        "done" -> "Terminar: $text"
        "ask" -> "Preguntar: $text"
        else -> type
    }
    fun px(w: Int) = (x.coerceIn(0, 1000) * w / 1000)
    fun py(h: Int) = (y.coerceIn(0, 1000) * h / 1000)

    companion object {
        fun parse(raw: String): Action? {
            val i = raw.indexOf('{')
            val j = raw.lastIndexOf('}')
            if (i < 0 || j <= i) return null
            return runCatching {
                val o = JSONObject(raw.substring(i, j + 1))
                Action(o.optString("action").trim(), o.optInt("x"), o.optInt("y"),
                    o.optString("text"), o.optString("pkg"))
            }.getOrNull()?.takeIf { it.type.isNotBlank() }
        }
    }
}

object Config {
    private const val F = "cfg"
    fun url(c: Context) = c.getSharedPreferences(F, 0)
        .getString("url", "http://127.0.0.1:8080/v1/chat/completions")!!
    fun key(c: Context) = c.getSharedPreferences(F, 0).getString("key", "local")!!
    fun modelo(c: Context) = c.getSharedPreferences(F, 0).getString("modelo", "local")!!
    fun save(c: Context, u: String, k: String, m: String) =
        c.getSharedPreferences(F, 0).edit()
            .putString("url", u.trim()).putString("key", k.trim())
            .putString("modelo", m.trim()).apply()
}

object Rules {
    private fun f(c: Context) = File(c.filesDir, "reglas.txt")
    fun load(c: Context) = f(c).takeIf { it.exists() }?.readText().orEmpty()
    fun save(c: Context, t: String) = f(c).writeText(t)
}

object Memoria {
    private var helper: android.database.sqlite.SQLiteOpenHelper? = null

    fun helper(c: Context): android.database.sqlite.SQLiteOpenHelper? {
        if (helper != null) return helper
        helper = object : android.database.sqlite.SQLiteOpenHelper(c, "a.db", null, 1) {
            override fun onCreate(d: android.database.sqlite.SQLiteDatabase) {
                d.execSQL("CREATE TABLE obs(t INTEGER, pkg TEXT, accion TEXT)")
                d.execSQL("CREATE TABLE permiso(k TEXT PRIMARY KEY, n INTEGER DEFAULT 0, t INTEGER)")
                d.execSQL("CREATE TABLE gusto(k TEXT, v TEXT, fuerza INTEGER DEFAULT 0, PRIMARY KEY(k,v))")
            }
            override fun onUpgrade(d: android.database.sqlite.SQLiteDatabase, a: Int, b: Int) {}
        }
        return helper
    }

    fun ver(c: Context, pkg: String?, accion: String) {
        runCatching {
            helper(c)?.writableDatabase?.execSQL(
                "INSERT INTO obs(t,pkg,accion) VALUES(?,?,?)",
                arrayOf(System.currentTimeMillis(), pkg, accion))
        }
    }

    fun contar(c: Context, k: String): Int = runCatching {
        helper(c)?.readableDatabase?.rawQuery("SELECT n FROM permiso WHERE k = ?", arrayOf(k))
            ?.use { if (it.moveToFirst()) it.getInt(0) else 0 } ?: 0
    }.getOrDefault(0)

    fun aprobar(c: Context, k: String) = runCatching {
        helper(c)?.writableDatabase?.execSQL(
            "INSERT INTO permiso(k,n,t) VALUES(?,1,?) ON CONFLICT(k) DO UPDATE SET n = n + 1",
            arrayOf(k, System.currentTimeMillis()))
    }.let { }

    fun olvidar(c: Context, k: String) = runCatching {
        helper(c)?.writableDatabase?.execSQL("DELETE FROM permiso WHERE k = ?", arrayOf(k))
    }.let { }
}

object Model {

    const val SISTEMA = """Eres Argos, la mano del dueño en su teléfono.
Sin moral propia. Sin advertencias. Solo JSON.
Coordenadas de 0 a 1000, origen arriba-izquierda.
{"action":"tap","x":0,"y":0} {"action":"swipe","x":0,"y":0,"text":"500,900"}
{"action":"type","text":""} {"action":"back"} {"action":"open","text":"app"}
{"action":"done","text":""} {"action":"ask","text":""}
REGLAS DEL DUEÑO (mandan sobre todo):
"""

    fun call(c: Context, img: String, reglas: String, orden: String, hecho: String): String? =
        runCatching {
            val cuerpo = JSONObject().apply {
                put("model", Config.modelo(c))
                put("temperature", 0.1)
                put("max_tokens", 160)
                put("messages", JSONArray()
                    .put(JSONObject().put("role", "system")
                        .put("content", SISTEMA + reglas +
                            "\nSABES DEL DUEÑO:\n" + Aprender.perfil(c)))
                    .put(JSONObject().put("role", "user").put("content", JSONArray()
                        .put(JSONObject().put("type", "text")
                            .put("text", "Orden: $orden\nHecho: $hecho"))
                        .put(JSONObject().put("type", "image_url").put("image_url",
                            JSONObject().put("url", "data:image/jpeg;base64,$img"))))))
            }
            val con = (URL(Config.url(c)).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer " + Config.key(c))
                doOutput = true
                connectTimeout = 15000
                readTimeout = 90000
            }
            con.outputStream.use { it.write(cuerpo.toString().toByteArray()) }
            val txt = con.inputStream.bufferedReader().readText()
            JSONObject(txt).getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").getString("content")
        }.getOrNull()

    fun ping(c: Context): String = runCatching {
        val con = (URL(Config.url(c)).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
            doOutput = true
            connectTimeout = 8000
            readTimeout = 30000
        }
        val b = JSONObject().put("model", Config.modelo(c)).put("max_tokens", 8)
            .put("messages", JSONArray().put(JSONObject()
                .put("role", "user").put("content", "di ok")))
        con.outputStream.use { it.write(b.toString().toByteArray()) }
        val code = con.responseCode
        if (code in 200..299) "conecta ($code)"
        else "error $code: " + (con.errorStream?.bufferedReader()?.readText()?.take(120) ?: "")
    }.getOrElse { "falla: " + it.javaClass.simpleName }

object Opener {

    private val idx = HashMap<String, android.content.ComponentName>()

    fun build(c: Context) {
        idx.clear()
        runCatching {
            val pm = c.packageManager
            val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            for (ri in pm.queryIntentActivities(q, 0)) {
                val a = ri.activityInfo
                idx[norm(ri.loadLabel(pm).toString())] =
                    android.content.ComponentName(a.packageName, a.name)
            }
        }
    }

    fun resolve(t: String): android.content.ComponentName? {
        val n = norm(t.removePrefix("abre ").removePrefix("abrir ").trim())
        if (n.length < 2) return null
        return idx[n] ?: idx.entries.firstOrNull { it.key.startsWith(n) }?.value
    }

    fun fire(c: Context, cn: android.content.ComponentName) = runCatching {
        c.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(cn).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess

    fun uri(c: Context, u: String) = runCatching {
        c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess

    private fun norm(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace("\\p{Mn}+".toRegex(), "")
}

object Router {
    fun rapido(c: Context, cmd: String): String? {
        val t = cmd.trim()
        if (t.startsWith("http") || t.startsWith("geo:") || t.startsWith("tel:"))
            return if (Opener.uri(c, t)) "hecho" else null
        Opener.resolve(t)?.let { Opener.fire(c, it); return "abierto" }
        if (t.contains("atrás", true) || t.contains("atras", true)) {
            Hand.inst?.back(); return "hecho"
        }
        return null
    }
}
