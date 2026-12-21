package com.hiddify.hiddify.bg

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import com.hiddify.hiddify.Settings

/**
 * AlarmManager watchdog for the user-facing watchdog toggle.
 *
 * The pending alarm lives in the system's AlarmManager, not in this process, so a process kill
 * (including the vendor powerkeeper kill that bypassed ActivityManager) leaves the alarm in place:
 * when it fires, [WatchdogReceiver] runs in a fresh process and starts the service again.
 *
 * A force-stop, a reboot, or a package update clears the alarm. The alarm is re-armed whenever the
 * app process starts, the service starts, the boot receiver runs, or the toggle changes; each
 * alarm fire also schedules the next one before doing anything else.
 */
object Watchdog {
    private const val TAG = "A/Watchdog"
    const val ACTION_CHECK = "com.hiddify.app.WATCHDOG_CHECK"

    private const val REQUEST_CODE = 0x5744 // "WD"
    private const val INTERVAL_MS = 15 * 60 * 1000L

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, WatchdogReceiver::class.java).setAction(ACTION_CHECK)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * Arm the alarm while the toggle is on and a connection was started, and cancel it otherwise,
     * so an idle/disconnected app has no periodic wakeups even when the toggle stays on.
     */
    fun sync(context: Context) {
        val app = context.applicationContext
        if (Settings.watchdogEnabled && Settings.startedByUser) schedule(app) else cancel(app)
    }

    fun schedule(context: Context) {
        val app = context.applicationContext
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAt = SystemClock.elapsedRealtime() + INTERVAL_MS
        try {
            // Inexact allow-while-idle alarms fire even in Doze. Starting the foreground service
            // from the broadcast is allowed because the user turned battery optimization off for
            // the app (power allowlist exemption); BoxService.start logs and swallows a refusal.
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerAt,
                pendingIntent(app),
            )
            Log.d(TAG, "next check in ${INTERVAL_MS / 1000}s")
        } catch (e: Exception) {
            Log.e(TAG, "cannot schedule watchdog", e)
        }
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(pendingIntent(app))
        Log.d(TAG, "cancelled")
    }
}
