package net.moepi.mflicker

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

/** The pages of the app. */
sealed interface Page {
    data object Home : Page
    data object Test : Page
    data object About : Page
    data object Guide : Page
    data object Send : Page
    data class Result(val result: TestResult) : Page
}

class MainActivity : ComponentActivity() {
    private var page by mutableStateOf<Page>(Page.Home)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)   // light icons on the black background
        enableEdgeToEdge(bars, bars)
        val store = ResultStore(applicationContext)
        val mail = Mail(this)
        // "--ef robot 39 --ez autostart true" lets an invented observer with a threshold of 39 Hz do the test.
        val robot = intent.getFloatExtra("robot", 0f).takeIf { it > 0 }?.toDouble()
        val settings = getSharedPreferences("app", MODE_PRIVATE)
        var guideWasRead by mutableStateOf(settings.getBoolean("guideWasRead", false))
        if (savedInstanceState == null && intent.getBooleanExtra("autostart", false)) page = Page.Test
        else if (!guideWasRead) page = Page.Guide
        setContent {
            MaterialTheme(darkColorScheme(primary = Color(0xFFFF453A), onPrimary = Color.White, background = Color.Black, surface = Color.Black, surfaceContainer = Color(0xFF1C1C1E))) {
                Surface(Modifier.fillMaxSize()) {
                    var failed by remember { mutableStateOf<TestSession.Outcome.Failed?>(null) }
                    // At the first start, the instructions close only with their button, so that nobody misses the warning.
                    BackHandler(page != Page.Home && (page != Page.Guide || guideWasRead)) { page = Page.Home }
                    val share = { startActivity(Intent.createChooser(Mail.sending(store.copyToShare("results.csv")), null)) }
                    when (val p = page) {
                        Page.Home -> HomePage(store, failed, { failed = null; page = Page.Test }, share) { page = it }
                        Page.Test -> TestPage(store.results.lastOrNull()?.threshold, robot) { outcome ->
                            page = when (outcome) {
                                is TestSession.Outcome.Finished -> { store.add(outcome.result); Page.Result(outcome.result) }
                                is TestSession.Outcome.Failed -> { failed = outcome; Page.Home }
                                null -> Page.Home
                            }
                        }
                        Page.About -> AboutPage(store, mail) { page = Page.Home }
                        Page.Guide -> GuidePage(!guideWasRead) {
                            settings.edit().putBoolean("guideWasRead", true).apply()
                            guideWasRead = true
                            page = Page.Home
                        }
                        Page.Send -> SendPage(store, mail) { page = Page.Home }
                        is Page.Result -> ResultPage(p.result, store.assessment(p.result), share, { store.delete(p.result); page = Page.Home }) { page = Page.Home }
                    }
                }
            }
        }
    }

    /** A test that the user leaves does not count. */
    override fun onStop() {
        super.onStop()
        if (page == Page.Test) page = Page.Home
    }

    /** The black screen with the dot. It sets the brightness of this window; Android takes it back afterwards. */
    @Composable
    private fun TestPage(usual: Double?, robot: Double?, onEnd: (TestSession.Outcome?) -> Unit) {
        var finished by remember { mutableIntStateOf(0) }
        DisposableEffect(Unit) {
            val bars = WindowCompat.getInsetsController(window, window.decorView)
            // Without the navigation bar, Android would cover the dot with a hint about full screen at the first test.
            bars.hide(WindowInsetsCompat.Type.statusBars())
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val mode = display.supportedModes.filter { it.physicalWidth == display.mode.physicalWidth && it.refreshRate in 119f..121f }.maxByOrNull { it.refreshRate }
            window.attributes = window.attributes.apply { screenBrightness = 1f; preferredDisplayModeId = mode?.modeId ?: 0 }
            onDispose {
                bars.show(WindowInsetsCompat.Type.statusBars())
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                window.attributes = window.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE; preferredDisplayModeId = 0 }
            }
        }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView({ FlickerView(it, usual, robot, { n -> finished = n }, onEnd) }, Modifier.fillMaxSize(), onRelease = { it.stop() })
            TextButton({ onEnd(null) }, Modifier.align(Alignment.TopEnd).padding(24.dp)) { Text(stringResource(R.string.cancel), color = Color.Gray.copy(alpha = 0.6f)) }
            Text(stringResource(R.string.progress, finished, Estimator.RUNS_PER_TEST), Modifier.align(Alignment.BottomCenter).padding(24.dp), Color.Gray.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall)
        }
    }
}
