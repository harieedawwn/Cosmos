package app.absentmotion.ui.cosmos

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.absentmotion.R
import app.absentmotion.platform.BackHandler
import app.absentmotion.platform.LocalContext
import app.absentmotion.platform.appVersion
import app.absentmotion.ui.home.LICENCES_ASSET
import app.absentmotion.ui.home.licenceParts
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosType
import app.absentmotion.ui.theme.cosmosAnimationsEnabled
import app.absentmotion.ui.theme.cosmosScreenEnter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Clean light About view preserving the required AbsentMotion attribution and licence viewer. */
@Composable
internal fun CosmosAboutScreen(
    animate: Boolean = cosmosAnimationsEnabled(),
    onClose: () -> Unit,
) {
    val light = Am.CosmosLight
    val version = appVersion().trim()
    var showLicences by remember { mutableStateOf(false) }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val backTop = maxOf(29.dp, statusTop + 2.dp)

    BackHandler { if (showLicences) showLicences = false else onClose() }

    CosmosLightBarsEffect()
    CosmosLightColumn(Modifier.cosmosScreenEnter(animate)) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            Box(Modifier.fillMaxWidth().height(backTop + 63.dp)) {
                CosmosBackButton(
                    description = stringResource(R.string.home_back),
                    onClick = { if (showLicences) showLicences = false else onClose() },
                    modifier = Modifier.offset(x = 3.dp, y = backTop),
                )
            }
            if (showLicences) {
                LicencesBody(Modifier.weight(1f))
            } else {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = CosmosSideMargin),
                ) {
                    Text(stringResource(R.string.cosmos_about), color = light.ink, style = CosmosType.Title)
                    if (version.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Text(version, color = light.soft, style = CosmosType.DetailNum)
                    }
                    Spacer(Modifier.height(22.dp))
                    Text(
                        "Based on AbsentMotion by the AbsentMotion authors, https://github.com/Comett1225/AbsentMotion",
                        color = light.ink,
                        style = CosmosType.DetailMedium,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        stringResource(R.string.about_licence_line),
                        color = light.soft,
                        style = CosmosType.DetailMedium,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        stringResource(R.string.about_independent_note),
                        color = light.soft,
                        style = CosmosType.DetailMedium,
                    )
                    Spacer(Modifier.height(22.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .clickable(role = Role.Button) { showLicences = true },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.open_source_licences),
                            color = light.link,
                            style = CosmosType.Row,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LicencesBody(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val light = Am.CosmosLight
    val parts by produceState<List<app.absentmotion.ui.home.LicencePart>?>(null) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                licenceParts(context.assets.open(LICENCES_ASSET).bufferedReader().use { it.readText() })
            }.getOrDefault(emptyList())
        }
    }
    val list = parts
    if (list == null || list.isEmpty()) {
        Box(modifier.fillMaxWidth().background(light.ground), contentAlignment = Alignment.Center) {
            Text(
                stringResource(if (list == null) R.string.about_loading else R.string.about_licence_unreadable),
                color = light.soft,
                style = CosmosType.DetailMedium,
            )
        }
    } else {
        LazyColumn(
            modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = CosmosSideMargin, vertical = 12.dp),
        ) {
            items(list) { part ->
                val gap = if (part.last) 12.dp else 0.dp
                when (part.heading) {
                    0 -> Text(
                        part.text,
                        Modifier.padding(bottom = gap),
                        color = light.soft,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                    else -> Text(
                        part.text,
                        Modifier.padding(top = if (part.heading == 2) 16.dp else 8.dp, bottom = gap),
                        color = light.ink,
                        style = CosmosType.Caption,
                    )
                }
            }
        }
    }
}
