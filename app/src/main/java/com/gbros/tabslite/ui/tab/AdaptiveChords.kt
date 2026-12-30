package com.gbros.tabslite.ui.tab

/** One rendered lyric/text line, including the chords attached to it. Coordinates are in pixels. */
data class AdaptiveLine(val top: Float, val bottom: Float, val chords: List<String>)

internal data class AdaptiveWindow(val top: Float, val bottom: Float, val chords: List<String>)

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
    return AdaptiveWindow(
        selected.first().top.coerceAtLeast(top),
        selected.last().bottom.coerceAtMost(bottom),
        selected.flatMap { it.chords }.distinct(),
    )
}

/** Keep other diagrams reachable, after the chords in the four-line window. */
internal fun <T> prioritizeChords(chords: List<T>, priority: List<String>, name: (T) -> String): List<T> {
    if (priority.isEmpty()) return chords
    val order = priority.withIndex().associate { it.value to it.index }
    return chords.sortedBy { order[name(it)] ?: Int.MAX_VALUE }
}
