package com.hiddify.hiddify.bg
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hiddify.hiddify.Application
import com.hiddify.hiddify.Settings
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


class BootReceiver : BroadcastReceiver() {
    @OptIn(DelicateCoroutinesApi::class)
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.intent.action.QUICKBOOT_POWERON" -> {
            }

            else -> return
        }
        Application.initialize(context)
        // Re-arm the watchdog even when the boot/auto-reconnect start is off.
        Watchdog.sync(context)
        val shouldStart = Settings.launchOnBoot ||
            (Settings.autoReconnect && Settings.startedByUser)
        if (!shouldStart) return
        if (Settings.activeConfigPath.isBlank()) return
        val pending = goAsync()
        GlobalScope.launch(Dispatchers.IO) {
            try {
                // Give connectivity and the VPN permission state time to settle after boot.
                delay(2000)
                withContext(Dispatchers.Main) {
                    BoxService.start(startCore = true)
                }
            } finally {
                pending.finish()
            }
        }
    }
}