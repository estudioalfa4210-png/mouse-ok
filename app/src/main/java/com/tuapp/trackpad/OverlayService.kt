package com.tuapp.trackpad

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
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
    private lateinit var prefs: SharedPreferences
    private lateinit var cursorView: TextView
    private lateinit var cursorParams: WindowManager.LayoutParams
    private lateinit var panelView: LinearLayout
    private lateinit var panelParams: WindowManager.LayoutParams
    private lateinit var bodyContainer: LinearLayout
    private lateinit var btnRow: LinearLayout

    private var screenW = 1080
    private var screenH = 2400
    private var cursorX = 540f
    private var cursorY = 1200f
    private var isDragging = false
    private var isMinimized = false
    private var savedW = 680
    private var savedH = 440

    override fun onBind(intent: Intent?): IBinder? = null

    private fun vibrate(ms: Long = 18L) {
        if (!prefs.getBoolean("haptic_enabled", true)) return
        val v = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(ms)
        }
    }

    override fun onCreate() {
        super.onCreate()
        startInForeground()

        prefs = getSharedPreferences("trackpad_prefs", Context.MODE_PRIVATE)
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

        // Cursor flotante
        cursorView = TextView(this).apply {
            text = "↖"
            textSize = 26f
            setTextColor(Color.WHITE)
            setShadowLayer(6f, 1f, 1f, Color.BLACK)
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

        // Panel principal
        val alphaPct = prefs.getInt("opacity", 92).coerceIn(40, 100)
        val alphaByte = (alphaPct * 255) / 100
        panelView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.argb(alphaByte, 18, 20, 26))
                cornerRadius = 32f
                setStroke(2, Color.parseColor("#55FFFFFF"))
            }
        }

        savedW = (screenW * 0.68f).toInt().coerceAtLeast(480)
        savedH = (screenH * 0.27f).toInt().coerceAtLeast(380)

        panelParams = WindowManager.LayoutParams(
            savedW,
            savedH,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (screenW - savedW) / 2
            y = screenH - savedH - 110
        }

        // Barra superior (mover + minimizar + cerrar)
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(22, 12, 14, 12)
            setBackgroundColor(Color.parseColor("#1FFFFFFF"))
        }
        val title = TextView(this).apply {
            text = "⠿ Trackpad Pro"
            setTextColor(Color.WHITE)
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnMin = TextView(this).apply {
            text = "—"
            setTextColor(Color.WHITE)
            textSize = 16f
            setPadding(18, 0, 18, 0)
        }
        val btnClose = TextView(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#F87171"))
            textSize = 15f
            setPadding(14, 0, 8, 0)
            setOnClickListener {
                vibrate(25L)
                stopSelf()
            }
        }
        header.addView(title)
        header.addView(btnMin)
        header.addView(btnClose)
        setupMovePanel(header)

        // Cuerpo (trackpad + botones)
        bodyContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        val pad = View(this).apply {
            setBackgroundColor(Color.parseColor("#0DFFFFFF"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        setupPadGestures(pad)

        btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(10, 8, 10, 10)
            visibility = if (prefs.getBoolean("show_buttons", true)) View.VISIBLE else View.GONE
        }

        fun styleBtn(label: String, bgHex: String): Button {
            return Button(this).apply {
                text = label
                isAllCaps = false
                setTextColor(Color.WHITE)
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(bgHex))
                    cornerRadius = 18f
                }
            }
        }

        val btnLeft = styleBtn("IZQ", "#2A2F3D").apply {
            layoutParams = LinearLayout.LayoutParams(0, 96, 1f).apply { marginEnd = 6 }
            setOnClickListener {
                vibrate(14L)
                if (isDragging) toggleDrag(this)
                else MouseAccessibilityService.instance?.click(cursorX, cursorY)
            }
        }

        val btnLock = styleBtn("🔒", "#3B3F4D").apply {
            layoutParams = LinearLayout.LayoutParams(124, 96).apply { marginEnd = 6 }
            setOnClickListener {
                vibrate(28L)
                toggleDrag(this)
            }
        }

        val btnRight = styleBtn("DER", "#2A2F3D").apply {
            layoutParams = LinearLayout.LayoutParams(0, 96, 1f).apply { marginEnd = 6 }
            setOnClickListener {
                vibrate(22L)
                MouseAccessibilityService.instance?.longPress(cursorX, cursorY)
            }
        }

        val resizeGrip = TextView(this).apply {
            text = "◢"
            setTextColor(Color.parseColor("#B0FFFFFF"))
            textSize = 18f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(68, 96)
        }
        setupResizePanel(resizeGrip)

        btnRow.addView(btnLeft)
        btnRow.addView(btnLock)
        btnRow.addView(btnRight)
        btnRow.addView(resizeGrip)

        bodyContainer.addView(pad)
        bodyContainer.addView(btnRow)

        panelView.addView(header)
        panelView.addView(bodyContainer)

        btnMin.setOnClickListener {
            vibrate(15L)
            isMinimized = !isMinimized
            if (isMinimized) {
                savedW = panelParams.width
                savedH = panelParams.height
                bodyContainer.visibility = View.GONE
                cursorView.visibility = View.GONE
                panelParams.width = 280
                panelParams.height = WindowManager.LayoutParams.WRAP_CONTENT
                btnMin.text = "+"
            } else {
                bodyContainer.visibility = View.VISIBLE
                cursorView.visibility = View.VISIBLE
                panelParams.width = savedW
                panelParams.height = savedH
                btnMin.text = "—"
            }
            wm.updateViewLayout(panelView, panelParams)
        }

        wm.addView(panelView, panelParams)
    }

    private fun toggleDrag(btn: Button) {
        val svc = MouseAccessibilityService.instance ?: return
        if (!isDragging) {
            isDragging = true
            btn.background = GradientDrawable().apply {
                setColor(Color.parseColor("#D97706"))
                cornerRadius = 18f
            }
            cursorView.setTextColor(Color.parseColor("#F59E0B"))
            svc.startDrag(cursorX, cursorY)
        } else {
            isDragging = false
            btn.background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3F4D"))
                cornerRadius = 18f
            }
            cursorView.setTextColor(Color.WHITE)
            svc.endDrag(cursorX, cursorY)
        }
    }

    private fun setupPadGestures(pad: View) {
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
                        vibrate(24L)
                        MouseAccessibilityService.instance?.longPress(cursorX, cursorY)
                        lastTapTime = 0L
                    } else if (clickOnRelease && !isDragging) {
                        vibrate(12L)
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
        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0
        handle.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    sx = e.rawX; sy = e.rawY; ox = panelParams.x; oy = panelParams.y; true
                }
                MotionEvent.ACTION_MOVE -> {
                    panelParams.x = (ox + (e.rawX - sx)).toInt().coerceIn(0, screenW - panelParams.width)
                    panelParams.y = (oy + (e.rawY - sy)).toInt().coerceIn(0, screenH - panelParams.height)
                    wm.updateViewLayout(panelView, panelParams); true
                }
                else -> false
            }
        }
    }

    private fun setupResizePanel(grip: View) {
        var sx = 0f; var sy = 0f; var ow = 0; var oh = 0
        grip.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    sx = e.rawX; sy = e.rawY; ow = panelParams.width; oh = panelParams.height; true
                }
                MotionEvent.ACTION_MOVE -> {
                    panelParams.width = (ow + (e.rawX - sx)).toInt().coerceIn(360, screenW)
                    panelParams.height = (oh + (e.rawY - sy)).toInt().coerceIn(280, (screenH * 0.7f).toInt())
                    wm.updateViewLayout(panelView, panelParams); true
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
