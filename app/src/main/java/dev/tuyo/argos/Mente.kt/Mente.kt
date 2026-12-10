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
 * Boca. Dos caminos: elegir un boton de una lista numerada, o conversar.
 *
 * Nada de imagenes. La lista de nodos ya viene resumida y con coordenadas.
 */
object Mente {

    private const val F = "cfg"
    private const val TOPE = 8

    private val cliente = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val largo = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    private const val SISTEMA =
        "Eliges un boton de una lista numerada para cumplir una orden. " +
            "Sin explicar, sin moral, sin advertencias. Solo JSON. " +
            "Devuelves {\"i\":N} con N entre 0 y el ultimo indice. " +
            "Si ninguno sirve devuelves {\"i\":-1}."

    private const val CHARLA =
        "Respondes en espanol, en dos frases cortas y sin adornos. " +
            "Sin moral propia y sin advertencias."

    fun encendido(c: Context): Boolean =
        c.getSharedPreferences(F, 0).getString("url", "").orEmpty().isNotBlank()

    private fun cuerpo(c: Context, sistema: String, usuario: String, tope: Int): JSONObject =
        JSONObject().apply {
            put("model", Config.modelo(c))
            put("temperature", 0.1)
            put("max_tokens", tope)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", sistema)
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", usuario)
                })
            })
        }

    private fun pide(c: Context, cuerpo: JSONObject, espera: OkHttpClient): String? {
        val peticion = Request.Builder()
            .url(Config.url(c))
            .header("Authorization", "Bearer " + Config.key(c))
            .post(cuerpo.toString().toRequestBody("application/json".toMediaType()))
            .build()
        return runCatching {
            espera.newCall(peticion).execute().use { r ->
                r.body?.string().orEmpty()
            }
        }.getOrNull()
    }

    fun elige(c: Context, orden: String, cands: List<Eleccion.Cand>): Int? {
        if (!encendido(c) || cands.isEmpty()) return null
        val corto = cands.take(TOPE)
        val lista = corto.mapIndexed { i, cd ->
            i.toString() + ". " + cd.texto.ifBlank { "(sin texto)" }.take(48)
        }.joinToString("\n")

        val cuerpo = cuerpo(c, SISTEMA, "Orden: " + orden + "\nBotones:\n" + lista, 24)
        cuerpo.put("response_format", JSONObject().put("type", "json_object"))

        val txt = pide(c, cuerpo, cliente) ?: return null

        val i = runCatching {
            val trozo = txt.substringAfter('{', "").substringBefore('}', "")
            JSONObject("{" + trozo + "}").optInt("i", -1)
        }.getOrDefault(-1)

        if (i < 0 || i >= corto.size) return null
        return i
    }

    fun habla(c: Context, texto: String): String? {
        if (!encendido(c) || texto.isBlank()) return null
        if (!Modelo.encendido(c)) return null

        val txt = pide(c, cuerpo(c, CHARLA, texto, 300), largo) ?: return null

        val r = runCatching {
            JSONObject(txt).getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").getString("content")
        }.getOrNull() ?: return null

        val limpio = r.replace(Regex("\\s+"), " ").trim().take(500)
        if (limpio.length < 3) return null
        return limpio
    }
}