package com.tuapp.trackpad

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var overlayStatus: TextView
    private lateinit var accessStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("trackpad_prefs", Context.MODE_PRIVATE)

        val bg = Color.parseColor("#0B0D12")
        val cardBg = Color.parseColor("#161922")
        val accent = Color.parseColor("#3B82F6")
        val textPrimary = Color.parseColor("#F8FAFC")
        val textMuted = Color.parseColor("#94A3B8")

        val scroll = ScrollView(this).apply {
            setBackgroundColor(bg)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 56, 40, 64)
        }

        // Encabezado
        val headerTitle = TextView(this).apply {
            text = "Trackpad Pro"
            textSize = 28f
            setTypeface(null, Typeface.BOLD)
            setTextColor(textPrimary)
        }
        val headerSub = TextView(this).apply {
            text = "Control de precisión con gestos, vibración y panel personalizable"
            textSize = 13f
            setTextColor(textMuted)
            setPadding(0, 6, 0, 28)
        }
        root.addView(headerTitle)
        root.addView(headerSub)

        // Helper de tarjeta
        fun makeCard(title: String): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(32, 28, 32, 28)
                background = GradientDrawable().apply {
                    setColor(cardBg)
                    cornerRadius = 32f
                    setStroke(2, Color.parseColor("#232836"))
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 24 }

                addView(TextView(this@MainActivity).apply {
                    text = title
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(accent)
                    setPadding(0, 0, 0, 16)
                })
            }
        }

        fun makeButton(label: String, bgColor: Int, onClick: () -> Unit): Button {
            return Button(this).apply {
                text = label
                isAllCaps = false
                setTextColor(Color.WHITE)
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply {
                    setColor(bgColor)
                    cornerRadius = 22f
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    116
                ).apply { bottomMargin = 14 }
                setOnClickListener { onClick() }
            }
        }

        fun makeSwitch(label: String, key: String, default: Boolean): Switch {
            return Switch(this).apply {
                text = label
                textSize = 14f
                setTextColor(textPrimary)
                isChecked = prefs.getBoolean(key, default)
                setPadding(0, 12, 0, 12)
                setOnCheckedChangeListener { _, checked ->
                    prefs.edit().putBoolean(key, checked).apply()
                }
            }
        }

        // Tarjeta 1: Estado y Permisos
        val cardPerms = makeCard("ESTADO Y PERMISOS")
        overlayStatus = TextView(this).apply { textSize = 13f; setPadding(0, 0, 0, 8) }
        accessStatus = TextView(this).apply { textSize = 13f; setPadding(0, 0, 0, 18) }
        cardPerms.addView(overlayStatus)
        cardPerms.addView(accessStatus)

        cardPerms.addView(makeButton("Configurar Superposición", Color.parseColor("#252B3B")) {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
        })
        cardPerms.addView(makeButton("Configurar Accesibilidad", Color.parseColor("#252B3B")) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(cardPerms)

        // Tarjeta 2: Precisión y Apariencia
        val cardTune = makeCard("PRECISIÓN Y APARIENCIA")

        val sensVal = prefs.getFloat("sensitivity", 1.7f)
        val sensLabel = TextView(this).apply {
            text = "Sensibilidad del cursor: ${"%.1f".format(sensVal)}x"
            setTextColor(textPrimary)
            textSize = 14f
        }
        val sensSeek = SeekBar(this).apply {
            max = 35
            progress = ((sensVal - 0.5f) * 10f).toInt().coerceIn(0, 35)
            setPadding(0, 8, 0, 20)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = 0.5f + p / 10f
                    sensLabel.text = "Sensibilidad del cursor: ${"%.1f".format(v)}x"
                    prefs.edit().putFloat("sensitivity", v).apply()
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        val alphaVal = prefs.getInt("opacity", 92)
        val alphaLabel = TextView(this).apply {
            text = "Opacidad del panel: $alphaVal%"
            setTextColor(textPrimary)
            textSize = 14f
        }
        val alphaSeek = SeekBar(this).apply {
            max = 60
            progress = (alphaVal - 40).coerceIn(0, 60)
            setPadding(0, 8, 0, 12)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = 40 + p
                    alphaLabel.text = "Opacidad del panel: $v%"
                    prefs.edit().putInt("opacity", v).apply()
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        cardTune.addView(sensLabel)
        cardTune.addView(sensSeek)
        cardTune.addView(alphaLabel)
        cardTune.addView(alphaSeek)
        root.addView(cardTune)

        // Tarjeta 3: Gestos y Vibración
        val cardGestures = makeCard("GESTOS Y VIBRACIÓN")
        cardGestures.addView(makeSwitch("Vibración háptica en clics y arrastre", "haptic_enabled", true))
        cardGestures.addView(makeSwitch("Clic izquierdo al soltar el dedo", "click_on_release", true))
        cardGestures.addView(makeSwitch("Doble toque = Clic derecho (Long Press)", "double_tap_right", true))
        cardGestures.addView(makeSwitch("Mostrar botones (IZQ / 🔒 / DER)", "show_buttons", true))
        root.addView(cardGestures)

        // Controles principales
        val btnStart = makeButton("ENCENDER TRACKPAD PRO", Color.parseColor("#2563EB")) {
            if (Settings.canDrawOverlays(this)) {
                val intent = Intent(this, OverlayService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent)
                else startService(intent)
            }
        }
        val btnStop = makeButton("APAGAR TRACKPAD", Color.parseColor("#DC2626")) {
            stopService(Intent(this, OverlayService::class.java))
        }
        root.addView(btnStart)
        root.addView(btnStop)

        scroll.addView(root)
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        val hasOverlay = Settings.canDrawOverlays(this)
        val hasAccess = MouseAccessibilityService.instance != null

        overlayStatus.text = if (hasOverlay) "● Superposición: ACTIVA" else "○ Superposición: PENDIENTE"
        overlayStatus.setTextColor(if (hasOverlay) Color.parseColor("#22C55E") else Color.parseColor("#F59E0B"))

        accessStatus.text = if (hasAccess) "● Accesibilidad: ACTIVA" else "○ Accesibilidad: PENDIENTE"
        accessStatus.setTextColor(if (hasAccess) Color.parseColor("#22C55E") else Color.parseColor("#F59E0B"))
    }
}
