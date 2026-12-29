package app.absentmotion.ui.cosmos

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.absentmotion.R
import app.absentmotion.platform.LocalContext
import app.absentmotion.ui.theme.CosmosSide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class SilkPressMasks(
    val edit: ImageBitmap,
    val effect: ImageBitmap,
)

private var cachedMasks: SilkPressMasks? = null

@Composable
internal fun rememberSilkPressMasks(): SilkPressMasks? {
    val context = LocalContext.current
    return produceState(cachedMasks, context) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.Default) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                val decoded = BitmapFactory.decodeResource(context.resources, R.drawable.silk_home, opts)
                    ?: return@runCatching null
                val w = decoded.width
                val h = decoded.height
                val src = IntArray(w * h)
                decoded.getPixels(src, 0, w, 0, 0, w, h)
                decoded.recycle()

                val editPx = IntArray(w * h)
                val effectPx = IntArray(w * h)
                for (i in src.indices) {
                    val p = src[i]
                    val a = (p ushr 24) and 0xFF
                    if (a < 16) continue
                    val r = (p ushr 16) and 0xFF
                    val g = (p ushr 8) and 0xFF
                    val b = p and 0xFF
                    val black = a shl 24
                    if (b > r + 20 && b > g) effectPx[i] = black
                    else if (r > b + 35 && r > 80) editPx[i] = black
                }
                val editBmp = Bitmap.createBitmap(editPx, w, h, Bitmap.Config.ARGB_8888)
                val effectBmp = Bitmap.createBitmap(effectPx, w, h, Bitmap.Config.ARGB_8888)
                SilkPressMasks(editBmp.asImageBitmap(), effectBmp.asImageBitmap()).also { cachedMasks = it }
            }.getOrNull()
        }
    }.value
}

internal fun SilkPressMasks.forSide(side: CosmosSide): ImageBitmap =
    if (side == CosmosSide.Effect) effect else edit
