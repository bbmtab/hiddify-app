package com.hiddify.hiddify.bg

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.hiddify.hiddify.Application
import com.hiddify.hiddify.Settings

/** Receives the periodic AlarmManager check from [Watchdog]. */
class WatchdogReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Watchdog.ACTION_CHECK) return
        Application.initialize(context)
        if (!Settings.watchdogEnabled || !Settings.startedByUser) {
            Watchdog.cancel(context)
            return
        }
        // Re-arm first: the chain must survive a failure or a slow start below.
        Watchdog.schedule(context)
        if (Settings.activeConfigPath.isBlank()) {
            Watchdog.cancel(context)
            return
        }
        if (BoxService.isRunning) return
        Log.i("A/Watchdog", "service is not running; starting it")
        BoxService.start(startCore = true)
    }
}
