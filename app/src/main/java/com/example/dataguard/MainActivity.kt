package com.example.dataguard

import android.app.Activity
import android.app.AppOpsManager
import android.app.usage.NetworkStatsManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.VpnService
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private val BG = Color.parseColor("#0F172A")
    private val CARD = Color.parseColor("#1E293B")
    private val GREEN = Color.parseColor("#22C55E")
    private val RED = Color.parseColor("#EF4444")
    private val GRAY = Color.parseColor("#64748B")
    private val TEXT2 = Color.parseColor("#94A3B8")

    private val prefs by lazy { getSharedPreferences("p", MODE_PRIVATE) }
    private lateinit var quotaInput: EditText
    private lateinit var chip: TextView
    private lateinit var bigText: TextView
    private lateinit var subText: TextView
    private lateinit var bar: ProgressBar

    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() { refresh(); handler.postDelayed(this, 3000) }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun shape(color: Int, radius: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

    private fun makeButton(label: String, bg: Int, fg: Int, stroke: Int? = null) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 16f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(fg)
        background = shape(bg, 16, stroke)
        stateListAnimator = null
        layoutParams = LinearLayout.LayoutParams(-1, dp(56)).apply { topMargin = dp(12) }
    }

    private fun label(t: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = t
        textSize = size
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        chip = label("Անջատված", 13f, Color.WHITE, true).apply {
            setPadding(dp(14), dp(6), dp(14), dp(6))
            background = shape(GRAY, 50)
        }
        bigText = label("—", 48f, Color.WHITE, true).apply {
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(16) }
        }
        subText = label("Հսկողությունը անջատված է", 14f, TEXT2)
        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            progressTintList = ColorStateList.valueOf(GREEN)
            progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#334155"))
            layoutParams = LinearLayout.LayoutParams(-1, dp(10)).apply { topMargin = dp(16) }
        }
        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(CARD, 24)
            setPadding(dp(20), dp(20), dp(20), dp(20))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(24) }
            addView(chip); addView(bigText); addView(subText); addView(bar)
        }

        quotaInput = EditText(this).apply {
            hint = "Օր.՝ 500"
            inputType = InputType.TYPE_CLASS_NUMBER
            setTextColor(Color.WHITE)
            setHintTextColor(GRAY)
            textSize = 18f
            background = shape(BG, 14, Color.parseColor("#334155"))
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
        }
        val start = makeButton("Միացնել հսկողությունը", GREEN, Color.parseColor("#052E16"))
        val allow = makeButton("Թույլատրել ինտերնետը", CARD, Color.WHITE, Color.parseColor("#334155"))
        val stop = makeButton("Անջատել հսկողությունը", BG, RED, RED)

        val inputCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(CARD, 24)
            setPadding(dp(20), dp(20), dp(20), dp(20))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(20) }
            addView(label("Քանի՞ MB է մնացել հիմա", 15f, TEXT2))
            addView(quotaInput)
            addView(start)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(label("DataGuard", 30f, Color.WHITE, true))
            addView(label("Ինտերնետի հսկիչ", 15f, TEXT2))
            addView(statusCard)
            addView(inputCard)
            addView(allow)
            addView(stop)
            addView(TextView(context).apply {
                text = "Մնացորդը հաշվվում է քո գրած թվից՝ հեռախոսի mobile data-ի ծախսով։"
                textSize = 12f
                setTextColor(GRAY)
                gravity = Gravity.CENTER
                setPadding(0, dp(20), 0, 0)
            })
        }
        val scroll = ScrollView(this).apply {
            setBackgroundColor(BG)
            clipToPadding = false
            addView(root)
            setOnApplyWindowInsetsListener { v, insets ->
                v.setPadding(dp(20), insets.systemWindowInsetTop + dp(24), dp(20), insets.systemWindowInsetBottom + dp(24))
                insets
            }
        }
        setContentView(scroll)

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

            prefs.edit()
                .putLong("remainingAtStart", mb * 1024 * 1024)
                .putLong("startTime", System.currentTimeMillis())
                .putLong("thresholdBytes", 10L * 1024 * 1024)
                .putBoolean("warned", false)
                .putBoolean("active", true)
                .apply()
            startForegroundService(Intent(this, GuardService::class.java))
            quotaInput.setText("")
            toast("Հսկողությունը միացված է")
            refresh()
        }

        allow.setOnClickListener {
            prefs.edit().putLong("thresholdBytes", 0L).putBoolean("warned", true).apply()
            startService(Intent(this, BlockVpnService::class.java).setAction("STOP"))
            toast("Ինտերնետը թույլատրված է")
            refresh()
        }

        stop.setOnClickListener {
            prefs.edit().putBoolean("active", false).apply()
            stopService(Intent(this, GuardService::class.java))
            startService(Intent(this, BlockVpnService::class.java).setAction("STOP"))
            refresh()
        }
    }

    override fun onResume() { super.onResume(); handler.post(tick) }
    override fun onPause() { handler.removeCallbacks(tick); super.onPause() }

    private fun refresh() {
        if (!prefs.getBoolean("active", false)) {
            setStatus("Անջատված", GRAY)
            bigText.text = "—"
            subText.text = "Հսկողությունը անջատված է"
            bar.progress = 0
            return
        }
        val left: Long? = remainingBytes()
        if (left == null) {
            setStatus("Սխալ", RED)
            bigText.text = "—"
            subText.text = "Տվյալները չեն կարդացվում. ստուգիր Usage access-ը"
            return
        }
        val limit = prefs.getLong("thresholdBytes", 10485760L)
        val initial = maxOf(prefs.getLong("remainingAtStart", 1L), 1L)
        val shown = maxOf(left, 0L)
        bigText.text = fmt(shown)
        bar.progress = minOf(1000L, shown * 1000L / initial).toInt()

        val blocked = minOf(left, limit) == left
        if (blocked) {
            setStatus("Ինտերնետը արգելափակված է", RED)
            bar.progressTintList = ColorStateList.valueOf(RED)
            subText.text = "Սեղմիր «Թույլատրել ինտերնետը»՝ շարունակելու համար"
        } else {
            setStatus("Հսկում է", GREEN)
            bar.progressTintList = ColorStateList.valueOf(GREEN)
            subText.text = "Կանջատի, երբ մնա " + (limit / 1048576L) + " MB"
        }
    }

    private fun setStatus(t: String, color: Int) {
        chip.text = t
        chip.background = shape(color, 50)
    }

    private fun fmt(b: Long): String {
        val mb = b / 1048576.0
        val big = maxOf(mb, 1024.0) == mb
        return if (big) String.format("%.2f GB", mb / 1024.0) else "${mb.toLong()} MB"
    }

    private fun remainingBytes(): Long? = try {
        val start = prefs.getLong("startTime", 0)
        val nsm = getSystemService(NetworkStatsManager::class.java)
        val b = nsm.querySummaryForDevice(ConnectivityManager.TYPE_MOBILE, null, start, System.currentTimeMillis())
        prefs.getLong("remainingAtStart", 0) - (b.rxBytes + b.txBytes)
    } catch (e: Exception) { null }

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
