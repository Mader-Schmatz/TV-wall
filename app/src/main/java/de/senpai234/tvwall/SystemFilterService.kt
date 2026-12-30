package de.senpai234.tvwall

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Colour filter (warm to red), brightness and sleep timer over the whole TV: home screen,
 * other apps, menus.
 *
 * An accessibility overlay, so the system keeps it running without the app being open. It
 * reads nothing from the screen and handles no keys. The system can only lay a translucent
 * layer over other apps, not recolour them, so this works like tinted glass: blue is cut,
 * but not removed as completely as by the wallpaper's own filter.
 */
class SystemFilterService : AccessibilityService() {

    private var overlay: FilterView? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    /** Extra darkness of the sleep timer, 0..1. */
    private val fade = MutableStateFlow(0f)
    private var receiving = false
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            (application as TvWallApp).sleepTimer.stop()
        }
    }

    override fun onServiceConnected() {
        val view = FilterView(this)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        )
        (getSystemService(WINDOW_SERVICE) as WindowManager).addView(view, params)
        overlay = view
        // Follows the settings live, so changes show at once. With a timer it also watches the clock.
        val app = application as TvWallApp
        scope.launch {
            combine(app.settings.values, app.filterPreview, fade) { s, preview, dark -> Triple(s, preview, dark) }
                .collectLatest { (s, preview, dark) ->
                    while (true) {
                        val on = s.sysFilter && (preview || Schedule.filterDue(s))
                        view.set(
                            // The sleep timer darkens what brightness the filter leaves.
                            dim = 1f - (1f - if (on) s.sysDimPercent / 100f else 0f) * (1f - dark),
                            tone = s.sysTonePercent / 100f,
                            strength = if (on) s.sysRedPercent / 100f else 0f,
                        )
                        if (!s.sysFilter || !s.sysTimer) break
                        delay(Schedule.CHECK_MS)
                    }
                }
        }
        scope.launch { app.sleepTimer.endAt.collectLatest { if (it == null) fade.value = 0f else runSleepTimer(app, it) } }
        // Standby by remote or by the timer itself ends the timer, so it cannot go off after waking up.
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
        receiving = true
    }

    /** Darkens the picture towards [endAt], then standby. Cancelled when the timer changes. */
    private suspend fun runSleepTimer(app: TvWallApp, endAt: Long) {
        // Ended long ago without this service (e.g. unlocked only later): no surprise standby now.
        if (System.currentTimeMillis() - endAt > STALE_MS) {
            app.sleepTimer.stop()
            return
        }
        while (true) {
            val left = endAt - System.currentTimeMillis()
            if (left <= 0) break
            val fadeMs = app.settings.values.value.sleepFadeMinutes * 60_000f
            fade.value = (1f - left / fadeMs).coerceIn(0f, 1f) * SleepTimer.MAX_FADE
            delay(1_000)
        }
        fade.value = SleepTimer.MAX_FADE
        // "Lock screen" is the only way for an app to send the device to sleep (Android 9+).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        delay(STANDBY_WAIT_MS)
        // Still here: no standby. Home at least stops the running app; the picture stays dark a
        // while, then the TV's own screensaver and sleep times take over.
        app.sleepTimer.standbyFailed()
        performGlobalAction(GLOBAL_ACTION_HOME)
        delay(DARK_AFTER_FAILURE_MS)
        app.sleepTimer.stop()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        scope.cancel()
        if (receiving) unregisterReceiver(screenOff)
        receiving = false
        overlay?.let { (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(it) }
        overlay = null
        super.onDestroy()
    }

    private companion object {
        const val STALE_MS = 30_000L
        const val STANDBY_WAIT_MS = 15_000L
        const val DARK_AFTER_FAILURE_MS = 5 * 60_000L
    }

    /** Colour layer first, then black for the brightness. */
    private class FilterView(context: Context) : View(context) {
        private var dim = 0f
        private var tone = 0f
        private var strength = 0f

        fun set(dim: Float, tone: Float, strength: Float) {
            if (dim == this.dim && tone == this.tone && strength == this.strength) return
            this.dim = dim
            this.tone = tone
            this.strength = strength
            visibility = if (dim > 0f || strength > 0f) VISIBLE else GONE
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            if (strength > 0f) canvas.drawColor(withAlpha(mix(WARM, RED, tone), strength * MAX_ALPHA))
            if (dim > 0f) canvas.drawColor(withAlpha(Color.BLACK, dim))
        }

        private fun withAlpha(color: Int, alpha: Float) =
            Color.argb((alpha.coerceIn(0f, 1f) * 255).toInt(), Color.red(color), Color.green(color), Color.blue(color))

        private fun mix(from: Int, to: Int, t: Float): Int {
            fun channel(a: Int, b: Int) = (a + (b - a) * t).toInt()
            return Color.rgb(
                channel(Color.red(from), Color.red(to)),
                channel(Color.green(from), Color.green(to)),
                channel(Color.blue(from), Color.blue(to)),
            )
        }

        private companion object {
            /** Light orange, like the Windows night light. */
            val WARM = Color.rgb(210, 125, 0)
            /** Deep red without any blue, so black areas only glow a little. */
            val RED = Color.rgb(170, 25, 0)
            /** At 100 % most of the blue light is gone and the picture is still recognisable. */
            const val MAX_ALPHA = 0.7f
        }
    }
}
