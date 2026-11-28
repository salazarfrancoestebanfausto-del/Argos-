package dev.tuyo.argos

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import java.util.Locale

object Mouth {

    var activo = true
    private var tts: TextToSpeech? = null
    private var listo = false

    fun init(c: Context) {
        if (tts != null) return
        tts = TextToSpeech(c.applicationContext) { st ->
            if (st != TextToSpeech.SUCCESS) return@TextToSpeech
            val t = tts ?: return@TextToSpeech
            val es = Locale("es", "ES")
            val r = t.setLanguage(es)
            if (r == TextToSpeech.LANG_MISSING_DATA ||
                r == TextToSpeech.LANG_NOT_SUPPORTED) {
                t.setLanguage(Locale.getDefault())
            }
            runCatching {
                val v = t.voices
                    ?.filter { it.locale.language == "es" }
                    ?.firstOrNull {
                        it.name.contains("female", true) ||
                            it.name.endsWith("-A") ||
                            it.name.contains("f00")
                    }
                if (v != null) t.voice = v
                t.setPitch(1.05f)
                t.setSpeechRate(1f)
            }
            listo = true
        }
        tts?.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build())
    }

    fun say(t: String) {
        if (!listo || !activo) return
        runCatching { tts?.speak(t, TextToSpeech.QUEUE_FLUSH, null, "argos") }
    }

    fun callar() {
        runCatching { tts?.stop() }
    }
}
