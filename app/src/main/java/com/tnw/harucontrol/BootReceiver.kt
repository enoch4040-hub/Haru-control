package com.tnw.harucontrol

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restarts Placelock monitoring after a reboot when it was enabled. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        if (Prefs.isPlacelockEnabled(context) && Prefs.getPlaces(context).isNotEmpty()) {
            LockMonitorService.start(context)
        }
    }
}
