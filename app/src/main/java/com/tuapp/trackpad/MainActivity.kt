package com.tuapp.trackpad

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("trackpad_prefs", Context.MODE_PRIVATE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 48)
        }

        val title = TextView(this).apply {
            text = "Trackpad Pro (Estilo Quick Cursor)"
            textSize = 22f
            setPadding(0, 0, 0, 24)
        }

        val sensLabel = TextView(this).apply {
            val s = prefs.getFloat("sensitivity", 1.7f)
            text = "Sensibilidad: ${"%.1f".format(s)}x"
            textSize = 15f
        }

        val sensSeek = SeekBar(this).apply {
            max = 35
            progress = ((prefs.getFloat("sensitivity", 1.7f) - 0.5f) * 10f).toInt().coerceIn(0, 35)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = 0.5f + p / 10f
                    sensLabel.text = "Sensibilidad: ${"%.1f".format(v)}x"
                    prefs.edit().putFloat("sensitivity", v).apply()
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        val cbClickOnRelease = CheckBox(this).apply {
            text = "Clic izquierdo al soltar el dedo"
            isChecked = prefs.getBoolean("click_on_release", true)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("click_on_release", checked).apply()
            }
        }

        val cbDoubleTapRight = CheckBox(this).apply {
            text = "Doble toque seguido = Clic derecho (Long Press)"
            isChecked = prefs.getBoolean("double_tap_right", true)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("double_tap_right", checked).apply()
            }
        }

        val btnOverlay = Button(this).apply {
            text = "1. Permiso de Superposición"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                    )
                }
            }
        }

        val btnAccess = Button(this).apply {
            text = "2. Activar Accesibilidad"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val btnStart = Button(this).apply {
            text = "3. Encender Trackpad"
            setOnClickListener {
                if (Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(this@MainActivity, OverlayService::class.java)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        startForegroundService(intent)
                    } else {
                        startService(intent)
                    }
                }
            }
        }

        val btnStop = Button(this).apply {
            text = "Apagar Trackpad"
            setOnClickListener {
                stopService(Intent(this@MainActivity, OverlayService::class.java))
            }
        }

        root.addView(title)
        root.addView(sensLabel)
        root.addView(sensSeek)
        root.addView(cbClickOnRelease)
        root.addView(cbDoubleTapRight)
        root.addView(btnOverlay)
        root.addView(btnAccess)
        root.addView(btnStart)
        root.addView(btnStop)

        setContentView(root)
    }
}
