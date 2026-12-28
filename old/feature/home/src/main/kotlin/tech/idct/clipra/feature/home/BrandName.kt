package tech.idct.clipra.feature.home

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import tech.idct.clipra.core.designsystem.ClipraTheme

/** The word Cosmos with the number of this build small under it, so nobody has to look for it. */
@Composable
internal fun BrandName(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val version = remember(context) {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }
    Column(modifier) {
        Text(
            text = stringResource(R.string.home_brand),
            style = ClipraTheme.typography.brand,
            color = ClipraTheme.colors.textPrimary,
        )
        if (version != null) {
            Text(
                text = version,
                style = ClipraTheme.typography.meta,
                color = ClipraTheme.colors.textSecondary,
                modifier = Modifier.testTag("home-version"),
            )
        }
    }
}
