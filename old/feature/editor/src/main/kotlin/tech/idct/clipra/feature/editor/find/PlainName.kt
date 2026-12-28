package tech.idct.clipra.feature.editor.find

import java.text.Normalizer

/** [text] in small letters without its marks, so "am" finds "Ấm". */
internal fun plain(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD)
    .replace(MARKS, "")
    .lowercase()
    .replace('đ', 'd')

private val MARKS = Regex("\\p{Mn}+")
