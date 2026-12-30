package com.mlbbopt.a55.overlay

import android.annotation.SuppressLint
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import com.mlbbopt.a55.core.DeviceTelemetry
import com.mlbbopt.a55.core.PrefsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

class FloatingThermalService : Service() {

    companion object {
        private val _isRunning = MutableStateFlow(false)
        val isRunning = _isRunning.asStateFlow()
    }

    private lateinit var windowManager: WindowManager
    private var pillView: TextView? = null
    private val handler = Handler(Looper.getMainLooper())

    private val updateRunnable = object : Runnable {
        override fun run() {
            updatePill()
            handler.postDelayed(this, 2000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate() {
        super.onCreate()
        _isRunning.value = true
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val density = resources.displayMetrics.density
        val padH = (12 * density).toInt()
        val padV = (6 * density).toInt()

        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 20 * density
            setColor(Color.argb(215, 13, 17, 23))
            setStroke((1 * density).toInt(), Color.argb(140, 0, 229, 255))
        }

        val textView = TextView(this).apply {
            background = bg
            setPadding(padH, padV, padH, padV)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(Color.WHITE)
            text = "--.-°C | --%"
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (16 * density).toInt()
            y = (80 * density).toInt()
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var lastTapTime = 0L

        textView.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - initialTouchX).toInt()
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    windowManager.updateViewLayout(textView, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val moved = abs(event.rawX - initialTouchX) > 10 || abs(event.rawY - initialTouchY) > 10
                    if (!moved) {
                        val now = System.currentTimeMillis()
                        if (now - lastTapTime < 350L) {
                            PrefsStore(this).overlayEnabled = false
                            stopSelf()
                        }
                        lastTapTime = now
                    }
                    true
                }
                else -> false
            }
        }

        pillView = textView
        windowManager.addView(textView, params)
        handler.post(updateRunnable)
    }

    private fun updatePill() {
        val tv = pillView ?: return
        val snap = DeviceTelemetry.read(this)
        val color = when {
            snap.tempC < 39f -> Color.rgb(34, 197, 94)
            snap.tempC <= 42f -> Color.rgb(245, 158, 11)
            else -> Color.rgb(239, 68, 68)
        }
        tv.setTextColor(color)
        tv.text = String.format("%.1f°C | %d%%", snap.tempC, snap.batteryLevel)
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(updateRunnable)
        pillView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Throwable) {
            }
        }
        pillView = null
        _isRunning.value = false
    }
}
