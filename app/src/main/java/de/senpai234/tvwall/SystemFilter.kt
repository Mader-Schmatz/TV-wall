package de.senpai234.tvwall

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings as SystemSettings
import android.util.Log
import android.widget.Toast

/**
 * Switches the system-wide service ([SystemFilterService]) for colour filter and sleep timer
 * on and off.
 *
 * The filter is an accessibility service, because that is the only kind of overlay Android
 * keeps alive by itself and that Fire OS allows without a menu toggle. With the screensaver
 * grant (WRITE_SECURE_SETTINGS) the app enables it itself; without it the user switches it on
 * under Accessibility, where the device has that menu (Android TV / Google TV).
 */
object SystemFilter {

    private const val TAG = "SystemFilter"

    private fun component(context: Context) = ComponentName(context, SystemFilterService::class.java)

    private fun enabledList(context: Context): List<String> =
        SystemSettings.Secure.getString(context.contentResolver, SystemSettings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            .orEmpty().split(':').filter { it.isNotBlank() }

    private fun isOurs(entry: String, context: Context) =
        ComponentName.unflattenFromString(entry) == component(context)

    /** True while the system runs our filter service. */
    fun isActive(context: Context): Boolean = try {
        enabledList(context).any { isOurs(it, context) }
    } catch (e: SecurityException) {
        false
    }

    /**
     * Runs the service exactly while the filter or the sleep timer needs it. True if its state
     * is right afterwards (without the grant only the system menu can change it).
     */
    fun sync(context: Context): Boolean {
        val app = context.applicationContext as TvWallApp
        val needed = app.settings.values.value.sysFilter || app.sleepTimer.endAt.value != null
        if (needed == isActive(context)) return true
        return setActive(context, needed)
    }

    /** Without the grant: Fire TV needs the one-time unlock, Android TV has a system menu. */
    fun unlock(context: Context) {
        // Unlocked since the feature was switched on: just enable it.
        if (setActive(context, true)) return
        if (ScreensaverSetup.isFireTv(context) || !openSystemSettings(context)) {
            Toast.makeText(context, R.string.sysfilter_need_grant, Toast.LENGTH_LONG).show()
            context.startActivity(Intent(context, ScreensaverActivity::class.java))
        } else {
            Toast.makeText(context, R.string.sysfilter_enable_in_system, Toast.LENGTH_LONG).show()
        }
    }

    /** Turns the service on or off; false if the app is not allowed to (no grant). */
    private fun setActive(context: Context, on: Boolean): Boolean {
        if (!ScreensaverSetup.canWrite(context)) return false
        return try {
            val cr = context.contentResolver
            val others = enabledList(context).filterNot { isOurs(it, context) }
            val list = if (on) others + component(context).flattenToString() else others
            SystemSettings.Secure.putString(cr, SystemSettings.Secure.ENABLED_ACCESSIBILITY_SERVICES, list.joinToString(":"))
            if (on) SystemSettings.Secure.putInt(cr, SystemSettings.Secure.ACCESSIBILITY_ENABLED, 1)
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "Not allowed to change accessibility services", e)
            false
        }
    }

    /** Opens the system's accessibility menu; false if the device has none. */
    private fun openSystemSettings(context: Context): Boolean = try {
        context.startActivity(Intent(SystemSettings.ACTION_ACCESSIBILITY_SETTINGS))
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}
