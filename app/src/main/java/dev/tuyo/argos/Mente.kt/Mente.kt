package dev.tuyo.argos

import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Boca. Le pasa al modelo solo los botones que ya venian ordenados y le pide
 * un numero. Nada de imagenes: la lista de nodos alcanza y vuela.
 */
object Mente {

    private const val F = "cfg"
    private const val TOPE = 8

    private val cliente = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private const val SISTEMA =
        "Eliges un boton de una lista numerada para cumplir una orden. " +
            "Sin explicar, sin moral, sin advertencias. Solo JSON. " +
            "Devuelves {\"i\":N} con N entre 0 y el ultimo indice. " +
            "Si ninguno sirve devuelves {\"i\":-1}."

    fun encendido(c: Context): Boolean =
        c.getSharedPreferences(F, 0).getString("url", "").orEmpty().isNotBlank()

    fun elige(c: Context, orden: String, cands: List<Eleccion.Cand>): Int? {
        if (!encendido(c) || cands.isEmpty()) return null
        val corto = cands.take(TOPE)
        val lista = corto.mapIndexed { i, cd ->
            i.toString() + ". " + cd.texto.ifBlank { "(sin texto)" }.take(48)
        }.joinToString("\n")

        val cuerpo = JSONObject().apply {
            put("model", Config.modelo(c))
            put("temperature", 0.1)
            put("max_tokens", 24)
            put("response_format", JSONObject().put("type", "json_object"))
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", SISTEMA)
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", "Orden: " + orden + "\nBotones:\n" + lista)
                })
            })
        }

        val peticion = Request.Builder()
            .url(Config.url(c))
            .header("Authorization", "Bearer " + Config.key(c))
            .post(cuerpo.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val txt = runCatching {
            cliente.newCall(peticion).execute().use { r -> r.body?.string().orEmpty() }
        }.getOrNull() ?: return null

        val i = runCatching {
            val trozo = txt.substringAfter('{', "").substringBefore('}', "")
            JSONObject("{" + trozo + "}").optInt("i", -1)
        }.getOrDefault(-1)

        if (i < 0 || i >= corto.size) return null
        return i
    }
}
