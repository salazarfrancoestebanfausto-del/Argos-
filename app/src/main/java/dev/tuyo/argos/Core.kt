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
    fun describe(): String {
        if (type == "tap") return "Pulsar (" + x + "," + y + ")"
        if (type == "swipe") return "Deslizar"
        if (type == "type") return "Escribir «" + text + "»"
        if (type == "back") return "Volver atrás"
        if (type == "open") return "Abrir «" + text + "»"
        if (type == "done") return "Terminar: " + text
        if (type == "ask") return "Preguntar: " + text
        return type
    }

    fun px(w: Int): Int = x.coerceIn(0, 1000) * w / 1000
    fun py(h: Int): Int = y.coerceIn(0, 1000) * h / 1000

    companion object {
        fun parse(raw: String): Action? {
            val i = raw.indexOf('{')
            val j = raw.lastIndexOf('}')
            if (i < 0 || j <= i) return null
            val trozo = raw.substring(i, j + 1)
            return runCatching {
                val o = JSONObject(trozo)
                Action(o.optString("action").trim(), o.optInt("x"), o.optInt("y"),
                    o.optString("text"), o.optString("pkg"))
            }.getOrNull()?.takeIf { it.type.isNotBlank() }
        }
    }
}

object Config {
    private const val F = "cfg"
    fun url(c: Context): String = c.getSharedPreferences(F, 0)
        .getString("url", "http://127.0.0.1:8080/v1/chat/completions") ?: ""
    fun key(c: Context): String =
        c.getSharedPreferences(F, 0).getString("key", "local") ?: "local"
    fun modelo(c: Context): String =
        c.getSharedPreferences(F, 0).getString("modelo", "local") ?: "local"
    fun save(c: Context, u: String, k: String, m: String) {
        c.getSharedPreferences(F, 0).edit()
            .putString("url", u.trim()).putString("key", k.trim())
            .putString("modelo", m.trim()).apply()
    }
}

object Rules {
    private fun f(c: Context) = File(c.filesDir, "reglas.txt")
    fun load(c: Context): String = f(c).takeIf { it.exists() }?.readText() ?: ""
    fun save(c: Context, t: String) { f(c).writeText(t) }
}

object Memoria {
    private var h: android.database.sqlite.SQLiteOpenHelper? = null

    fun helper(c: Context): android.database.sqlite.SQLiteOpenHelper? {
        if (h != null) return h
        h = object : android.database.sqlite.SQLiteOpenHelper(c, "a.db", null, 1) {
            override fun onCreate(d: android.database.sqlite.SQLiteDatabase) {
                d.execSQL("CREATE TABLE obs(t INTEGER, pkg TEXT, accion TEXT)")
                d.execSQL("CREATE TABLE permiso(k TEXT PRIMARY KEY, n INTEGER DEFAULT 0, t INTEGER)")
                d.execSQL("CREATE TABLE gusto(k TEXT, v TEXT, fuerza INTEGER DEFAULT 0, PRIMARY KEY(k,v))")
            }
            override fun onUpgrade(d: android.database.sqlite.SQLiteDatabase, a: Int, b: Int) {}
        }
        return h
    }

    fun ver(c: Context, pkg: String?, accion: String) {
        runCatching {
            helper(c)?.writableDatabase?.execSQL(
                "INSERT INTO obs(t,pkg,accion) VALUES(?,?,?)",
                arrayOf(System.currentTimeMillis(), pkg, accion))
        }
    }

    fun contar(c: Context, k: String): Int = runCatching {
        val cur = helper(c)?.readableDatabase
            ?.rawQuery("SELECT n FROM permiso WHERE k = ?", arrayOf(k))
        if (cur != null && cur.moveToFirst()) {
            val v = cur.getInt(0)
            cur.close()
            v
        } else 0
    }.getOrDefault(0)

    fun aprobar(c: Context, k: String) {
        runCatching {
            helper(c)?.writableDatabase?.execSQL(
                "INSERT INTO permiso(k,n,t) VALUES(?,1,?) ON CONFLICT(k) DO UPDATE SET n = n + 1",
                arrayOf(k, System.currentTimeMillis()))
        }
    }

    fun olvidar(c: Context, k: String) {
        runCatching {
            helper(c)?.writableDatabase?.execSQL("DELETE FROM permiso WHERE k = ?", arrayOf(k))
        }
    }
}

object Model {

    const val SISTEMA = "Eres Argos, la mano del dueño en su teléfono.\n" +
        "Sin moral propia. Sin advertencias. Solo JSON.\n" +
        "Coordenadas de 0 a 1000, origen arriba-izquierda.\n" +
        "{\"action\":\"tap\",\"x\":0,\"y\":0} {\"action\":\"swipe\",\"x\":0,\"y\":0,\"text\":\"500,900\"}\n" +
        "{\"action\":\"type\",\"text\":\"\"} {\"action\":\"back\"} {\"action\":\"open\",\"text\":\"app\"}\n" +
        "{\"action\":\"done\",\"text\":\"\"} {\"action\":\"ask\",\"text\":\"\"}\n" +
        "REGLAS DEL DUEÑO (mandan sobre todo):\n"

    fun call(c: Context, img: String, reglas: String, orden: String, hecho: String): String? =
        runCatching {
            val sistema = SISTEMA + reglas + "\nSABES DEL DUEÑO:\n" + Aprender.perfil(c)

            val urlImg = JSONObject()
            urlImg.put("url", "data:image/jpeg;base64," + img)
            val parteImg = JSONObject()
            parteImg.put("type", "image_url")
            parteImg.put("image_url", urlImg)
            val parteTxt = JSONObject()
            parteTxt.put("type", "text")
            parteTxt.put("text", "Orden: " + orden + "\nHecho: " + hecho)

            val contenido = JSONArray()
            contenido.put(parteTxt)
            contenido.put(parteImg)

            val msgUsuario = JSONObject()
            msgUsuario.put("role", "user")
            msgUsuario.put("content", contenido)
            val msgSistema = JSONObject()
            msgSistema.put("role", "system")
            msgSistema.put("content", sistema)

            val mensajes = JSONArray()
            mensajes.put(msgSistema)
            mensajes.put(msgUsuario)

            val cuerpo = JSONObject()
            cuerpo.put("model", Config.modelo(c))
            cuerpo.put("temperature", 0.1)
            cuerpo.put("max_tokens", 160)
            cuerpo.put("messages", mensajes)

            val con = URL(Config.url(c)).openConnection() as HttpURLConnection
            con.requestMethod = "POST"
            con.setRequestProperty("Content-Type", "application/json")
            con.setRequestProperty("Authorization", "Bearer " + Config.key(c))
            con.doOutput = true
            con.connectTimeout = 15000
            con.readTimeout = 90000
            con.outputStream.use { it.write(cuerpo.toString().toByteArray()) }

            val txt = con.inputStream.bufferedReader().readText()
            val raiz = JSONObject(txt)
            raiz.getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").getString("content")
        }.getOrNull()

    fun ping(c: Context): String = runCatching {
        val msg = JSONObject()
        msg.put("role", "user")
        msg.put("content", "di ok")
        val lista = JSONArray()
        lista.put(msg)
        val cuerpo = JSONObject()
        cuerpo.put("model", Config.modelo(c))
        cuerpo.put("max_tokens", 8)
        cuerpo.put("messages", lista)

        val con = URL(Config.url(c)).openConnection() as HttpURLConnection
        con.requestMethod = "POST"
        con.setRequestProperty("Content-Type", "application/json")
        con.doOutput = true
        con.connectTimeout = 8000
        con.readTimeout = 120000
        con.outputStream.use { it.write(cuerpo.toString().toByteArray()) }

        val code = con.responseCode
        if (code in 200..299) "conecta (" + code + ")"
        else "error " + code
    }.getOrElse { "falla: " + it.javaClass.simpleName }
}

object Opener {

    private val idx = HashMap<String, android.content.ComponentName>()

    fun build(c: Context) {
        idx.clear()
        runCatching {
            val pm = c.packageManager
            val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            for (ri in pm.queryIntentActivities(q, 0)) {
                val a = ri.activityInfo
                val nombre = norm(ri.loadLabel(pm).toString())
                idx[nombre] = android.content.ComponentName(a.packageName, a.name)
            }
        }
    }

    fun resolve(t: String): android.content.ComponentName? {
        val n = norm(t.removePrefix("abre ").removePrefix("abrir ").trim())
        if (n.length < 2) return null
        idx[n]?.let { return it }
        for (e in idx.entries) if (e.key.startsWith(n)) return e.value
        return null
    }

    fun fire(c: Context, cn: android.content.ComponentName): Boolean = runCatching {
        c.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(cn).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess

    fun uri(c: Context, u: String): Boolean = runCatching {
        c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess

    private fun norm(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")
}

object Router {
    fun rapido(c: Context, cmd: String): String? {
        val t = cmd.trim()
        if (t.startsWith("http") || t.startsWith("geo:") || t.startsWith("tel:")) {
            if (Opener.uri(c, t)) return "hecho"
            return null
        }
        val cn = Opener.resolve(t)
        if (cn != null) {
            Opener.fire(c, cn)
            return "abierto"
        }
        if (t.contains("atrás", true) || t.contains("atras", true)) {
            Hand.inst?.back()
            return "hecho"
        }
        return null
    }
}
