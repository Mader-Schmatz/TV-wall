package de.senpai234.tvwall

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import kotlinx.coroutines.delay

/**
 * Colour filter for the whole TV: on/off, brightness, colour from warm to red, strength, and fixed
 * times. The filter itself is [SystemFilterService]; while this screen is open it also shows
 * outside its times, so every change is visible at once.
 */
class FilterActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as TvWallApp
        setContent {
            val s by app.settings.values.collectAsState()
            TvWallTheme(dark = s.darkMode) {
                FilterScreen(s, app.settings::update)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        (application as TvWallApp).filterPreview.value = true
    }

    override fun onStop() {
        (application as TvWallApp).filterPreview.value = false
        super.onStop()
    }
}

@Composable
private fun FilterScreen(s: Settings, update: ((Settings) -> Settings) -> Unit) {
    val context = LocalContext.current
    val res = context.resources
    val first = remember { FocusRequester() }
    // Whether the system runs the filter; the user may change that in the system menu meanwhile.
    var active by remember { mutableStateOf(SystemFilter.isActive(context)) }
    var due by remember { mutableStateOf(Schedule.filterDue(s)) }
    LaunchedEffect(s) {
        while (true) {
            active = SystemFilter.isActive(context)
            due = Schedule.filterDue(s)
            delay(2_000)
        }
    }

    fun toggle() {
        val on = !s.sysFilter
        update { it.copy(sysFilter = on) }
        // Off without the grant: the service stays but draws nothing.
        if (!SystemFilter.sync(context) && on) SystemFilter.unlock(context)
        active = SystemFilter.isActive(context)
    }
    fun brightness(dim: Int) = if (dim == 0) res.getString(R.string.sysfilter_normal) else "${100 - dim} %"
    fun percent(p: Int) = "$p %"
    fun strength(p: Int) = if (p == 0) res.getString(R.string.settings_off) else "$p %"

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 58.dp, vertical = 32.dp)) {
            Text(stringResource(R.string.sysfilter), style = MaterialTheme.typography.headlineLarge)
            Text(
                stringResource(R.string.settings_hint),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                group(
                    title = R.string.sysfilter,
                    description = R.string.sysfilter_desc,
                    on = s.sysFilter,
                    toggle = ::toggle,
                    modifier = Modifier.focusRequester(first),
                ) {
                    item {
                        StepRow(
                            stringResource(R.string.sysfilter_red), s.sysFilter,
                            Settings.SYS_TONE_PERCENT, s.sysTonePercent, ::percent,
                            bar = { it / 100f },
                        ) { v -> update { it.copy(sysTonePercent = v) } }
                    }
                    item {
                        StepRow(
                            stringResource(R.string.settings_strength), s.sysFilter,
                            Settings.SYS_RED_PERCENT, s.sysRedPercent, ::strength,
                            bar = { it / 100f },
                        ) { v -> update { it.copy(sysRedPercent = v) } }
                    }
                    item {
                        StepRow(
                            stringResource(R.string.settings_brightness), s.sysFilter,
                            Settings.SYS_DIM_PERCENT, s.sysDimPercent, ::brightness,
                            bar = { (100 - it) / 100f },
                        ) { v -> update { it.copy(sysDimPercent = v) } }
                    }
                    item {
                        val help: () -> Unit = {
                            if (!active) {
                                SystemFilter.unlock(context)
                                active = SystemFilter.isActive(context)
                            }
                        }
                        SettingRow(
                            title = stringResource(R.string.sysfilter_status),
                            description = null,
                            value = when {
                                !active -> stringResource(R.string.sysfilter_missing)
                                due -> stringResource(R.string.sysfilter_active)
                                else -> stringResource(R.string.sysfilter_waiting, Schedule.label(s.sysFrom))
                            },
                            highlight = false,
                            enabled = s.sysFilter,
                            onLeft = help, onRight = help, onOk = help,
                            modifier = Modifier.padding(start = 40.dp),
                        )
                    }
                }
                item {
                    val toggleTimer = { update { it.copy(sysTimer = !it.sysTimer) } }
                    SettingRow(
                        title = stringResource(R.string.sysfilter_timer),
                        description = stringResource(R.string.sysfilter_timer_desc),
                        value = stringResource(if (s.sysTimer) R.string.settings_on else R.string.settings_off),
                        highlight = s.sysTimer,
                        enabled = s.sysFilter,
                        onLeft = toggleTimer, onRight = toggleTimer, onOk = toggleTimer,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
                item {
                    StepRow(
                        stringResource(R.string.settings_from), s.sysFilter && s.sysTimer,
                        Settings.TIMES, s.sysFrom, Schedule::label,
                    ) { v -> update { it.copy(sysFrom = v) } }
                }
                item {
                    StepRow(
                        stringResource(R.string.settings_to), s.sysFilter && s.sysTimer,
                        Settings.TIMES, s.sysTo, Schedule::label,
                    ) { v -> update { it.copy(sysTo = v) } }
                }
            }
        }
    }
    LaunchedEffect(Unit) { first.requestFocus() }
}
