package com.tuapp.trackpad

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var cursorView: TextView
    private lateinit var cursorParams: WindowManager.LayoutParams
    private lateinit var panelView: LinearLayout
    private lateinit var panelParams: WindowManager.LayoutParams

    private var screenW = 1080
    private var screenH = 2400
    private var cursorX = 540f
    private var cursorY = 1200f
    private var isDragging = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startInForeground()

        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(dm)
        screenW = dm.widthPixels
        screenH = dm.heightPixels
        cursorX = screenW / 2f
        cursorY = screenH / 2f

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        cursorView = TextView(this).apply {
            text = "↖"
            textSize = 26f
            setTextColor(Color.WHITE)
            setShadowLayer(4f, 1f, 1f, Color.BLACK)
        }
        cursorParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = cursorX.toInt()
            y = cursorY.toInt()
        }
        wm.addView(cursorView, cursorParams)

        panelView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E6141418"))
                cornerRadius = 28f
                setStroke(2, Color.parseColor("#44FFFFFF"))
            }
        }

        val initialW = (screenW * 0.65f).toInt().coerceAtLeast(480)
        val initialH = (screenH * 0.25f).toInt().coerceAtLeast(380)

        panelParams = WindowManager.LayoutParams(
            initialW,
            initialH,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (screenW - initialW) / 2
            y = screenH - initialH - 120
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(20, 12, 16, 12)
            setBackgroundColor(Color.parseColor("#22FFFFFF"))
        }
        val title = TextView(this).apply {
            text = "⠿ Quick Trackpad"
            setTextColor(Color.WHITE)
            textSize = 12f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnClose = TextView(this).apply {
            text = "✕"
            setTextColor(Color.WHITE)
            textSize = 15f
            setPadding(16, 0, 8, 0)
            setOnClickListener { stopSelf() }
        }
        header.addView(title)
        header.addView(btnClose)
        setupMovePanel(header)

        val pad = View(this).apply {
            setBackgroundColor(Color.parseColor("#11FFFFFF"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        setupPadGestures(pad)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(10, 8, 10, 8)
        }

        val btnLeft = Button(this).apply {
            text = "IZQ"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#2E313A"))
            layoutParams = LinearLayout.LayoutParams(0, 96, 1f).apply { marginEnd = 6 }
            setOnClickListener {
                if (isDragging) toggleDrag(this)
                else MouseAccessibilityService.instance?.click(cursorX, cursorY)
            }
        }

        val btnLock = Button(this).apply {
            text = "🔒"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#3F3F46"))
            layoutParams = LinearLayout.LayoutParams(120, 96).apply { marginEnd = 6 }
            setOnClickListener { toggleDrag(this) }
        }

        val btnRight = Button(this).apply {
            text = "DER"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#2E313A"))
            layoutParams = LinearLayout.LayoutParams(0, 96, 1f).apply { marginEnd = 6 }
            setOnClickListener {
                MouseAccessibilityService.instance?.longPress(cursorX, cursorY)
            }
        }

        val resizeGrip = TextView(this).apply {
            text = "◢"
            setTextColor(Color.parseColor("#AAFFFFFF"))
            textSize = 18f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(72, 96)
        }
        setupResizePanel(resizeGrip)

        btnRow.addView(btnLeft)
        btnRow.addView(btnLock)
        btnRow.addView(btnRight)
        btnRow.addView(resizeGrip)

        panelView.addView(header)
        panelView.addView(pad)
        panelView.addView(btnRow)

        wm.addView(panelView, panelParams)
    }

    private fun toggleDrag(btn: Button) {
        val svc = MouseAccessibilityService.instance ?: return
        if (!isDragging) {
            isDragging = true
            btn.setBackgroundColor(Color.parseColor("#D97706"))
            cursorView.setTextColor(Color.parseColor("#F59E0B"))
            svc.startDrag(cursorX, cursorY)
        } else {
            isDragging = false
            btn.setBackgroundColor(Color.parseColor("#3F3F46"))
            cursorView.setTextColor(Color.WHITE)
            svc.endDrag(cursorX, cursorY)
        }
    }

    private fun setupPadGestures(pad: View) {
        val prefs = getSharedPreferences("trackpad_prefs", Context.MODE_PRIVATE)
        var lastX = 0f
        var lastY = 0f
        var lastTapTime = 0L
        var moved = false

        pad.setOnTouchListener { _, event ->
            val sens = prefs.getFloat("sensitivity", 1.7f)
            val clickOnRelease = prefs.getBoolean("click_on_release", true)
            val doubleTapRight = prefs.getBoolean("double_tap_right", true)

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastX = event.rawX
                    lastY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - lastX) * sens
                    val dy = (event.rawY - lastY) * sens
                    lastX = event.rawX
                    lastY = event.rawY
                    if (abs(dx) > 1f || abs(dy) > 1f) moved = true

                    cursorX = (cursorX + dx).coerceIn(0f, screenW - 1f)
                    cursorY = (cursorY + dy).coerceIn(0f, screenH - 1f)
                    cursorParams.x = cursorX.toInt()
                    cursorParams.y = cursorY.toInt()
                    wm.updateViewLayout(cursorView, cursorParams)

                    if (isDragging) {
                        MouseAccessibilityService.instance?.moveDrag(cursorX, cursorY)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val now = System.currentTimeMillis()
                    if (!moved && doubleTapRight && (now - lastTapTime) < 280L) {
                        MouseAccessibilityService.instance?.longPress(cursorX, cursorY)
                        lastTapTime = 0L
                    } else if (clickOnRelease && !isDragging) {
                        MouseAccessibilityService.instance?.click(cursorX, cursorY)
                        lastTapTime = now
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun setupMovePanel(handle: View) {
        var sx = 0f
        var sy = 0f
        var ox = 0
        var oy = 0
        handle.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    sx = e.rawX; sy = e.rawY
                    ox = panelParams.x; oy = panelParams.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    panelParams.x = (ox + (e.rawX - sx)).toInt().coerceIn(0, screenW - panelParams.width)
                    panelParams.y = (oy + (e.rawY - sy)).toInt().coerceIn(0, screenH - panelParams.height)
                    wm.updateViewLayout(panelView, panelParams)
                    true
                }
                else -> false
            }
        }
    }

    private fun setupResizePanel(grip: View) {
        var sx = 0f
        var sy = 0f
        var ow = 0
        var oh = 0
        grip.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    sx = e.rawX; sy = e.rawY
                    ow = panelParams.width; oh = panelParams.height
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    panelParams.width = (ow + (e.rawX - sx)).toInt().coerceIn(360, screenW)
                    panelParams.height = (oh + (e.rawY - sy)).toInt().coerceIn(280, (screenH * 0.7f).toInt())
                    wm.updateViewLayout(panelView, panelParams)
                    true
                }
                else -> false
            }
        }
    }

    private fun startInForeground() {
        val chId = "trackpad_pro_ch"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(chId, "Trackpad Pro", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
            val notif = Notification.Builder(this, chId)
                .setContentTitle("Trackpad Pro activo")
                .setContentText("Control flotante en ejecución")
                .setSmallIcon(android.R.drawable.ic_menu_compass)
                .build()
            startForeground(1, notif)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::panelView.isInitialized) wm.removeView(panelView)
        if (::cursorView.isInitialized) wm.removeView(cursorView)
    }
}
