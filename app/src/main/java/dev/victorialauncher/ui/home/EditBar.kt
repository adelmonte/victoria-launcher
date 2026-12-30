// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.victorialauncher.R

/** Edit layout's own actions, fixed at the bottom so no amount of scrolling loses them. */
@Composable
fun EditBar(
    actions: EditActions,
    onDone: () -> Unit,
    onEditScrubBand: () -> Unit,
    onLook: () -> Unit,
    /** Whether to say that parts of the screen can be tapped. */
    hint: Boolean,
    modifier: Modifier = Modifier,
) {
    var confirmCancel by remember { mutableStateOf(false) }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        tonalElevation = 3.dp,
    ) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp)) {
            if (hint) {
                Text(
                    stringResource(R.string.edit_hint),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.SpaceEvenly) {
                BarAction(Icons.Filled.Close, stringResource(R.string.action_cancel)) {
                    if (actions.changed) confirmCancel = true else actions.onCancel()
                }
                BarAction(
                    Icons.AutoMirrored.Filled.Undo,
                    stringResource(R.string.edit_undo),
                    enabled = actions.canUndo,
                    onClick = actions.onUndo,
                )
                BarAction(Icons.Filled.Height, stringResource(R.string.edit_az_range), onClick = onEditScrubBand)
                BarAction(Icons.Filled.Tune, stringResource(R.string.edit_look), onClick = onLook)
                BarAction(Icons.Filled.Done, stringResource(R.string.action_done), onClick = onDone)
            }
        }
    }

    if (confirmCancel) {
        AlertDialog(
            onDismissRequest = { confirmCancel = false },
            title = { Text(stringResource(R.string.edit_discard_title)) },
            confirmButton = {
                TextButton(onClick = { confirmCancel = false; actions.onCancel() }) {
                    Text(stringResource(R.string.edit_discard))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmCancel = false }) { Text(stringResource(R.string.edit_keep)) }
            },
        )
    }
}

/** An icon over its name, each taking an equal share of the bar. */
@Composable
private fun RowScope.BarAction(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.weight(1f),
        // Five share the bar: a button's usual side padding would break longer names mid-word,
        // and without it the usual pill shape would clip their ends.
        shape = RoundedCornerShape(8.dp),
        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null)
            Text(label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
