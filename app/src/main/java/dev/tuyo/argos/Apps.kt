package dev.tuyo.argos

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.text.Normalizer

object Opener {

    private val idx = HashMap<String, ComponentName>()

    fun build(c: Context) {
        idx.clear()
        runCatching {
            val pm = c.packageManager
            val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            for (ri in pm.queryIntentActivities(q, 0)) {
                val a = ri.activityInfo
                idx[norm(ri.loadLabel(pm).toString())] = ComponentName(a.packageName, a.name)
            }
        }
    }

    fun resolve(t: String): ComponentName? {
        val n = norm(t.removePrefix("abre ").removePrefix("abrir ").trim())
        if (n.length < 2) return null
        idx[n]?.let { return it }
        for (e in idx.entries) if (e.key.startsWith(n)) return e.value
        return null
    }

    fun fire(c: Context, cn: ComponentName): Boolean {
        return runCatching {
            c.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(cn).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
    }

    fun uri(c: Context, u: String): Boolean {
        return runCatching {
            c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
    }

    private fun norm(s: String): String {
        return Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")
    }
}

object Router {
    fun rapido(c: Context, cmd: String): String? {
        val t = cmd.trim()
        if (t.startsWith("http") || t.startsWith("geo:") || t.startsWith("tel:")) {
            if (Opener.uri(c, t)) return "hecho"
            return null
        }
        val cn = Opener.resolve(t)
        if (cn != null) {
            Opener.fire(c, cn)
            return "abierto"
        }
        if (t.contains("atrás", true) || t.contains("atras", true)) {
            Hand.inst?.back()
            return "hecho"
        }
        return null
    }
}
