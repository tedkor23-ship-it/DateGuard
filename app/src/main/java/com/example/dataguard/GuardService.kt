package com.example.dataguard

import android.app.*
import android.app.usage.NetworkStatsManager
import android.content.Intent
import android.net.ConnectivityManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper

class GuardService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() { check(); handler.postDelayed(this, 10_000) }
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("guard", "DataGuard", NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel("alert", "Զգուշացում", NotificationManager.IMPORTANCE_HIGH))
        startForeground(1, Notification.Builder(this, "guard")
            .setContentTitle("DataGuard-ը հսկում է ինտերնետը")
            .setSmallIcon(android.R.drawable.stat_sys_download).build())
        handler.removeCallbacks(tick); handler.post(tick)
        return START_STICKY
    }

    private fun check() {
        val p = getSharedPreferences("p", MODE_PRIVATE)
        val start = p.getLong("startTime", 0)
        val nsm = getSystemService(NetworkStatsManager::class.java)
        val b = nsm.querySummaryForDevice(ConnectivityManager.TYPE_MOBILE, null, start, System.currentTimeMillis())
        val used = b.rxBytes + b.txBytes
        val remaining = p.getLong("remainingAtStart", 0) - used
        val threshold = p.getLong("thresholdBytes", 10L * 1024 * 1024)

        if (remaining <= threshold) {
            if (!p.getBoolean("warned", false)) {
                p.edit().putBoolean("warned", true).apply()
                getSystemService(NotificationManager::class.java).notify(2,
                    Notification.Builder(this, "alert")
                        .setContentTitle("Ինտերնետը վերջանում է")
                        .setContentText("Մնաց մոտ ${remaining / 1024 / 1024} MB. Ինտերնետն անջատվեց։")
                        .setSmallIcon(android.R.drawable.stat_sys_warning).build())
            }
            startService(Intent(this, BlockVpnService::class.java).setAction("START"))
        }
    }

    override fun onDestroy() { handler.removeCallbacks(tick); super.onDestroy() }
    override fun onBind(i: Intent?): IBinder? = null
}
