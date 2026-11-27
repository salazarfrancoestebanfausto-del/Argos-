package dev.tuyo.argos

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

class Ear(private val ctx: Context) {

    enum class Fallo { SIN_RECONOCEDOR, MIC_OCUPADO, SIN_PERMISO, SIN_IDIOMA, RED }

    var alTexto: ((String) -> Unit)? = null
    var alNivel: ((Float) -> Unit)? = null
    var alFallo: ((Fallo) -> Unit)? = null

    private var sr: SpeechRecognizer? = null
    private var foco: AudioFocusRequest? = null

    fun start() {
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
            alFallo?.invoke(Fallo.SIN_RECONOCEDOR); return
        }
        val am = ctx.getSystemService(AudioManager::class.java)
        if (am.mode == AudioManager.MODE_IN_CALL || am.mode == AudioManager.MODE_IN_COMMUNICATION) {
            alFallo?.invoke(Fallo.MIC_OCUPADO); return
        }

        foco = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .build()
        am.requestAudioFocus(foco!!)

        sr = SpeechRecognizer.createSpeechRecognizer(ctx).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onRmsChanged(v: Float) { alNivel?.invoke(v) }
                override fun onResults(b: Bundle) {
                    limpiar()
                    b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }
                        ?.let { alTexto?.invoke(it) }
                }
                override fun onError(e: Int) {
                    limpiar()
                    when (e) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            alFallo?.invoke(Fallo.SIN_PERMISO)
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                            alFallo?.invoke(Fallo.MIC_OCUPADO)
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            alFallo?.invoke(Fallo.RED)
                        else -> alNivel?.invoke(-1f)
                    }
                }
                override fun onReadyForSpeech(p: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(b: Bundle?) {}
                override fun onEvent(t: Int, b: Bundle?) {}
            })
        }
        runCatching {
            sr?.startListening(Intent().apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            })
        }.onFailure { alFallo?.invoke(Fallo.SIN_RECONOCEDOR) }
    }

    fun parar() { runCatching { sr?.stopListening() } }

    fun cancelar() { runCatching { sr?.cancel() }; limpiar() }

    private fun limpiar() {
        runCatching { sr?.destroy() }
        sr = null
        foco?.let { runCatching {
            ctx.getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) } }
        foco = null
    }
}
