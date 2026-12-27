package com.gbros.tabslite.ui.tab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.R

/** Choose a suggested key explicitly; calculating or dismissing never changes the tab. */
@Composable
internal fun SmartTransposeDialog(
    state: SmartTransposeUiState,
    onDismiss: () -> Unit,
    onApply: (Int) -> Unit,
) {
    if (state == SmartTransposeUiState.Closed) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.smart_transpose_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (state) {
                    SmartTransposeUiState.Closed -> Unit
                    SmartTransposeUiState.Loading -> {
                        CircularProgressIndicator()
                        Text(stringResource(R.string.smart_transpose_loading))
                    }
                    SmartTransposeUiState.Unavailable -> Text(stringResource(R.string.smart_transpose_unavailable))
                    is SmartTransposeUiState.Ready -> {
                        val best = state.options.first()
                        Text(stringResource(R.string.smart_transpose_description))
                        if (state.options.size < 12) {
                            Text(stringResource(R.string.smart_transpose_coverage, state.options.size),
                                style = MaterialTheme.typography.bodySmall)
                        }
                        // Show the three easiest complete keys and always the original written key.
                        val visible = (state.options.take(3).map { it.steps } +
                            state.options.filter { it.steps == state.currentSteps }.map { it.steps } + 0).distinct()
                        for (steps in visible) {
                            val label = when {
                                steps == 0 -> stringResource(R.string.smart_transpose_original)
                                steps > 0 -> stringResource(R.string.smart_transpose_positive, steps)
                                else -> stringResource(R.string.smart_transpose_negative, steps)
                            }
                            val details = listOfNotNull(
                                stringResource(R.string.smart_transpose_recommended).takeIf { steps == best.steps },
                                stringResource(R.string.smart_transpose_current).takeIf { steps == state.currentSteps },
                            ).joinToString(" · ")
                            TextButton(onClick = { onApply(steps) }, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(label)
                                    if (details.isNotEmpty()) Text(details, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}
