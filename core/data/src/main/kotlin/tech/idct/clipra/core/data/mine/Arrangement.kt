package tech.idct.clipra.core.data.mine

/** An order of tools by id, and the ones put away in the drawer. */
data class Arrangement(
    val shown: List<String> = emptyList(),
    val hidden: List<String> = emptyList(),
)

/** What a bar shows and what its drawer holds. */
data class Arranged<T>(val shown: List<T>, val hidden: List<T>)

/**
 * [all] tools as [saved] arranges them. Ids nobody knows are ignored, without leaving a hole; a bar
 * left with none of its own starts over. A tool that is new since it
 * was saved comes last: on the bar, or in the drawer if it [startsHidden].
 */
fun <T> arrange(
    all: List<T>,
    saved: Arrangement?,
    id: (T) -> String,
    startsHidden: (T) -> Boolean = { false },
): Arranged<T> {
    val (away, out) = all.partition(startsHidden)
    val known = all.associateBy(id)
    val shown = saved?.shown.orEmpty().distinct().mapNotNull(known::get)
    if (saved == null || (shown.isEmpty() && saved.shown.isNotEmpty())) return Arranged(out, away)
    val hidden = (saved.hidden.distinct() - saved.shown.toSet()).mapNotNull(known::get)
    val placed = (shown + hidden).map(id).toSet()
    return Arranged(
        shown + out.filter { id(it) !in placed },
        hidden + away.filter { id(it) !in placed },
    )
}

/**
 * The [defaults] places, each with the tool [saved] puts there. A place whose tool is unknown gets
 * the first default that is on none.
 */
fun <T> fillPlaces(
    defaults: List<T>,
    all: List<T>,
    saved: Arrangement?,
    id: (T) -> String,
): Arranged<T> {
    val known = all.associateBy(id)
    val wanted = defaults.indices.map { saved?.shown?.getOrNull(it)?.let(known::get) }
    val kept = wanted.mapIndexed { i, tool ->
        tool?.takeIf { wanted.indexOfFirst { other -> other != null && id(other) == id(it) } == i }
    }
    val used = kept.filterNotNull().map(id).toMutableSet()
    val places = kept.map { tool ->
        tool ?: defaults.first { id(it) !in used }.also { used += id(it) }
    }
    return Arranged(places, all.filter { id(it) !in used })
}
