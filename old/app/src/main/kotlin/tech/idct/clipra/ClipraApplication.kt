package tech.idct.clipra

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import tech.idct.clipra.feedback.FEEDBACK
import tech.idct.clipra.feedback.installFeedback
import javax.inject.Inject

@HiltAndroidApp
class ClipraApplication :
    Application(),
    Configuration.Provider {
    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override fun onCreate() {
        super.onCreate()
        if (FEEDBACK) installFeedback(this)
        // Before the first activity starts AppCompat's language sync (#367).
        keepTheSystemsLanguageChoice(this)
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()
}
