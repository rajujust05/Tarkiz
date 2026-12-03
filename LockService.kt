package com.tarkiz.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Calendar

class LockService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var wm: WindowManager
    private var overlay: View? = null
    private var titleView: TextView? = null
    private var timeView: TextView? = null
    private var pausedUntil = 0L

    private val tick = object : Runnable {
        override fun run() {
            try {
                evaluate()
            } catch (_: Exception) {
            }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH, "Focus Lock", NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, CH)
            .setContentTitle("Tarkiz চালু আছে")
            .setContentText("শিডিউল অনুযায়ী ফোন লক হবে")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
        handler.post(tick)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        hide()
        super.onDestroy()
    }

    private fun evaluate() {
        val now = Calendar.getInstance()
        val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val nowSec = nowMin * 60 + now.get(Calendar.SECOND)

        val active = Store.load(this).filter { it.enabled && it.isActive(nowMin) }
        val shouldLock = Store.isMasterOn(this) &&
            Settings.canDrawOverlays(this) &&
            active.isNotEmpty() &&
            System.currentTimeMillis() >= pausedUntil

        if (shouldLock) {
            val s = active.maxBy { it.remainingSec(nowSec) }
            show(s.name, s.remainingSec(nowSec))
        } else {
            hide()
        }
    }

    private fun show(name: String, remaining: Int) {
        if (overlay == null) buildOverlay()
        titleView?.text = "🔒 $name"
        val h = remaining / 3600
        val m = (remaining % 3600) / 60
        val s = remaining % 60
        timeView?.text = String.format("%02d:%02d:%02d", h, m, s)
    }

    private fun buildOverlay() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#0F172A"))
            setPadding(48, 48, 48, 48)
            isClickable = true
        }
        val title = TextView(this).apply {
            textSize = 24f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        val time = TextView(this).apply {
            textSize = 48f
            setTextColor(Color.parseColor("#38BDF8"))
            gravity = Gravity.CENTER
            setPadding(0, 32, 0, 32)
        }
        val msg = TextView(this).apply {
            text = "ফোন এখন লক করা আছে। সময় শেষ হলে নিজে থেকেই খুলে যাবে।"
            textSize = 16f
            setTextColor(Color.parseColor("#CBD5E1"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 64)
        }
        val emergency = Button(this).apply {
            text = "জরুরি কল (৯৯৯)"
            setOnClickListener {
                // নিরাপত্তার জন্য: জরুরি কলের সময় ২ মিনিট লক বিরতি
                pausedUntil = System.currentTimeMillis() + 120_000
                val i = Intent(Intent.ACTION_DIAL, Uri.parse("tel:999"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                this@LockService.startActivity(i)
                hide()
            }
        }
        root.addView(title)
        root.addView(time)
        root.addView(msg)
        root.addView(emergency)

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.OPAQUE
        )
        wm.addView(root, lp)
        overlay = root
        titleView = title
        timeView = time
    }

    private fun hide() {
        overlay?.let {
            try {
                wm.removeView(it)
            } catch (_: Exception) {
            }
        }
        overlay = null
        titleView = null
        timeView = null
    }

    companion object {
        private const val CH = "focuslock_channel"
    }
}
