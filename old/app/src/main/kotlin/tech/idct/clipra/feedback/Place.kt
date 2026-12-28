package tech.idct.clipra.feedback

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.navigation.NavBackStackEntry
import kotlinx.serialization.Serializable
import tech.idct.clipra.core.model.OnScreen
import java.io.File

/** Where in the app something was: the screen, and what it shows, by name. */
@Serializable
data class Place(val screen: String = "", val at: Map<String, String> = emptyMap()) {
    val projectId: String? get() = at["projectId"]

    /** The project's document, with the media named in it but none of the media itself. */
    fun project(context: Context): File? = projectId
        ?.let { File(context.filesDir, "projects/$it/project.json") }
        ?.takeIf { it.isFile }
}

/** The screen last opened, for a crash, which may come on any thread. */
@Volatile
internal var lastPlace = Place()

/** The screen of [entry] with what it was opened with; the screen itself says the rest. */
internal fun placeOf(entry: NavBackStackEntry?): Place {
    // A typed route: tech.idct…EditorRoute/{projectId}?pickMedia={pickMedia}
    val route = entry?.destination?.route ?: return Place()
    val arguments = entry.arguments

    @Suppress("DEPRECATION")
    val given = entry.destination.arguments.keys.mapNotNull { name ->
        arguments?.get(name)?.let { name to it.toString() }
    }
    val screen = route.substringBefore('/').substringBefore('?').substringAfterLast('.')
    return Place(screen, given.toMap())
}

/** Everything known about the screen in front now. Call on the main thread. */
internal fun placeNow(entry: NavBackStackEntry?): Place {
    val place = placeOf(entry)
    val more = runCatching { OnScreen.details?.invoke() }.getOrNull().orEmpty()
    return place.copy(at = place.at + more)
}

/** Keeps [place] for this run's crash, and with Android for a freeze, which ends the app. */
internal fun rememberPlace(context: Context, place: Place) {
    lastPlace = place
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
    val summary = "${place.screen}|${place.projectId.orEmpty()}".toByteArray()
    if (summary.size > SUMMARY_BYTES) return
    context.getSystemService(ActivityManager::class.java).setProcessStateSummary(summary)
}

internal fun placeFrom(summary: ByteArray?): Place {
    val parts = summary?.decodeToString()?.split('|') ?: return Place()
    val project = parts.getOrNull(1)?.takeIf { it.isNotEmpty() }
    return Place(parts[0], if (project == null) emptyMap() else mapOf("projectId" to project))
}

/** What Android takes at most. */
private const val SUMMARY_BYTES = 128
