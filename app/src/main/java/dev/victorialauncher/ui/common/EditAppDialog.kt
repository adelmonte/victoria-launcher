// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.victorialauncher.R
import androidx.compose.ui.res.stringResource

/** Rename an app or swap its icon. Shared by the home screen and the A-Z list. */
@Composable
fun EditAppDialog(
    currentName: String,
    onConfirmName: (String?) -> Unit,
    /** Receives whatever is typed, because picking an icon navigates away from this dialog. */
    onChangeIcon: (String) -> Unit,
    onDismiss: () -> Unit,
    /** Other names search finds it by (#206); null leaves the field out. */
    currentNickname: String? = null,
    onConfirmNickname: (String?) -> Unit = {},
    /** Words search finds it by, comma-separated; null leaves the field out. */
    currentTags: String? = null,
    onConfirmTags: (String?) -> Unit = {},
) {
    var text by remember { mutableStateOf(currentName) }
    var nickname by remember { mutableStateOf(currentNickname.orEmpty()) }
    var tags by remember { mutableStateOf(currentTags.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_edit_icon_and_name)) },
        text = {
            Column {
                OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text(stringResource(R.string.home_display_name_label)) })
                if (currentNickname != null) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = nickname,
                        onValueChange = { nickname = it },
                        label = { Text(stringResource(R.string.search_nickname_label)) },
                        supportingText = { Text(stringResource(R.string.search_nickname_hint)) },
                    )
                }
                if (currentTags != null) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = tags,
                        onValueChange = { tags = it },
                        label = { Text(stringResource(R.string.search_tags_label)) },
                        supportingText = { Text(stringResource(R.string.search_tags_hint)) },
                    )
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { onChangeIcon(text) }) { Text(stringResource(R.string.action_change_icon)) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirmNickname(nickname); if (currentTags != null) onConfirmTags(tags); onConfirmName(text) }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onConfirmNickname(null); onConfirmName(null) }) { Text(stringResource(R.string.action_reset)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    )
}