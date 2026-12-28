package tech.idct.clipra.feature.editor.find

import tech.idct.clipra.core.data.mine.MyCosmos

/** Something Tìm lệnh can find and do. */
internal class Command(
    val id: String,
    val name: String,
    /** What it is, such as a tool. */
    val kind: String,
    val icon: Int,
    /** The tools it stands with, such as Transitions, whose name finds it too. */
    group: String = "",
    val run: () -> Unit,
) {
    private val plainName = plain(name)
    private val plainGroup = plain(group)

    /** Its id is its English name, for who looks for "blur" in a Vietnamese app. */
    private val plainId = id.substringAfter(':').replace('-', ' ').lowercase()

    /** How well it fits [typed], already [plain]: 0 is best, null is not at all. */
    fun fit(typed: String): Int? = when {
        plainName.startsWith(typed) -> 0
        " $typed" in plainName -> 1
        typed in plainName -> 2
        plainId.startsWith(typed) || " $typed" in plainId -> 3
        plainGroup.startsWith(typed) || " $typed" in plainGroup -> 4
        else -> null
    }
}

/** The commands for [typed], the best first; with nothing typed the [recent] ones, then all. */
internal fun find(all: List<Command>, typed: String, recent: List<String>): List<Command> {
    val words = plain(typed.trim())
    if (words.isEmpty()) {
        val last = recent.mapNotNull { id -> all.firstOrNull { it.id == id } }
        return last + (all - last.toSet())
    }
    return all.mapNotNull { command -> command.fit(words)?.let { it to command } }
        .sortedBy { it.first }
        .map { it.second }
}

/** With [id] as the last command used, when they are remembered. */
internal fun MyCosmos.used(id: String): MyCosmos = if (recentCommands) {
    copy(recent = (listOf(id) + (recent - id)).take(MyCosmos.RECENT))
} else {
    this
}
