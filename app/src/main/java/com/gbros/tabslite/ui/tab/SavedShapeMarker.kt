package com.gbros.tabslite.ui.tab

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.R

/** A reset glyph marks a manual override; a blue star marks automatic optimization. */
@Composable
internal fun SavedShapeMarker(modifier: Modifier = Modifier, automaticallyOptimized: Boolean = false) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val tint = if (automaticallyOptimized) {
        if (dark) Color(0xFF69C9FF) else Color(0xFF1565C0)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Icon(
        imageVector = if (automaticallyOptimized) Icons.Default.Star else Icons.Default.Refresh,
        contentDescription = stringResource(if (automaticallyOptimized)
            R.string.chord_automatically_optimized_marker else R.string.chord_manually_saved_marker),
        tint = tint,
        modifier = modifier.size(12.dp),
    )
}
