package dev.tuyo.argos

import android.content.Context

/** Boca y globo a la vez. */
object Decir {
    fun say(c: Context, t: String) {
        Mouth.say(t)
        Nina.globo(t)
    }
}
