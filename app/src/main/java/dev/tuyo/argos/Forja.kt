package dev.tuyo.argos

import android.content.Context
import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

object Forja {

    private const val REPO = "salazarfrancoestebanfausto-del/Argos-"
    private const val RAMA = "propuesta"
    private const val API = "https://api.github.com/repos/" + REPO + "/contents/"

    private fun token(c: Context): String =
        c.getSharedPreferences("cfg", 0).getString("gh", "") ?: ""

    fun hayToken(c: Context): Boolean = token(c).isNotBlank()

    private fun pedir(c: Context, url: String, cuerpo: String?, metodo: String): JSONObject? =
        runCatching {
            val b = Request.Builder().url(url)
                .addHeader("Authorization", "Bearer " + token(c))
                .addHeader("Accept", "application/vnd.github+json")
            if (cuerpo == null) b.get()
            else b.method(metodo, cuerpo.toRequestBody("application/json".toMediaType()))
            Model.cliente.newCall(b.build()).execute().use { r ->
                val t = r.body?.string() ?: ""
                if (t.isBlank()) null else JSONObject(t)
            }
        }.getOrNull()

    fun leer(c: Context, archivo: String): Pair<String, String>? = runCatching {
        val j = pedir(c, API + archivo + "?ref=main", null, "GET") ?: return null
        val txt = String(Base64.decode(j.getString("content"), Base64.DEFAULT))
        txt to j.getString("sha")
    }.getOrNull()

    private fun crearRama(c: Context): Boolean {
        val ref = pedir(c, "https://api.github.com/repos/" + REPO + "/git/ref/heads/main", null, "GET")
            ?: return false
        val sha = ref.getJSONObject("object").getString("sha")
        val cuerpo = JSONObject().put("ref", "refs/heads/" + RAMA).put("sha", sha).toString()
        pedir(c, "https://api.github.com/repos/" + REPO + "/git/refs", cuerpo, "POST")
        return true
    }

    fun escribir(c: Context, archivo: String, texto: String, mensaje: String): Boolean {
        return runCatching {
            val actual = leer(c, archivo) ?: return false
            val cuerpo = JSONObject()
                .put("message", mensaje)
                .put("content", Base64.encodeToString(texto.toByteArray(), Base64.NO_WRAP))
                .put("sha", actual.second)
                .put("branch", RAMA)
                .toString()
            pedir(c, API + archivo, cuerpo, "PUT") != null
        }.getOrDefault(false)
    }

    fun proponer(c: Context, archivo: String, pedido: String): String {
        if (!hayToken(c)) return "falta el token de GitHub"
        val actual = leer(c, archivo) ?: return "no pude leer " + archivo
        val nuevo = Model.editar(c, archivo, actual.first, pedido) ?: return "el modelo no propuso nada"
        if (nuevo.length < 200) return "propuesta demasiado corta"
        if (!crearRama(c)) return "no pude crear la rama"
        val ok = escribir(c, archivo, nuevo, "Propuesta: " + pedido.take(60))
        return if (ok) "propuesta en la rama " + RAMA + ", revisa Actions" else "no pude subir el cambio"
    }
}
