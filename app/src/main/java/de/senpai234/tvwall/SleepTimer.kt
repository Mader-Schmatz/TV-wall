package de.senpai234.tvwall

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * State of the sleep timer. [SystemFilterService] does the work (darkening, standby), so the
 * timer also runs while another app is open. The end is stored, so it survives a restart of
 * the app's process.
 */
class SleepTimer(private val context: Context) {

    private val prefs = context.getSharedPreferences("sleep_timer", Context.MODE_PRIVATE)
    // An end that passed while the app was not running no longer counts.
    private val _endAt = MutableStateFlow(prefs.getLong(END, 0).takeIf { it > System.currentTimeMillis() })
    /** Wall clock time in ms at which the TV goes to standby; null = off. */
    val endAt: StateFlow<Long?> = _endAt.asStateFlow()

    /** The system refused standby at the end of the last timer. */
    val lastFailed: Boolean get() = prefs.getBoolean(FAILED, false)

    /** Starts the timer, or starts it over. */
    fun start(minutes: Int) {
        val end = System.currentTimeMillis() + minutes * 60_000L
        prefs.edit().putLong(END, end).putBoolean(FAILED, false).apply()
        _endAt.value = end
        SystemFilter.sync(context)
    }

    fun stop() {
        if (_endAt.value == null) return
        prefs.edit().remove(END).apply()
        _endAt.value = null
        SystemFilter.sync(context)
    }

    fun standbyFailed() = prefs.edit().putBoolean(FAILED, true).apply()

    companion object {
        private const val END = "end_at"
        private const val FAILED = "standby_failed"
        /** Darkest point of the fade; a trace of the picture stays visible. */
        const val MAX_FADE = 0.95f
    }
}
