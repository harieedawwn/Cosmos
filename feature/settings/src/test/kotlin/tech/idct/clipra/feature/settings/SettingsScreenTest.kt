package tech.idct.clipra.feature.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.model.export.ExportSettings
import tech.idct.clipra.core.model.export.VideoCodec
import java.util.Locale

/** Settings (#74), built from the design system: there is no board for it. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class SettingsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val options = RoborazziOptions(
        compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.001f),
    )

    private val calls = mutableListOf<String>()
    private val defaults = mutableListOf<ExportSettings>()
    private val languages = mutableListOf<AppLanguage>()
    private val actions = SettingsActions(
        onBack = { calls += "back" },
        onExportDefaults = { defaults += it },
        onClearCache = { calls += "clear" },
        onModels = { calls += "models" },
        onLicenses = { calls += "licenses" },
        onLanguage = { languages += it },
    )

    // A phone without an AV1 encoder.
    private val usual = SettingsUiState(
        codecs = setOf(VideoCodec.H264, VideoCodec.HEVC),
        cacheBytes = 1_240_000_000,
        modelBytes = 156_540_774,
        version = "0.1.0 (1)",
    )

    private fun show(state: SettingsUiState, locale: Locale = Locale.US) {
        Locale.setDefault(locale)
        compose.setContent { ClipraTheme { SettingsScreen(state, actions) } }
    }

    @Test
    fun settings() {
        show(usual)
        compose.onNodeWithText("1.2 GB").assertExists()
        compose.onNodeWithText("157 MB").assertExists()
        compose.onNodeWithText("AV1").assertIsNotEnabled()
        compose.onNodeWithText("H.264").assertIsSelected()
        compose.onRoot().captureRoboImage(roborazziOptions = options)

        compose.onNodeWithText("HEVC").performScrollTo().performClick()
        compose.onNodeWithTag("settings-models").performScrollTo().performClick()
        compose.onNodeWithTag("settings-licenses").performScrollTo().performClick()
        assertEquals(
            listOf("models", "licenses"),
            calls,
        )
        assertEquals(listOf(ExportSettings(codec = VideoCodec.HEVC)), defaults)
    }

    /** The design state in Polish, to see that every label fits (#76). */
    @Test
    @Config(qualifiers = "pl-w390dp-h844dp-xhdpi")
    fun settingsInPolish() {
        show(usual, locale = Locale.forLanguageTag("pl-PL"))
        compose.onRoot().captureRoboImage(roborazziOptions = options)
    }

    /** The About section at the end: the licenses and the version. */
    @Test
    fun theAboutSectionAtTheEnd() {
        show(usual)
        compose.onNodeWithTag("settings-version").performScrollTo()
        compose.onNodeWithText("Open-source licenses").assertIsDisplayed()
        compose.onRoot().captureRoboImage(roborazziOptions = options)
    }

    /**
     * Language (#337), above the export defaults: System, English and Polski, the current one
     * marked, and each choice handed on.
     */
    @Test
    fun theLanguageEntry() {
        show(usual.copy(language = AppLanguage.Polish))
        compose.onNodeWithText("Language").assertIsDisplayed()
        compose.onNodeWithText("System").assertIsNotSelected()
        compose.onNodeWithText("English").assertIsNotSelected()
        compose.onNodeWithText("Polski").assertIsSelected()

        compose.onNodeWithText("Polski").performClick()
        compose.onNodeWithText("English").performClick()
        compose.onNodeWithText("System").performClick()
        assertEquals(
            listOf(AppLanguage.Polish, AppLanguage.English, AppLanguage.System),
            languages,
        )
    }

    /** In Polish only System is translated: each language keeps its own name (#337). */
    @Test
    @Config(qualifiers = "pl-w390dp-h844dp-xhdpi")
    fun theLanguageEntryInPolish() {
        show(usual, locale = Locale.forLanguageTag("pl-PL"))
        compose.onNodeWithText("Język").assertIsDisplayed()
        compose.onNodeWithText("Systemowy").assertIsSelected()
        compose.onNodeWithText("English").assertIsNotSelected()
        compose.onNodeWithText("Polski").assertIsNotSelected()
    }

    @Test
    fun clearingAsksFirst() {
        show(usual)
        compose.onNodeWithTag("settings-clear").performScrollTo().performClick()
        compose.onNodeWithText("Clear proxies and caches?").assertExists()
        compose.onNodeWithTag("settings-clear-confirm").performClick()
        assertEquals(listOf("clear"), calls)
    }

    @Test
    fun noClearingDuringAnExport() {
        show(usual.copy(exporting = true))
        compose.onNodeWithTag("settings-clear").performScrollTo().performClick()
        compose.onNodeWithTag("settings-clear-confirm").assertDoesNotExist()
        assertEquals(emptyList<String>(), calls)
    }
}
