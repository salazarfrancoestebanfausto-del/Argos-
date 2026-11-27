package dev.tuyo.argos

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.widget.Toast

class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        when (i.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val conf = i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                conf?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { c.startActivity(conf) }
            }
            PackageInstaller.STATUS_SUCCESS -> Refuge.respaldar(c)
            else -> Toast.makeText(c,
                i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE),
                Toast.LENGTH_LONG).show()
        }
    }
}
