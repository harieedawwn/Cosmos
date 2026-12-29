package app.absentmotion.ui.cosmos

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.absentmotion.R
import app.absentmotion.export.formatBytes
import app.absentmotion.i18n.AppLanguage
import app.absentmotion.i18n.applyLanguage
import app.absentmotion.i18n.currentLanguage
import app.absentmotion.i18n.text
import app.absentmotion.i18n.txt
import app.absentmotion.library.AppSettings
import app.absentmotion.library.PreviewQuality
import app.absentmotion.media.VideoProxies
import app.absentmotion.platform.ActivityResultContracts
import app.absentmotion.platform.BackHandler
import app.absentmotion.platform.LocalContext
import app.absentmotion.platform.appVersion
import app.absentmotion.platform.rememberLauncherForActivityResult
import app.absentmotion.platform.rememberStorageAccess
import app.absentmotion.ui.home.BackupTask
import app.absentmotion.ui.home.backUp
import app.absentmotion.ui.home.guardedBackup
import app.absentmotion.ui.home.restoreBackup
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosMotion
import app.absentmotion.ui.theme.CosmosType
import app.absentmotion.ui.theme.cosmosAnimationsEnabled
import app.absentmotion.ui.theme.cosmosScreenEnter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Six-row Cosmos Settings matching docs/ref/mock/mock.html exactly.
 * Lower half stays intentionally empty.
 */
@Composable
fun CosmosSettingsScreen(
    settings: AppSettings,
    onRestored: () -> Unit,
    onClose: () -> Unit,
    animate: Boolean = cosmosAnimationsEnabled(),
) {
    val context = LocalContext.current
    val animEnabled = animate && cosmosAnimationsEnabled()
    val scope = rememberCoroutineScope()
    val light = Am.CosmosLight
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val backTop = maxOf(29.dp, statusTop + 2.dp)
    val titleTop = maxOf(92.dp, statusTop + 58.dp)

    var cacheBytes by remember { mutableLongStateOf(0L) }
    var cacheRefresh by remember { mutableStateOf(0) }
    var showLanguage by remember { mutableStateOf(false) }
    var showPreview by remember { mutableStateOf(false) }
    var showBackup by remember { mutableStateOf(false) }
    var showClearCache by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var backupTask by remember { mutableStateOf<BackupTask?>(null) }

    val storage = rememberStorageAccess()
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && backupTask == null) {
            val task = BackupTask(txt(R.string.backup_restoring_title), txt(R.string.backup_restore_result_title))
            backupTask = task
            scope.launch {
                task.result = withContext(Dispatchers.IO) {
                    guardedBackup(txt(R.string.backup_restore_stopped)) { restoreBackup(context, uri, task) }
                }
                onRestored()
            }
        }
    }

    LaunchedEffect(cacheRefresh) {
        cacheBytes = withContext(Dispatchers.IO) { computeCacheBytes(context.cacheDir, VideoProxies.bytes(context)) }
    }

    BackHandler {
        when {
            showAbout -> showAbout = false
            showLanguage -> showLanguage = false
            showPreview -> showPreview = false
            showBackup -> showBackup = false
            showClearCache -> showClearCache = false
            backupTask != null -> if (backupTask?.result != null) backupTask = null
            else -> onClose()
        }
    }

    val currentLang = remember(context) { currentLanguage(context) }
    val previewLabel = when (settings.previewQuality) {
        PreviewQuality.Auto -> stringResource(R.string.cosmos_preview_auto)
        PreviewQuality.Full -> stringResource(R.string.cosmos_preview_sharp)
        PreviewQuality.Half, PreviewQuality.Quarter -> stringResource(R.string.cosmos_preview_smooth)
    }
    val backupLabel = formatBackupDate(settings.lastAutoBackup)
    val version = appVersion().trim()

    CosmosLightBarsEffect()
    CosmosLightColumn(Modifier.cosmosScreenEnter(animEnabled)) {
        Box(Modifier.fillMaxSize()) {
            CosmosBackButton(
                description = stringResource(R.string.home_back),
                onClick = onClose,
                modifier = Modifier.offset(x = 3.dp, y = backTop),
            )
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = CosmosSideMargin),
            ) {
                Spacer(Modifier.height(titleTop))
                Text(stringResource(R.string.cosmos_settings), color = light.ink, style = CosmosType.Title)
                Spacer(Modifier.height(24.dp))

                SettingsRow(stringResource(R.string.settings_language), currentLang.nativeName) { showLanguage = true }
                SettingsRow(stringResource(R.string.cosmos_preview), previewLabel) { showPreview = true }
                SettingsToggleRow(stringResource(R.string.settings_vibration), settings.vibration, animate = animEnabled) {
                    settings.vibration = !settings.vibration
                }

                Spacer(Modifier.height(22.dp))

                SettingsRow(stringResource(R.string.cosmos_backup), backupLabel) { showBackup = true }
                SettingsRow(stringResource(R.string.cosmos_cache), formatBytes(cacheBytes)) { showClearCache = true }

                Spacer(Modifier.height(22.dp))

                SettingsRow(stringResource(R.string.cosmos_about), version) { showAbout = true }
                Spacer(Modifier.height(34.dp))
            }
        }

        if (showLanguage) {
            ChoiceSheet(
                title = stringResource(R.string.settings_language),
                options = AppLanguage.entries.map { it.nativeName to (it == currentLang) },
                onPick = { index ->
                    showLanguage = false
                    val picked = AppLanguage.entries[index]
                    if (picked != currentLang) applyLanguage(context, picked)
                },
                onDismiss = { showLanguage = false },
            )
        }

        if (showPreview) {
            val choices = listOf(
                PreviewQuality.Auto to stringResource(R.string.cosmos_preview_auto),
                PreviewQuality.Full to stringResource(R.string.cosmos_preview_sharp),
                PreviewQuality.Half to stringResource(R.string.cosmos_preview_smooth),
            )
            val currentIdx = choices.indexOfFirst { (q, _) ->
                q == settings.previewQuality || (q == PreviewQuality.Half && settings.previewQuality == PreviewQuality.Quarter)
            }.coerceAtLeast(0)
            ChoiceSheet(
                title = stringResource(R.string.cosmos_preview),
                options = choices.mapIndexed { idx, (_, label) -> label to (idx == currentIdx) },
                onPick = { idx ->
                    settings.previewQuality = choices[idx].first
                    showPreview = false
                },
                onDismiss = { showPreview = false },
            )
        }

        if (showBackup) {
            BackupSheet(
                weekly = settings.weeklyBackup,
                onToggleWeekly = {
                    settings.weeklyBackup = it
                    if (it) storage.ready {}
                },
                onBackUpNow = {
                    showBackup = false
                    if (storage.ready {} && backupTask == null) {
                        val task = BackupTask(txt(R.string.backup_backing_up_title), txt(R.string.backup_result_title))
                        backupTask = task
                        scope.launch {
                            task.result = withContext(Dispatchers.IO) {
                                guardedBackup(txt(R.string.backup_stopped)) { backUp(context, task) }
                            }
                            settings.lastAutoBackup = System.currentTimeMillis()
                        }
                    }
                },
                onRestore = {
                    showBackup = false
                    restorePicker.launch(arrayOf("*/*"))
                },
                onDismiss = { showBackup = false },
            )
        }

        if (showClearCache) {
            CosmosActionSheet(
                title = stringResource(R.string.cosmos_cache) + " · " + formatBytes(cacheBytes),
                actions = listOf(
                    stringResource(R.string.cosmos_cache_clear) to {
                        showClearCache = false
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                clearTempFiles(context.cacheDir)
                                VideoProxies.clear(context)
                            }
                            cacheRefresh++
                        }
                    },
                    stringResource(R.string.cancel) to { showClearCache = false },
                ),
                onDismiss = { showClearCache = false },
            )
        }

        backupTask?.let { task ->
            val result = task.result
            CosmosActionSheet(
                title = (if (result == null) task.title else task.finished).text(),
                actions = if (result == null) {
                    listOf(stringResource(R.string.cancel) to { task.stopped = true })
                } else {
                    listOf(stringResource(R.string.ok) to { backupTask = null })
                },
                onDismiss = { if (result != null) backupTask = null },
            )
        }

        if (showAbout) {
            CosmosAboutScreen(animate = animEnabled) { showAbout = false }
        }
    }
}

@Composable
private fun SettingsRow(label: String, value: String, onClick: () -> Unit) {
    val light = Am.CosmosLight
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f).padding(end = 12.dp), color = light.ink, style = CosmosType.Row, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, color = light.soft, style = CosmosType.DetailMedium.copy(fontFeatureSettings = "tnum"), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SettingsToggleRow(label: String, checked: Boolean, animate: Boolean = true, onToggle: () -> Unit) {
    val light = Am.CosmosLight
    val targetX = if (checked) 21.dp else 3.dp
    val thumbX by if (animate) {
        animateDpAsState(targetX, CosmosMotion.select(), label = "switch")
    } else {
        remember(targetX) { mutableStateOf(targetX) }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable(role = Role.Switch, onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f).padding(end = 12.dp), color = light.ink, style = CosmosType.Row, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(
            Modifier
                .size(width = 42.dp, height = 24.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (checked) light.ink else light.switchOff),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.offset(x = thumbX).size(18.dp).clip(CircleShape).background(light.onSilk))
        }
    }
}

@Composable
private fun ChoiceSheet(
    title: String,
    options: List<Pair<String, Boolean>>,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val light = Am.CosmosLight
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)).clickable(onClick = onDismiss))
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = CosmosMaxColumnWidth)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(light.ground)
                .clickable(enabled = true) {}
                .navigationBarsPadding()
                .padding(horizontal = CosmosSideMargin, vertical = 20.dp),
        ) {
            Text(title, color = light.soft, style = CosmosType.Caption)
            Spacer(Modifier.height(12.dp))
            options.forEachIndexed { idx, (label, selected) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .clickable(role = Role.RadioButton) { onPick(idx) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, Modifier.weight(1f), color = if (selected) light.ink else light.soft, style = CosmosType.Row)
                    if (selected) CosmosCheckIcon(light.link)
                }
            }
        }
    }
}

@Composable
private fun BackupSheet(
    weekly: Boolean,
    onToggleWeekly: (Boolean) -> Unit,
    onBackUpNow: () -> Unit,
    onRestore: () -> Unit,
    onDismiss: () -> Unit,
) {
    val light = Am.CosmosLight
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)).clickable(onClick = onDismiss))
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = CosmosMaxColumnWidth)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(light.ground)
                .clickable(enabled = true) {}
                .navigationBarsPadding()
                .padding(horizontal = CosmosSideMargin, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(stringResource(R.string.cosmos_backup), color = light.soft, style = CosmosType.Caption)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(onClick = onBackUpNow), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.cosmos_backup_now), color = light.ink, style = CosmosType.Row)
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(onClick = onRestore), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.cosmos_backup_restore), color = light.ink, style = CosmosType.Row)
            }
            SettingsToggleRow(stringResource(R.string.cosmos_backup_weekly), weekly) { onToggleWeekly(!weekly) }
        }
    }
}

@Composable
private fun formatBackupDate(lastBackupMs: Long): String {
    if (lastBackupMs <= 0L) return stringResource(R.string.cosmos_backup_never)
    val zone = ZoneId.systemDefault()
    val day = Instant.ofEpochMilli(lastBackupMs).atZone(zone).toLocalDate()
    val today = LocalDate.now(zone)
    return when (day) {
        today -> stringResource(R.string.cosmos_backup_today)
        today.minusDays(1) -> stringResource(R.string.cosmos_backup_yesterday)
        else -> day.format(DateTimeFormatter.ofPattern("d/M"))
    }
}

internal fun computeCacheBytes(cacheDir: File, proxyBytes: Long): Long {
    val cache = runCatching {
        cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }.getOrDefault(0L)
    return (cache + proxyBytes).coerceAtLeast(0L)
}

private fun clearTempFiles(dir: File) {
    dir.listFiles().orEmpty().forEach { runCatching { it.deleteRecursively() } }
}
