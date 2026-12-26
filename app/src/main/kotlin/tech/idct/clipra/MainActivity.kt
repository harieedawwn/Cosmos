package tech.idct.clipra

import android.content.Intent
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import tech.idct.clipra.core.data.mine.MyCosmosStore
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.adaptive.ProvideWindowLayout
import tech.idct.clipra.core.engine.export.ExportManager
import tech.idct.clipra.feature.export.ExportService
import tech.idct.clipra.feedback.FEEDBACK
import tech.idct.clipra.feedback.FeedbackOver
import tech.idct.clipra.feedback.FeedbackTool
import tech.idct.clipra.navigation.ClipraNavHost
import tech.idct.clipra.navigation.Share
import javax.inject.Inject

/**
 * The one activity. An AppCompatActivity, so the language chosen in Settings (#337) applies on
 * Android 10 to 12 as well: AppCompat wraps its context with that language and recreates it on
 * a change.
 */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    /** Counts taps on the export notification, so each one opens the export screens. */
    private val openExport = mutableIntStateOf(0)

    /**
     * The last share from another app (#338). This activity received it, so its grant to read
     * the items lasts as long as the activity: the editor takes them in before it ends.
     */
    private val share = mutableStateOf<Share?>(null)

    @Inject
    lateinit var exports: ExportManager

    @Inject
    lateinit var mine: MyCosmosStore

    /** The testers' notes; a store release has none. */
    internal val feedback = if (FEEDBACK) FeedbackTool(this) else null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handle(intent)
        if (FEEDBACK) feedback?.let(lifecycle::addObserver)
        // The opening screen stays until the user's choices are read: nothing is seen the usual
        // way first.
        findViewById<View>(android.R.id.content).run {
            viewTreeObserver.addOnPreDrawListener(
                object : ViewTreeObserver.OnPreDrawListener {
                    override fun onPreDraw(): Boolean {
                        val ready = mine.state.value != null
                        if (ready) viewTreeObserver.removeOnPreDrawListener(this)
                        return ready
                    }
                },
            )
        }
        lifecycleScope.launch { mine.state.filterNotNull().collect { it.apply() } }
        setContent {
            val own by mine.state.collectAsStateWithLifecycle()
            if (own == null) return@setContent
            ClipraTheme {
                // Phone or tablet layout by the window's size (#68), switched in place.
                ProvideWindowLayout {
                    val navigation = rememberNavController()
                    ClipraNavHost(
                        navController = navigation,
                        openExport = openExport.intValue,
                        exportState = { exports.state.value },
                        share = share.value,
                        // The share sheet starts Clipra in a task of its own for each
                        // share: leaving it ends that task and goes back to the app that
                        // shared.
                        onLeaveShare = { finish() },
                        onFeedback = if (FEEDBACK) feedback?.let { it::open } else null,
                        covered = FEEDBACK && feedback?.draft != null,
                    )
                    if (FEEDBACK && feedback != null) {
                        SideEffect { feedback.navigation = navigation }
                        FeedbackOver(feedback)
                    }
                }
            }
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (FEEDBACK) feedback?.onTouch(event)
        return super.dispatchTouchEvent(event)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent) {
        if (intent.getStringExtra(ExportService.EXTRA_OPEN) == ExportService.OPEN_EXPORT) {
            openExport.intValue += 1
        }
        val links = SharedItems.links(intent)
        if (links.isNotEmpty()) share.value = Share(links, serial = (share.value?.serial ?: 0) + 1)
    }
}
