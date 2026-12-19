package de.senpai234.tvwall

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Brightness and red light filter over the whole TV: home screen, other apps, menus.
 *
 * An accessibility overlay, so the system keeps it running without the app being open. It
 * reads nothing from the screen and handles no keys. The system can only lay a translucent
 * layer over other apps, not recolour them, so this works like dark red glass: blue is cut,
 * but not removed as completely as by the wallpaper's own filter.
 */
class SystemFilterService : AccessibilityService() {

    private var overlay: FilterView? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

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
        // Follows the settings live, so changes show at once.
        scope.launch {
            (application as TvWallApp).settings.values.collect { s ->
                view.set(
                    dim = if (s.sysFilter) s.sysDimPercent / 100f else 0f,
                    red = if (s.sysFilter) s.sysRedPercent / 100f else 0f,
                )
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        scope.cancel()
        overlay?.let { (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(it) }
        overlay = null
        super.onDestroy()
    }

    /** Red layer first, then black for the brightness. */
    private class FilterView(context: Context) : View(context) {
        private var dim = 0f
        private var red = 0f

        fun set(dim: Float, red: Float) {
            this.dim = dim
            this.red = red
            visibility = if (dim > 0f || red > 0f) VISIBLE else GONE
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            if (red > 0f) canvas.drawColor(withAlpha(RED, red * MAX_RED_ALPHA))
            if (dim > 0f) canvas.drawColor(withAlpha(Color.BLACK, dim))
        }

        private fun withAlpha(color: Int, alpha: Float) =
            Color.argb((alpha.coerceIn(0f, 1f) * 255).toInt(), Color.red(color), Color.green(color), Color.blue(color))

        private companion object {
            /** Deep red without any blue, so black areas only glow a little. */
            val RED = Color.rgb(170, 25, 0)
            /** At 100 % most of the blue light is gone and the picture is still recognisable. */
            const val MAX_RED_ALPHA = 0.7f
        }
    }
}
