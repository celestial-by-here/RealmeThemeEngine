package com.realme.themeengine.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.realme.themeengine.bridge.RustEngine

/**
 * Independent floating Control Center overlay.
 * Provides real media volume control and direct system settings shortcuts without
 * modifying protected SystemUI partitions.
 */
class ControlCenterOverlayService : Service() {
    companion object {
        private const val CHANNEL_ID = "rte_control_center"
        private const val NOTIF_ID = 4102

        fun launch(context: Context) {
            val intent = Intent(context, ControlCenterOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private var windowManager: WindowManager? = null
    private var panelView: LinearLayout? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        startForeground(NOTIF_ID, buildNotification())

        if (!Settings.canDrawOverlays(this)) {
            RustEngine.recordOp("control_center", "overlay", false, "Overlay permission missing")
            stopSelf()
            return START_NOT_STICKY
        }

        showPanel()
        return START_NOT_STICKY
    }

    private fun showPanel() {
        removePanel()
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        windowManager = wm

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val bg = GradientDrawable().apply {
                setColor(Color.parseColor("#EB151B23"))
                cornerRadius = 40f
                setStroke(2, Color.parseColor("#2A3544"))
            }
            background = bg
            setPadding(40, 36, 40, 36)
        }

        val title = TextView(this).apply {
            text = "RTE Control Center"
            textSize = 18f
            setTextColor(Color.parseColor("#F0F6FC"))
            setPadding(0, 0, 0, 20)
        }
        root.addView(title)

        val volLabel = TextView(this).apply {
            text = "Media Volume"
            textSize = 13f
            setTextColor(Color.parseColor("#8B949E"))
        }
        root.addView(volLabel)

        val maxVol = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val curVol = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val volBar = SeekBar(this).apply {
            max = maxVol
            progress = curVol
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) {
                        audio.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0)
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(volBar)

        val shortcutRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 24, 0, 16)
        }
        listOf(
            "Wi-Fi" to Settings.ACTION_WIFI_SETTINGS,
            "Display" to Settings.ACTION_DISPLAY_SETTINGS,
            "Sound" to Settings.ACTION_SOUND_SETTINGS
        ).forEach { (label, action) ->
            val btn = Button(this).apply {
                text = label
                setTextColor(Color.parseColor("#F0F6FC"))
                setBackgroundColor(Color.parseColor("#212B36"))
                setOnClickListener {
                    startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    stopSelf()
                }
            }
            shortcutRow.addView(btn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(6, 0, 6, 0)
            })
        }
        root.addView(shortcutRow)

        val closeBtn = Button(this).apply {
            text = "Close Panel"
            setTextColor(Color.parseColor("#0B0F14"))
            setBackgroundColor(Color.parseColor("#4ADE80"))
            setOnClickListener { stopSelf() }
        }
        root.addView(closeBtn)

        val params = WindowManager.LayoutParams(
            (resources.displayMetrics.widthPixels * 0.9f).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 120
        }

        wm.addView(root, params)
        panelView = root
        RustEngine.recordOp("control_center", "overlay_open", true, "Opened independent control center")
    }

    private fun removePanel() {
        panelView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {
            }
        }
        panelView = null
    }

    override fun onDestroy() {
        removePanel()
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Control Center", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("RTE Control Center Active")
            .setSmallIcon(android.R.drawable.ic_menu_preferences)
            .setOngoing(true)
            .build()
    }
}
