package tech.idct.clipra.feature.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tech.idct.clipra.core.data.settings.SettingsRepository
import tech.idct.clipra.core.engine.encoder.VideoEncoders
import tech.idct.clipra.core.engine.export.ExportManager
import tech.idct.clipra.core.engine.export.ExportState
import tech.idct.clipra.core.engine.media.MediaCache
import tech.idct.clipra.core.model.export.ExportSettings
import tech.idct.clipra.core.model.export.VideoCodec
import tech.idct.clipra.core.models.ModelManager
import tech.idct.clipra.core.models.ModelStatus
import javax.inject.Inject

/** What Settings shows (#74). */
data class SettingsUiState(
    val exportDefaults: ExportSettings = ExportSettings(),
    /** The codecs this phone encodes at 1080p; the others are offered disabled. */
    val codecs: Set<VideoCodec> = setOf(VideoCodec.H264),
    /** Proxies and caches; null while measuring. */
    val cacheBytes: Long? = null,
    /** An export reads the cache, so it is not cleared while one runs. */
    val exporting: Boolean = false,
    val modelBytes: Long = 0,
    val version: String = "",
    /** Clipra's own language (#337); [AppLanguage.System] follows the phone. */
    val language: AppLanguage = AppLanguage.System,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val cache: MediaCache,
    exports: ExportManager,
    models: ModelManager,
    private val languages: AppLanguages,
) : ViewModel() {
    private val local = MutableStateFlow(
        SettingsUiState(version = version(), language = AppLanguage.of(languages.get())),
    )

    val state: StateFlow<SettingsUiState> = combine(
        local,
        settings.exportDefaults,
        exports.state.map { it is ExportState.Running },
        models.models.map { list ->
            list.sumOf { (it.status as? ModelStatus.Installed)?.bytes ?: 0L }
        },
    ) { local, defaults, exporting, modelBytes ->
        local.copy(
            exportDefaults = defaults,
            exporting = exporting,
            modelBytes = modelBytes,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), local.value)

    init {
        measureCache()
        viewModelScope.launch {
            val codecs = withContext(Dispatchers.Default) {
                VideoCodec.entries.filter { VideoEncoders.supportsSize(1080, 1920, it.mimeType) }
            }
            local.value = local.value.copy(codecs = codecs.toSet() + VideoCodec.H264)
        }
    }

    fun setExportDefaults(defaults: ExportSettings) {
        viewModelScope.launch { settings.setExportDefaults(defaults) }
    }

    /**
     * Chooses Clipra's language (#337). The activity is recreated in it and this view model
     * stays, so the state shows the choice at once.
     */
    fun setLanguage(language: AppLanguage) {
        local.value = local.value.copy(language = language)
        languages.set(language.locales())
    }

    /**
     * Reads the language again when Settings is shown: on Android 13 and later the system's
     * per-app language page can change it while this view model lives.
     */
    fun readLanguage() {
        local.value = local.value.copy(language = AppLanguage.of(languages.get()))
    }

    fun clearCache() {
        if (state.value.exporting) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { cache.clear() }
            measureCache()
        }
    }

    private fun measureCache() {
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) { cache.sizeBytes() }
            local.value = local.value.copy(cacheBytes = bytes)
        }
    }

    private fun version(): String {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return "${info.versionName} (${info.longVersionCode})"
    }

    private companion object {
        const val STOP_MS = 5_000L
    }
}
