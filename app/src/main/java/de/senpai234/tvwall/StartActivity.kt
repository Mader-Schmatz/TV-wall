package de.senpai234.tvwall

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Card
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text

/** Start menu: one card per part of the app. A new part only needs another entry in [FEATURES]. */
class StartActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as TvWallApp
        val version = packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
        setContent {
            val s by app.settings.values.collectAsState()
            TvWallTheme(dark = s.darkMode) {
                StartScreen(version) { startActivity(Intent(this, it)) }
            }
        }
    }
}

private class Feature(
    val title: Int,
    val description: Int,
    val screen: Class<out Activity>,
    val colors: List<Color>,
    val symbol: @Composable () -> Unit,
)

private val FEATURES = listOf(
    Feature(
        R.string.sysfilter, R.string.start_filter_desc, FilterActivity::class.java,
        listOf(Color(0xFFFFB74D), Color(0xFFB71C1C)),
    ) { FilterSymbol() },
    Feature(
        R.string.sleep_title, R.string.start_sleep_desc, SleepActivity::class.java,
        listOf(Color(0xFF5C6BC0), Color(0xFF0D1333)),
    ) { MoonSymbol() },
    Feature(
        R.string.start_saver, R.string.start_saver_desc, MainActivity::class.java,
        listOf(Color(0xFF26A69A), Color(0xFF283593)),
    ) { Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(84.dp)) },
)

@Composable
private fun StartScreen(version: String, open: (Class<out Activity>) -> Unit) {
    val first = remember { FocusRequester() }
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(vertical = 40.dp)) {
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.padding(horizontal = 58.dp),
            )
            Hint(stringResource(R.string.start_subtitle, version), Modifier.padding(horizontal = 58.dp))
            // The padding leaves room for the focused card, which grows a little.
            LazyRow(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                contentPadding = PaddingValues(horizontal = 58.dp, vertical = 24.dp),
            ) {
                itemsIndexed(FEATURES) { i, f ->
                    FeatureCard(f, if (i == 0) Modifier.focusRequester(first) else Modifier) { open(f.screen) }
                }
            }
        }
    }
    LaunchedEffect(Unit) { first.requestFocus() }
}

@Composable
private fun FeatureCard(feature: Feature, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier.width(264.dp)) {
        Box(
            modifier = Modifier.fillMaxWidth().height(148.dp).background(Brush.linearGradient(feature.colors)),
            contentAlignment = Alignment.Center,
        ) { feature.symbol() }
        // Same height for all, whether the description takes one line or two.
        Column(modifier = Modifier.height(112.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(feature.title), style = MaterialTheme.typography.headlineSmall)
            Hint(stringResource(feature.description))
        }
    }
}

/** Two overlapping discs, the usual sign for a colour filter. */
@Composable
private fun FilterSymbol() = Canvas(Modifier.size(width = 120.dp, height = 80.dp)) {
    val r = size.height / 2
    drawCircle(Color.White.copy(alpha = 0.55f), r, Offset(r, r))
    drawCircle(Color.White.copy(alpha = 0.55f), r, Offset(size.width - r, r))
}

/** A crescent: a disc with another disc cut out of it. */
@Composable
private fun MoonSymbol() = Canvas(Modifier.size(80.dp)) {
    val r = size.height / 2
    val disc = Path().apply { addOval(Rect(Offset(r, r), r)) }
    val cut = Path().apply { addOval(Rect(Offset(r * 1.5f, r * 0.7f), r * 0.85f)) }
    drawPath(Path.combine(PathOperation.Difference, disc, cut), Color.White.copy(alpha = 0.85f))
}
