package tech.idct.clipra.feature.home

import tech.idct.clipra.core.models.AiModel
import tech.idct.clipra.core.models.ModelGroup
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** The day a project was last edited, as the phone's cards say it. */
sealed interface EditedDay {
    data object Today : EditedDay

    data object Yesterday : EditedDay

    data class On(val date: LocalDate, val thisWeek: Boolean) : EditedDay {
        /** "thứ Tư" within a week, else "12 thg 12". */
        fun text(locale: Locale): String {
            if (!thisWeek) return date.format(DateTimeFormatter.ofPattern("d MMM", locale))
            val name = date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
            // In a line, Vietnamese writes "thứ Tư".
            return if (locale.language == "vi") name.replaceFirstChar { it.lowercase() } else name
        }
    }

    companion object {
        fun of(
            nowMillis: Long,
            thenMillis: Long,
            zone: ZoneId = ZoneId.systemDefault(),
        ): EditedDay {
            val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
            val day = Instant.ofEpochMilli(thenMillis).atZone(zone).toLocalDate()
            return when (val days = ChronoUnit.DAYS.between(day, today)) {
                in Long.MIN_VALUE..0 -> Today
                1L -> Yesterday
                else -> On(day, thisWeek = days < 7)
            }
        }
    }
}

/** A duration as the design shows it, "0:42", "2:05", "1:02:03". */
fun formatDuration(us: Long): String {
    val totalSeconds = us / 1_000_000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

/**
 * The AI card's status (Main board): ready once a captions model is on the phone, naming the
 * downloaded models group by group, as "Whisper Base · DeepFilterNet 3"; null before that, when
 * the card says what the models are for. [whisper] names a captions model ("Whisper %1$s").
 */
fun aiStatus(installed: List<AiModel>, whisper: String, locale: Locale): AiStatus? {
    if (installed.none { it.group == ModelGroup.Captions }) return null
    val names = installed.sortedBy { it.group.ordinal }.map { model ->
        if (model.group == ModelGroup.Captions) whisper.format(model.name) else model.title(locale)
    }
    return AiStatus(ready = true, summary = names.joinToString(" · "))
}
