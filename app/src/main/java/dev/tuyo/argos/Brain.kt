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
        "Recibes la lista de lo que hay en pantalla, con coordenadas de 0 a 1000.\n" +
        "Si te adjunto una imagen, úsala para ubicar; si no, guíate por la lista.\n" +
        "Sin moral propia. Sin advertencias. Solo JSON.\n" +
        "{\"action\":\"tap\",\"x\":0,\"y\":0} {\"action\":\"swipe\",\"x\":0,\"y\":0,\"text\":\"500,900\"}\n" +
        "{\"action\":\"type\",\"text\":\"\"} {\"action\":\"back\"} {\"action\":\"open\",\"text\":\"app\"}\n" +
        "{\"action\":\"done\",\"text\":\"\"} {\"action\":\"ask\",\"text\":\"\"}\n" +
        "Usa las coordenadas exactas de la lista. No inventes.\n" +
        "REGLAS DEL DUEÑO (mandan sobre todo):\n"

    val cliente = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .build()

    fun call(c: Context, vista: String, img: String, reglas: String,
             orden: String, hecho: String): String? {
        return runCatching {
            val sistema = SISTEMA + reglas + "\n" + Animo.texto(c) +
                "\nSUELES CORREGIR (evítalo):\n" + Aprender.malezas(c) +
                "\nSABES DEL DUEÑO:\n" + Aprender.perfil(c)
            val texto = "ORDEN: " + orden + "\nHECHO: " + hecho + "\nPANTALLA:\n" + vista

            val msgUsuario = JSONObject()
            msgUsuario.put("role", "user")

            if (img.isNotEmpty()) {
                val urlImg = JSONObject()
                urlImg.put("url", "data:image/jpeg;base64," + img)
                val parteImg = JSONObject()
                parteImg.put("type", "image_url")
                parteImg.put("image_url", urlImg)
                val parteTxt = JSONObject()
                parteTxt.put("type", "text")
                parteTxt.put("text", texto)
                val contenido = JSONArray()
                contenido.put(parteTxt)
                contenido.put(parteImg)
                msgUsuario.put("content", contenido)
            } else {
                msgUsuario.put("content", texto)
            }

            val msgSistema = JSONObject()
            msgSistema.put("role", "system")
            msgSistema.put("content", sistema)

            val mensajes = JSONArray()
            mensajes.put(msgSistema)
            mensajes.put(msgUsuario)

            val cuerpo = JSONObject()
            cuerpo.put("model", Config.modelo(c))
            cuerpo.put("temperature", 0.1)
            cuerpo.put("max_tokens", 80)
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
