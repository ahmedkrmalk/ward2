package com.wardiyati.plus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** After a reboot (or app update) put the stored schedule back into the system alarms. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val items = Scheduler.prefs(ctx).getString("items", "[]") ?: "[]"
            Scheduler.schedule(ctx, items)
        }
    }
}
