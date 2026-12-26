// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.victorialauncher.R
import dev.victorialauncher.data.Folder
import dev.victorialauncher.data.Prefs
import dev.victorialauncher.data.folderToken

/** A home screen folder linked to [tag], named after its last level. Returns its id. */
internal suspend fun createTagFolder(prefs: Prefs, tag: String): String {
    val folder = Folder(
        id = System.currentTimeMillis().toString(36),
        name = tag.substringAfterLast('/'),
        apps = emptyList(),
        tag = tag,
    )
    prefs.upsertFolder(folder)
    prefs.addFavorite(folderToken(folder.id))
    return folder.id
}

@Composable
internal fun NewTagFolderRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Filled.Label, contentDescription = null)
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.folder_new_tag), style = MaterialTheme.typography.bodyLarge)
    }
}

/** One row per tag, for the dialog around it to scroll. */
@Composable
internal fun TagChoices(tags: List<String>, onPick: (String) -> Unit) {
    tags.forEach { tag ->
        Text(
            tag,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onPick(tag) }
                .padding(vertical = 12.dp),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
    }
}
