package dev.tuyo.argos

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager

object Ajustes {

    private const val F = "cfg"

    fun permitidas(c: Context): MutableSet<String> =
        HashSet(c.getSharedPreferences(F, 0)
            .getStringSet("apps", emptySet()) ?: emptySet())

    fun permitir(c: Context, pkg: String?) {
        if (pkg.isNullOrBlank()) return
        val s = permitidas(c)
        s.add(pkg)
        c.getSharedPreferences(F, 0).edit().putStringSet("apps", s).apply()
    }

    fun quitar(c: Context, pkg: String) {
        val s = permitidas(c)
        s.remove(pkg)
        c.getSharedPreferences(F, 0).edit().putStringSet("apps", s).apply()
    }

    fun vaciar(c: Context) {
        c.getSharedPreferences(F, 0).edit().putStringSet("apps", emptySet()).apply()
    }

    fun dejaPasar(c: Context, pkg: String?): Boolean {
        val s = permitidas(c)
        if (s.isEmpty()) return true
        return pkg != null && s.contains(pkg)
    }

    /** Si el paquete es el lanzador del sistema. */
    fun esInicio(c: Context, pkg: String): Boolean = runCatching {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        c.packageManager.resolveActivity(i, 0)?.activityInfo?.packageName == pkg
    }.getOrDefault(false)

    /** Freno por calor real de CPU, con respaldo en la bateria. */
    fun caliente(c: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 29) {
            val pm = c.getSystemService(PowerManager::class.java) ?: return false
            return pm.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
        }
        val i = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return false
        val t = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0
        return t >= 42.0
    }
}