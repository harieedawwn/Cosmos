package tech.idct.clipra.feature.editor.track

import java.text.DecimalFormatSymbols
import java.util.Locale

/** "0:08": minutes and seconds, as on the ruler and in a project's length. */
fun clockTime(us: Long): String {
    val seconds = us / 1_000_000
    return "%d:%02d".format(Locale.ROOT, seconds / 60, seconds % 60)
}

/** "0:08,0": with tenths, after the user's decimal sign. */
fun clockTenths(us: Long, locale: Locale = Locale.getDefault()): String {
    val tenths = us / 100_000
    val point = DecimalFormatSymbols.getInstance(locale).decimalSeparator
    return "${clockTime(us)}$point${tenths % 10}"
}

/** "3,2": a length in seconds with one decimal, for a sentence that says "seconds" itself. */
fun secondsText(us: Long, locale: Locale = Locale.getDefault()): String =
    String.format(locale, "%.1f", us / 1_000_000.0)
