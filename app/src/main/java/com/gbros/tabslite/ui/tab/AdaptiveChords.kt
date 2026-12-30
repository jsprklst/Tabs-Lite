package com.gbros.tabslite.ui.tab

/** One rendered lyric/text line, including the chords attached to it. Coordinates are in pixels. */
data class AdaptiveLine(val top: Float, val bottom: Float, val chords: List<String>)

internal data class AdaptiveWindow(val top: Float, val bottom: Float, val chords: List<String>, val upcoming: List<String> = emptyList())

/** Four consecutive rendered lines, centered in the readable viewport, with a slight look-ahead. */
internal fun adaptiveWindow(lines: List<AdaptiveLine>, top: Float, bottom: Float): AdaptiveWindow? {
    if (bottom <= top) return null
    val visible = lines.filter { it.bottom > top && it.top < bottom }.sortedBy { it.top }
    if (visible.isEmpty()) return null
    val center = (top + bottom) / 2
    val count = minOf(4, visible.size)
    val start = visible.indices.take(visible.size - count + 1).minBy { index ->
        // Put the center between the second and third lines where possible.
        kotlin.math.abs((visible[index].top + visible[index + count - 1].bottom) / 2 - center)
    }
    val selected = visible.subList(start, start + count)
    // The first visible lyric may still be under the previous line's sustained chord.
    val carry = if (selected.first().chords.isEmpty()) {
        lines.filter { it.bottom <= selected.first().top && it.chords.isNotEmpty() }.maxByOrNull { it.bottom }?.chords?.lastOrNull()
    } else null
    val current = (listOfNotNull(carry) + selected.flatMap { it.chords }).distinct()
    val next = lines.filter { it.top >= selected.last().bottom }.sortedBy { it.top }
        .take(2).flatMap { it.chords }.distinct().filterNot { it in current }
    return AdaptiveWindow(
        selected.first().top.coerceAtLeast(top),
        selected.last().bottom.coerceAtMost(bottom),
        current,
        next,
    )
}

/** Keep other diagrams reachable, after the chords in the four-line window. */
internal fun <T> prioritizeChords(chords: List<T>, priority: List<String>, name: (T) -> String): List<T> {
    if (priority.isEmpty()) return chords
    val order = priority.withIndex().associate { it.value to it.index }
    return chords.sortedBy { order[name(it)] ?: Int.MAX_VALUE }
}


/** Preserve the order of continuing chords within each priority group; new chord names go after them. */
internal fun stableAdaptivePriority(previous: List<String>, current: List<String>, upcoming: List<String>): List<String> {
    fun stable(group: List<String>) = (previous.filter { it in group } + group).distinct()
    val active = stable(current)
    return active + stable(upcoming.filterNot { it in active })
}

/** Snap only at the end of a resize, to the closest size that fits a whole number of diagrams. */
internal fun snapPinnedChordScale(requested: Float, width: Float, cardWidth: Float, gap: Float): Float {
    val safe = if (requested.isFinite()) requested.coerceIn(0.5f, 1.25f) else 1f
    if (!width.isFinite() || width <= 0f || cardWidth <= 0f || gap < 0f) return safe
    // A little slack for rounding each individual card and gap to device pixels.
    val usable = width - 1f
    val most = ((usable + gap) / (cardWidth * 0.5f + gap)).toInt().coerceIn(0, 100)
    val fits = (1..most).map { count -> (usable - (count - 1) * gap) / (count * cardWidth) }
        .filter { it in 0.5f..1.25f }
    return fits.minByOrNull { kotlin.math.abs(it - safe) } ?: safe
}
