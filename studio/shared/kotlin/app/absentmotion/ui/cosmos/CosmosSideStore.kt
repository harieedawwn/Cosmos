package app.absentmotion.ui.cosmos

import android.content.Context
import app.absentmotion.ui.theme.CosmosSide
import java.util.concurrent.ConcurrentHashMap

/**
 * Remembers whether each project was last open on the Edit or Effect side.
 * Stored separately from the scene XML so switching sides never adds an undo step
 * or breaks older saved projects.
 */
object CosmosSideStore {
    private const val PREFS = "cosmos_editor_sides"
    private val cache = ConcurrentHashMap<String, CosmosSide>()

    fun load(context: Context?, projectId: String): CosmosSide? {
        cache[projectId]?.let { return it }
        val prefs = context?.applicationContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE) ?: return null
        val saved = prefs.getString(projectId, null) ?: return null
        val side = when (saved) {
            "edit" -> CosmosSide.Edit
            "effect" -> CosmosSide.Effect
            else -> return null
        }
        cache[projectId] = side
        return side
    }

    fun save(context: Context?, projectId: String, side: CosmosSide) {
        cache[projectId] = side
        val prefs = context?.applicationContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE) ?: return
        prefs.edit().putString(projectId, if (side == CosmosSide.Effect) "effect" else "edit").apply()
    }

    fun clearMemoryForTest() {
        cache.clear()
    }
}
