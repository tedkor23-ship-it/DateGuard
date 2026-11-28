package com.example.dataguard

import android.app.Activity
import android.app.AppOpsManager
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.text.InputType
import android.widget.*

class MainActivity : Activity() {
    private lateinit var quotaInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("p", MODE_PRIVATE)

        quotaInput = EditText(this).apply {
            hint = "Մնացած ինտերնետը հիմա (MB)"
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val start = Button(this).apply { text = "Միացնել հսկողությունը" }
        val allow = Button(this).apply { text = "Թույլատրել ինտերնետը" }
        val stop = Button(this).apply { text = "Անջատել հսկողությունը" }

        start.setOnClickListener {
            val mb = quotaInput.text.toString().toLongOrNull()
            if (mb == null) { toast("Գրիր MB-ը"); return@setOnClickListener }
            if (!hasUsageAccess()) {
                toast("Միացրու DataGuard-ի համար Usage access")
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                return@setOnClickListener
            }
            val vpn = VpnService.prepare(this)
            if (vpn != null) { startActivityForResult(vpn, 1); return@setOnClickListener }
            if (checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0)
                requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 2)

            // Հիմա մնացածը = mb, հաշվարկը սկսում ենք այս պահից
            prefs.edit()
                .putLong("remainingAtStart", mb * 1024 * 1024)
                .putLong("startTime", System.currentTimeMillis())
                .putLong("thresholdBytes", 10L * 1024 * 1024)
                .putBoolean("warned", false)
                .apply()
            startForegroundService(Intent(this, GuardService::class.java))
            toast("Հսկողությունը միացված է")
        }

        allow.setOnClickListener {
            // Հանում ենք արգելափակումը, նոր սահմանը՝ 0 (մինչև ամբողջովին վերջանա)
            prefs.edit().putLong("thresholdBytes", 0L).putBoolean("warned", true).apply()
            startService(Intent(this, BlockVpnService::class.java).setAction("STOP"))
            toast("Ինտերնետը թույլատրված է")
        }

        stop.setOnClickListener {
            stopService(Intent(this, GuardService::class.java))
            startService(Intent(this, BlockVpnService::class.java).setAction("STOP"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(context).apply { text = "DataGuard"; textSize = 24f })
            addView(quotaInput); addView(start); addView(allow); addView(stop)
        }
        root.setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(48, insets.systemWindowInsetTop + 48, 48, insets.systemWindowInsetBottom + 48)
            insets
        }
        setContentView(root)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == 1 && resultCode == RESULT_OK) toast("Հիմա նորից սեղմիր «Միացնել»")
    }

    private fun hasUsageAccess(): Boolean {
        val ops = getSystemService(APP_OPS_SERVICE) as AppOpsManager
        return ops.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName
        ) == AppOpsManager.MODE_ALLOWED
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
}
