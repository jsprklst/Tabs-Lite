package com.gbros.tabslite.ui.tab

/** One rendered lyric/text line, including the chords attached to it. Coordinates are in pixels. */
data class AdaptiveLine(val top: Float, val bottom: Float, val chords: List<String>)

internal data class AdaptiveWindow(val top: Float, val bottom: Float, val chords: List<String>, val upcoming: List<String> = emptyList())

/** Fixed reading band, with continuous transitions as the header/footer enter or leave the viewport. */
internal fun adaptiveWindow(
    lines: List<AdaptiveLine>,
    top: Float,
    bottom: Float,
    bandHeight: Float,
    startWeight: Float = 0f,
    endWeight: Float = 0f,
): AdaptiveWindow? {
    if (bottom <= top || bandHeight <= 0f) return null
    val sorted = lines.sortedBy { it.top }
    val visible = sorted.filter { it.bottom > top && it.top < bottom }
    if (visible.isEmpty()) return null
    val leading = visible.first().top.coerceAtLeast(top)
    val trailing = visible.last().bottom.coerceAtMost(bottom)
    val start = startWeight.coerceIn(0f, 1f)
    val end = endWeight.coerceIn(0f, 1f)
    // Only shrink the band if the entire viewport or the entire short song cannot fit it.
    val height = minOf(bandHeight, bottom - top,
        if (start == 1f && end == 1f) trailing - leading else bottom - top)
    val centered = (top + bottom - height) / 2f
    val first = leading.coerceIn(top, bottom - height)
    val last = (trailing - height).coerceIn(top, bottom - height)
    val bandTop = centered + (first - centered) * start + (last - centered) * end * (1f - start)
    val bandBottom = bandTop + height
    // Include any line that crosses the band, even if only partially visible.
    val selected = visible.filter { it.bottom > bandTop && it.top < bandBottom }
    val carry = if (selected.firstOrNull()?.chords.isNullOrEmpty()) {
        val before = selected.firstOrNull()?.top ?: bandTop
        sorted.lastOrNull { it.bottom <= before && it.chords.isNotEmpty() }?.chords?.lastOrNull()
    } else null
    val current = (listOfNotNull(carry) + selected.flatMap { it.chords }).distinct()
    val next = sorted.filter { it.top >= bandBottom }
        .take(2).flatMap { it.chords }.distinct().filterNot { it in current }
    return AdaptiveWindow(bandTop, bandBottom, current, next)
}

/** Progress in from either end: 1 at the limit, 0 once the header/footer has left the viewport. */
internal fun adaptiveEdgeWeight(atLimit: Boolean, distance: Int?, extent: Int?): Float =
    if (atLimit) 1f else if (distance == null || extent == null || extent <= 0) 0f
    else (1f - distance.toFloat() / extent).coerceIn(0f, 1f)

/** Keep other diagrams reachable, after the chords in the four-line window. */
internal fun <T> prioritizeChords(chords: List<T>, priority: List<String>, name: (T) -> String): List<T> {
    if (priority.isEmpty()) return chords
    val order = priority.withIndex().associate { it.value to it.index }
    return chords.sortedBy { order[name(it)] ?: Int.MAX_VALUE }
}


/** Use first occurrence in the window, then first occurrence in the look-ahead. */
internal fun adaptivePriority(current: List<String>, upcoming: List<String>): List<String> =
    (current + upcoming).distinct()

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


/** Fit one more card only if it requires at most a 4% width reduction.
 * Use integer pixels, matching the layout's rounded card and gap widths. */
internal fun nearFitChordCardWidth(available: Int, cardWidth: Int, gap: Int): Int {
    if (available <= 0 || cardWidth <= 0 || gap < 0) return cardWidth
    val currentCount = ((available + gap) / (cardWidth + gap)).coerceAtLeast(1)
    val nextCount = currentCount + 1
    val nextWidth = (available - (nextCount - 1) * gap) / nextCount
    return if (nextWidth in 1 until cardWidth && nextWidth >= cardWidth * 0.96f) nextWidth else cardWidth
}
