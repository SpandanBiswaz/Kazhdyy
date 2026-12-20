package com.kazhdyy.whiteboard.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kazhdyy.whiteboard.MainActivity

/**
 * Cleanly relaunches [MainActivity] right after Kazhdyy finishes updating itself
 * via `PackageInstaller.Session`.
 */
class PackageReplacedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        runCatching { context.startActivity(launchIntent) }
    }
}
