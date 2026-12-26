package tech.idct.clipra.feedback

import android.graphics.Bitmap
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

/** Why there is a note: the user wrote it, or the app closed or stood still by itself. */
@Serializable
enum class NoteKind { Note, Crash, Freeze }

/** What a note says in words: `note.json`. */
@Serializable
data class NoteText(
    val kind: NoteKind = NoteKind.Note,
    val time: Long = System.currentTimeMillis(),
    val words: String = "",
    val place: Place = Place(),
    val phone: Map<String, String> = emptyMap(),
)

/** What lies beside the words. */
class NoteFiles(
    val picture: Bitmap? = null,
    val log: File? = null,
    val project: File? = null,
    val trace: String? = null,
)

/**
 * The notes, a folder each in [folder]. A note is written under a hidden name and renamed once it
 * is whole, so what is there is never half a note.
 */
class FeedbackStore(private val folder: File) {
    /** Writes a note and gives its folder; throws [IOException] with nothing left behind. */
    fun save(text: NoteText, files: NoteFiles): File {
        val at = Instant.ofEpochMilli(text.time).atZone(ZoneId.systemDefault())
        val id = "${ID_TIME.format(at)}-${UUID.randomUUID().toString().take(ID_TAIL)}"
        val half = File(folder, ".$id")
        try {
            if (!half.mkdirs()) throw IOException("No folder for the note")
            File(half, TEXT).writeText(NoteJson.encodeToString(text))
            File(half, LINE).writeText(inboxLine(id, LINE_TIME.format(at), text) + "\n")
            files.picture?.let { picture ->
                File(half, PICTURE).outputStream().use {
                    if (!picture.compress(Bitmap.CompressFormat.PNG, 100, it)) {
                        throw IOException("No picture")
                    }
                }
            }
            files.log?.takeIf { it.isFile }?.copyTo(File(half, LOG))
            files.project?.copyTo(File(half, PROJECT))
            files.trace?.let { File(half, TRACE).writeText(it) }
            val whole = File(folder, id)
            if (!half.renameTo(whole)) throw IOException("The note was not kept")
            return whole
        } catch (e: IOException) {
            half.deleteRecursively()
            throw e
        }
    }

    /** Lets go of the notes that are on the computer, and of what a stopped app left half done. */
    fun dropPulled() {
        folder.listFiles().orEmpty()
            .filter { it.name.startsWith(".") || File(it, PULLED).exists() }
            .forEach { it.deleteRecursively() }
    }

    companion object {
        const val TEXT = "note.json"
        const val LINE = "line.txt"
        const val PICTURE = "screen.png"
        const val LOG = "log.txt"
        const val PROJECT = "project.json"
        const val TRACE = "crash.txt"

        /** `scripts/feedback/pull.sh` leaves this in a note it has taken. */
        const val PULLED = "pulled"

        private const val ID_TAIL = 4
        private val ID_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
        private val LINE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    }
}

internal val NoteJson = Json {
    prettyPrint = true
    encodeDefaults = true
    ignoreUnknownKeys = true
}

/** The note's line in docs/INBOX.md: when, where, and the words on one line. */
internal fun inboxLine(id: String, time: String, text: NoteText): String {
    val at = text.place.at
    val where = listOfNotNull(
        text.place.screen.removeSuffix("Route").ifEmpty { null },
        at["mode"],
        at["panel"],
        at["playheadUs"]?.toLongOrNull()?.let { "${it / US_PER_MS} ms" },
    ).joinToString(" · ")
    val words = text.words.split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")
    val said = when (text.kind) {
        NoteKind.Note -> if (words.isEmpty()) "(no words, see the picture)" else "\"$words\""
        NoteKind.Crash -> "crashed: $words"
        NoteKind.Freeze -> "froze: $words"
    }
    return listOf("- $time", where, said, "`app/build/feedback/$id`")
        .filter { it.isNotEmpty() }
        .joinToString(" · ")
}

private const val US_PER_MS = 1_000
