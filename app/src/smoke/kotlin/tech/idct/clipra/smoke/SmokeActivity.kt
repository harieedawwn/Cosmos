package tech.idct.clipra.smoke

import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.adaptive.ProvideWindowLayout
import tech.idct.clipra.core.engine.preview.PreviewTuning
import tech.idct.clipra.feature.home.MainRoute
import tech.idct.clipra.navigation.ClipraNavHost
import javax.inject.Inject

/**
 * The test entry of scripts/phone/smoke.sh, in debug and benchmark builds only: the app's own
 * screens, driven by [SmokeRun] with touch events it makes itself, over the lock screen too.
 */
@AndroidEntryPoint
class SmokeActivity : AppCompatActivity() {
    @Inject
    lateinit var projects: SmokeProjects

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        PreviewTuning.set(intent.getStringExtra("tune").orEmpty())
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            val nav = rememberNavController()
            LaunchedEffect(nav) {
                nav.currentBackStackEntryFlow.first { it.destination.hasRoute<MainRoute>() }
                start(nav)
            }
            ClipraTheme {
                ProvideWindowLayout {
                    ClipraNavHost(
                        navController = nav,
                        exportState = { projects.exports.state.value },
                        onboarded = true,
                    )
                }
            }
        }
    }

    private fun start(nav: androidx.navigation.NavHostController) {
        lifecycleScope.launch {
            val report = SmokeReport(getExternalFilesDir(null)!!)
            try {
                val parts = intent.getStringExtra("parts").orEmpty().split(',').filter { it != "" }
                SmokeRun(this@SmokeActivity, nav, projects, report, parts.toSet()).run()
                report.end("ok")
            } catch (stopped: CancellationException) {
                report.end("stopped: the screen was closed")
                throw stopped
            } catch (failed: Throwable) {
                Log.e(SmokeReport.TAG, "The smoke run failed", failed)
                report.end("failed: $failed")
            } finally {
                finish()
            }
        }
    }
}
