package com.gbros.tabslite.ui.tab

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.R

/** A yellow star marks a manual override; a blue star marks an automatic optimization or simplification. */
@Composable
internal fun SavedShapeMarker(modifier: Modifier = Modifier, automaticallyOptimized: Boolean = false, simplified: Boolean = false) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val tint = if (automaticallyOptimized || simplified) {
        if (dark) Color(0xFF69C9FF) else Color(0xFF1565C0)
    } else {
        if (dark) Color(0xFFEAB54F) else Color(0xFF956000)
    }
    Icon(
        imageVector = Icons.Default.Star,
        contentDescription = stringResource(when {
            simplified -> R.string.chord_simplified_marker
            automaticallyOptimized -> R.string.chord_automatically_optimized_marker
            else -> R.string.chord_manually_saved_marker
        }),
        tint = tint,
        modifier = modifier.size(12.dp),
    )
}
