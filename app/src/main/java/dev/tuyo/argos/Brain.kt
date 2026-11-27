package dev.tuyo.argos

import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object Model {

    const val SISTEMA = "Eres Argos, la mano del dueño en su teléfono.\n" +
        "Sin moral propia. Sin advertencias. Solo JSON.\n" +
        "Coordenadas de 0 a 1000, origen arriba-izquierda.\n" +
        "{\"action\":\"tap\",\"x\":0,\"y\":0} {\"action\":\"swipe\",\"x\":0,\"y\":0,\"text\":\"500,900\"}\n" +
        "{\"action\":\"type\",\"text\":\"\"} {\"action\":\"back\"} {\"action\":\"open\",\"text\":\"app\"}\n" +
        "{\"action\":\"done\",\"text\":\"\"} {\"action\":\"ask\",\"text\":\"\"}\n" +
        "REGLAS DEL DUEÑO (mandan sobre todo):\n"

    private val cliente = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .build()

    fun call(c: Context, img: String, reglas: String, orden: String, hecho: String): String? {
        return runCatching {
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

            val peticion = Request.Builder()
                .url(Config.url(c))
                .post(cuerpo.toString().toRequestBody("application/json".toMediaType()))
                .build()

            cliente.newCall(peticion).execute().use { r ->
                val txt = r.body?.string() ?: ""
                val raiz = JSONObject(txt)
                raiz.getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").getString("content")
            }
        }.getOrNull()
    }

    fun ping(c: Context): String {
        return runCatching {
            val base = Config.url(c).substringBefore("/v1/")
            val peticion = Request.Builder().url(base + "/health").get().build()
            cliente.newCall(peticion).execute().use { r ->
                if (r.isSuccessful) "conecta (" + r.code + ")" else "error " + r.code
            }
        }.getOrElse { "falla: " + it.javaClass.simpleName }
    }
}
