package com.realme.themeengine.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.realme.themeengine.bridge.RustEngine
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Battery-aware Simulated AOD Overlay for LCD panels (RMX5313 safe).
 * Strictly enforces a short auto-timeout (5-60s) and never keeps the backlight permanently active.
 * Tap anywhere on the overlay to dismiss immediately.
 */
class AodOverlayService : Service() {
    companion object {
        private const val CHANNEL_ID = "rte_aod_sim"
        private const val NOTIF_ID = 4101
        const val EXTRA_PREVIEW_SECONDS = "preview_seconds"

        fun launch(context: Context, timeoutSeconds: Int = 12) {
            val intent = Intent(context, AodOverlayService::class.java)
                .putExtra(EXTRA_PREVIEW_SECONDS, timeoutSeconds.coerceIn(5, 60))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private var windowManager: WindowManager? = null
    private var overlayView: LinearLayout? = null
    private val handler = Handler(Looper.getMainLooper())
    private val dismissRunnable = Runnable { stopSelf() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        startForeground(NOTIF_ID, buildNotification())

        if (!Settings.canDrawOverlays(this)) {
            RustEngine.recordOp("aod", "overlay", false, "Overlay permission not granted")
            stopSelf()
            return START_NOT_STICKY
        }

        val timeoutSec = (intent?.getIntExtra(EXTRA_PREVIEW_SECONDS, 12) ?: 12).coerceIn(5, 60)
        val aodCfg = loadAodConfig()
        showOverlay(aodCfg, timeoutSec)
        return START_NOT_STICKY
    }

    private fun loadAodConfig(): JSONObject {
        val res = RustEngine.getModules()
        return if (res.ok && res.dataJson.isNotBlank()) {
            JSONObject(res.dataJson).optJSONObject("aod") ?: JSONObject()
        } else JSONObject()
    }

    private fun showOverlay(cfg: JSONObject, timeoutSec: Int) {
        removeOverlay()
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val clockColor = try {
            Color.parseColor(cfg.optString("clock_color", "#4ADE80"))
        } catch (_: Exception) {
            Color.parseColor("#4ADE80")
        }
        val showDate = cfg.optBoolean("show_date", true)
        val showBattery = cfg.optBoolean("show_battery", true)
        val clockStyle = cfg.optString("clock_style", "digital")

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#EE000000"))
            setPadding(48, 96, 48, 96)
            setOnClickListener { stopSelf() }
        }

        val now = Date()
        val timeFmt = SimpleDateFormat(if (clockStyle == "stacked") "HH\nmm" else "HH:mm", Locale.getDefault())
        val dateFmt = SimpleDateFormat("EEEE, MMM d", Locale.getDefault())

        val clockText = TextView(this).apply {
            text = timeFmt.format(now)
            textSize = if (clockStyle == "minimal") 56f else 72f
            setTextColor(clockColor)
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        }
        container.addView(clockText)

        if (showDate) {
            val dateText = TextView(this).apply {
                text = dateFmt.format(now)
                textSize = 18f
                setTextColor(Color.parseColor("#B0BEC5"))
                gravity = Gravity.CENTER
                setPadding(0, 16, 0, 8)
            }
            container.addView(dateText)
        }

        if (showBattery) {
            val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            val battText = TextView(this).apply {
                text = if (pct in 0..100) "Battery $pct%" else "Battery --"
                textSize = 14f
                setTextColor(Color.parseColor("#8B949E"))
                gravity = Gravity.CENTER
                setPadding(0, 8, 0, 24)
            }
            container.addView(battText)
        }

        val hintText = TextView(this).apply {
            text = "Simulated AOD (LCD-safe) • Auto-closes in ${timeoutSec}s • Tap to dismiss"
            textSize = 12f
            setTextColor(Color.parseColor("#546E7A"))
            gravity = Gravity.CENTER
        }
        container.addView(hintText)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )

        wm.addView(container, params)
        overlayView = container
        handler.removeCallbacks(dismissRunnable)
        handler.postDelayed(dismissRunnable, timeoutSec * 1000L)
        RustEngine.recordOp("aod", "sim_start", true, "Launched simulated AOD for ${timeoutSec}s")
    }

    private fun removeOverlay() {
        handler.removeCallbacks(dismissRunnable)
        overlayView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {
            }
        }
        overlayView = null
    }

    override fun onDestroy() {
        removeOverlay()
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Simulated AOD",
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("RTE Simulated AOD Active")
            .setContentText("LCD-safe ambient overlay with auto-timeout")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setOngoing(true)
            .build()
    }
}
