package com.example.dataguard

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor

/** Բացում է VPN-ը, բայց տրաֆիկը ոչ ուր չի ուղարկում՝ ինտերնետը «կտրվում» է։ */
class BlockVpnService : VpnService() {
    private var tun: ParcelFileDescriptor? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") {
            tun?.close(); tun = null
            stopSelf()
            return START_NOT_STICKY
        }
        if (tun == null) {
            tun = Builder()
                .setSession("DataGuard block")
                .addAddress("10.255.255.1", 32)
                .addAddress("fd00::1", 128)
                .addRoute("0.0.0.0", 0)
                .addRoute("::", 0)
                .establish()
        }
        return START_STICKY
    }

    override fun onDestroy() { tun?.close(); tun = null; super.onDestroy() }
}
