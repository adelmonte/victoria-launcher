// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.victorialauncher.data.Folder
import dev.victorialauncher.R
import androidx.compose.ui.res.stringResource

/**
 * Pick an existing folder for an app, or name a new one. Used from both the favorites menu
 * and the A-Z list, so there is one way to build folders wherever you are.
 */
@Composable
fun FolderPickerDialog(
    appLabel: String,
    folders: List<Folder>,
    /**
     * How many of a folder's members have a row to draw right now, rather than how many keys
     * it stores. The two differ by exactly the number of that folder's apps inside a locked
     * private space, and the home screen's own badge already counts the live ones — so a
     * dialog counting stored keys beside it would say, folder by folder, how many are in there.
     */
    memberCount: (Folder) -> Int,
    onPickFolder: (Folder) -> Unit,
    onCreateFolder: (String) -> Unit,
    /** Tags a new folder can be linked to; empty leaves the choice out. */
    tags: List<String> = emptyList(),
    onCreateTagFolder: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    var creating by remember { mutableStateOf(folders.isEmpty()) }
    var newName by remember { mutableStateOf("") }
    var choosingTag by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.folder_picker_title, appLabel)) },
        text = {
            // Scrolls, or past about seven folders the New folder row below them was pushed out
            // of the dialog and no more could be made (#183).
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (choosingTag) {
                    Text(
                        stringResource(R.string.folder_new_tag_detail),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                    TagChoices(tags, onCreateTagFolder)
                } else if (!creating) {
                    folders.forEach { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPickFolder(folder) }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Folder, contentDescription = null)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(folder.name, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    stringResource(R.string.folder_picker_app_count, memberCount(folder)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { creating = true }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.folder_picker_new), style = MaterialTheme.typography.bodyLarge)
                    }
                    if (tags.isNotEmpty()) NewTagFolderRow { choosingTag = true }
                } else {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.home_folder_name_label)) },
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.folder_picker_new_detail),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                    // With no folders yet the dialog opens here, past the list and its row.
                    if (tags.isNotEmpty()) NewTagFolderRow { choosingTag = true }
                }
            }
        },
        confirmButton = {
            if (creating && !choosingTag) {
                TextButton(
                    onClick = { if (newName.isNotBlank()) onCreateFolder(newName.trim()) },
                ) { Text(stringResource(R.string.action_create)) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}