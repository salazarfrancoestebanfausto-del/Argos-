package dev.tuyo.argos

import android.app.RemoteInput
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class CmdReceiver : BroadcastReceiver() {

    override fun onReceive(c: Context, i: Intent) {
        if (i.getBooleanExtra("captura", false)) {
            c.startActivity(Intent(c, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("captura", true))
            return
        }
        val r = RemoteInput.getResultsFromIntent(i) ?: return
        val txt = r.getCharSequence("texto")?.toString()?.trim() ?: return
        if (txt.isNotEmpty()) Loop.lanzar(c, txt, null) { }
    }
}
