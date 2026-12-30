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
import androidx.compose.runtime.mutableLongStateOf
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

/** Sleep timer: the picture slowly gets darker, then the TV goes to standby. */
class SleepActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as TvWallApp
        setContent {
            val s by app.settings.values.collectAsState()
            val endAt by app.sleepTimer.endAt.collectAsState()
            TvWallTheme(dark = s.darkMode) {
                SleepScreen(s, endAt, app.sleepTimer, app.settings::update)
            }
        }
    }
}

@Composable
private fun SleepScreen(s: Settings, endAt: Long?, timer: SleepTimer, update: ((Settings) -> Settings) -> Unit) {
    val context = LocalContext.current
    val res = context.resources
    val first = remember { FocusRequester() }
    val running = endAt != null
    var active by remember { mutableStateOf(SystemFilter.isActive(context)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(endAt) {
        while (true) {
            active = SystemFilter.isActive(context)
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }

    fun minutes(m: Int) = res.getQuantityString(R.plurals.duration_minutes, m, m)
    fun toggle() {
        if (running) timer.stop() else {
            timer.start(s.sleepMinutes)
            if (!SystemFilter.isActive(context)) SystemFilter.unlock(context)
        }
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 58.dp, vertical = 32.dp)) {
            Text(stringResource(R.string.sleep_title), style = MaterialTheme.typography.headlineLarge)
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
                    title = R.string.sleep_title,
                    description = R.string.sleep_desc,
                    on = running,
                    toggle = ::toggle,
                    modifier = Modifier.focusRequester(first),
                ) {
                    // Both values can be set before the start, so they are never greyed out.
                    item {
                        StepRow(
                            stringResource(R.string.sleep_after), true,
                            Settings.SLEEP_MINUTES, s.sleepMinutes, ::minutes,
                        ) { v ->
                            update { it.copy(sleepMinutes = v) }
                            // A running timer starts over with the new time.
                            if (running) timer.start(v)
                        }
                    }
                    item {
                        StepRow(
                            stringResource(R.string.sleep_fade), true,
                            Settings.SLEEP_FADE_MINUTES, s.sleepFadeMinutes, ::minutes,
                        ) { v -> update { it.copy(sleepFadeMinutes = v) } }
                    }
                    item {
                        val help: () -> Unit = { if (running && !active) SystemFilter.unlock(context) }
                        SettingRow(
                            title = stringResource(R.string.sysfilter_status),
                            description = if (!running && timer.lastFailed) stringResource(R.string.sleep_failed) else null,
                            value = when {
                                endAt == null -> stringResource(R.string.settings_off)
                                !active -> stringResource(R.string.sysfilter_missing)
                                // Rounded up: "1 minute" until the very end.
                                else -> stringResource(
                                    R.string.sleep_left,
                                    minutes(((endAt - now).coerceAtLeast(1) + 59_999).toInt() / 60_000),
                                )
                            },
                            highlight = false,
                            enabled = true,
                            onLeft = help, onRight = help, onOk = help,
                            modifier = Modifier.padding(start = 40.dp),
                        )
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) { first.requestFocus() }
}
