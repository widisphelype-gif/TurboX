package com.turbox.optimizer

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import java.util.Locale

class FloatingCounterService : Service() {
    private lateinit var windowManager: WindowManager
    private var counterView: TextView? = null
    private val handler = Handler(Looper.getMainLooper())
    private var startedAt = 0L

    private val update = object : Runnable {
        override fun run() {
            val elapsed = ((System.currentTimeMillis() - startedAt) / 1000).toInt()
            val minutes = elapsed / 60
            val seconds = elapsed % 60
            val refresh = try {
                val display = windowManager.defaultDisplay
                display.refreshRate.toInt()
            } catch (_: Exception) { 0 }
            counterView?.text = String.format(Locale.getDefault(), "TurboX  %02d:%02d  |  Tela: %d Hz", minutes, seconds, refresh)
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        startedAt = System.currentTimeMillis()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val view = TextView(this).apply {
            text = "TurboX"
            textSize = 13f
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundColor(0xDD171717.toInt())
            setPadding(18, 12, 18, 12)
        }
        counterView = view
        val type = if (android.os.Build.VERSION.SDK_INT >= 26)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.END; x = 16; y = 120 }
        windowManager.addView(view, params)
        handler.post(update)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        handler.removeCallbacks(update)
        counterView?.let { windowManager.removeView(it) }
        counterView = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}