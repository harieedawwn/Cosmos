package app.absentmotion.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.platform.LocalConfiguration
import app.absentmotion.R
import app.absentmotion.i18n.AppLanguage
import app.absentmotion.i18n.applyLanguage
import app.absentmotion.i18n.currentLanguage
import app.absentmotion.platform.DialogStatusBarIcons
import app.absentmotion.platform.LocalContext
import app.absentmotion.platform.sheetDialogProperties
import app.absentmotion.ui.editor.PhoneScreen
import app.absentmotion.ui.editor.PanelIcons
import app.absentmotion.ui.theme.Am
import java.util.Locale

@Composable
fun LanguageDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val current = remember { currentLanguage(context) }
    Dialog(onClose, sheetDialogProperties()) {
        PhoneScreen {
            DialogStatusBarIcons(darkIcons = Am.Card.luminance() > 0.5f)
            Column(Modifier.fillMaxSize().background(Am.SheetBg).navigationBarsPadding()) {
                TitleBar(stringResource(R.string.settings_language), HomeIcons.Close, stringResource(R.string.action_close), onClose)
                LanguageList(current, current, Modifier.weight(1f)) { language ->
                    onClose()
                    if (language != current) applyLanguage(context, language)
                }
            }
        }
    }
}

@Composable
private fun LanguageList(top: AppLanguage, chosen: AppLanguage, modifier: Modifier, onPick: (AppLanguage) -> Unit) {
    val ui = LocalConfiguration.current.locales[0] ?: Locale.ENGLISH
    val order = remember(top) { AppLanguage.suggestedOrder(top) }
    val columns = app.absentmotion.ui.adaptive.LocalAdaptiveSpace.current?.columns ?: 1
    if (columns > 1) {
        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
            androidx.compose.foundation.lazy.grid.GridCells.Fixed(columns), modifier.fillMaxWidth().selectableGroup(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = top.tag, span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) { LanguageRow(top, top == chosen, ui) { onPick(top) } }
            item(key = "others", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(R.string.onboarding_language_others), Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp),
                    color = Am.HomeMid, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                )
            }
            items(order.drop(1).size, key = { order.drop(1)[it].tag }) { i -> order.drop(1)[i].let { language -> LanguageRow(language, language == chosen, ui) { onPick(language) } } }
        }
        return
    }
    LazyColumn(
        modifier.fillMaxWidth().selectableGroup(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = top.tag) { LanguageRow(top, top == chosen, ui) { onPick(top) } }
        item(key = "others") {
            Text(
                stringResource(R.string.onboarding_language_others), Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp),
                color = Am.HomeMid, fontSize = 13.sp, fontWeight = FontWeight.Medium,
            )
        }
        items(order.drop(1), key = { it.tag }) { language -> LanguageRow(language, language == chosen, ui) { onPick(language) } }
    }
}

@Composable
private fun LanguageRow(language: AppLanguage, chosen: Boolean, ui: Locale, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val local = remember(language, ui) { Locale.forLanguageTag(when (language.tag) { "zh-TW" -> "zh-Hant"; "zh-CN" -> "zh-Hans"; else -> language.tag }).getDisplayName(ui).replaceFirstChar { it.titlecase(ui) } }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 62.dp).clip(shape).background(Am.Card)
            .border(2.dp, if (chosen) Am.Navy else Color.Transparent, shape)
            .selectable(chosen, role = Role.RadioButton, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(language.nativeName, color = Am.HomeInk, fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            if (!local.equals(language.nativeName, ignoreCase = true)) Text(local, color = Am.HomeMid, fontSize = 13.sp, maxLines = 1)
        }
        Box(Modifier.size(24.dp)) { if (chosen) Icon(PanelIcons.Check, null, Modifier.size(24.dp), tint = Am.Navy) }
    }
}
