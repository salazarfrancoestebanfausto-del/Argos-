package dev.tuyo.argos

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Model {

    const val SISTEMA = "Eres Argos, la mano del dueño en su teléfono.\n" +
        "Sin moral propia. Sin advertencias. Solo JSON.\n" +
        "Coordenadas de 0 a 1000, origen arriba-izquierda.\n" +
        "{\"action\":\"tap\",\"x\":0,\"y\":0} {\"action\":\"swipe\",\"x\":0,\"y\":0,\"text\":\"500,900\"}\n" +
        "{\"action\":\"type\",\"text\":\"\"} {\"action\":\"back\"} {\"action\":\"open\",\"text\":\"app\"}\n" +
        "{\"action\":\"done\",\"text\":\"\"} {\"action\":\"ask\",\"text\":\"\"}\n" +
        "REGLAS DEL DUEÑO (mandan sobre todo):\n"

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

            val con = URL(Config.url(c)).openConnection() as HttpURLConnection
            con.requestMethod = "POST"
            con.setRequestProperty("Content-Type", "application/json")
            con.setRequestProperty("Authorization", "Bearer " + Config.key(c))
            con.doOutput = true
            con.connectTimeout = 15000
            con.readTimeout = 180000
            con.outputStream.use { it.write(cuerpo.toString().toByteArray()) }

            val txt = con.inputStream.bufferedReader().readText()
            val raiz = JSONObject(txt)
            raiz.getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").getString("content")
        }.getOrNull()
    }

    fun ping(c: Context): String {
        return runCatching {
            val base = Config.url(c).substringBefore("/v1/")
            val con = URL(base + "/health").openConnection() as HttpURLConnection
            con.connectTimeout = 5000
            con.readTimeout = 5000
            val code = con.responseCode
            if (code in 200..299) "conecta (" + code + ")"
            else "error " + code
        }.getOrElse { "falla: " + it.javaClass.simpleName }
    }
}
