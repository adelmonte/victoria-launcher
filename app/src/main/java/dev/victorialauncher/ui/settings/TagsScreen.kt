// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Label
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.victorialauncher.R
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.listedTagNames
import dev.victorialauncher.data.tagDepth
import dev.victorialauncher.data.tagKey
import dev.victorialauncher.data.tagMatchesSelection
import dev.victorialauncher.ui.applist.parseSearchTags
import dev.victorialauncher.ui.common.TagAppsDialog
import dev.victorialauncher.ui.common.topBarInsets

/** Create tags and choose which apps carry them without opening the app list first. */
@Composable
fun TagsScreen(
    allApps: List<AppInfo>,
    searchTags: Map<String, String>,
    tagAliases: Map<String, List<String>>,
    nameOverrides: Map<String, String>,
    hiddenApps: Set<String>,
    iconSizeDp: Int,
    onSaveTag: (String, String, Set<String>, List<String>) -> Unit,
    onDeleteTag: (String) -> Unit,
    onBack: () -> Unit,
) {
    val surface = MaterialTheme.colorScheme.surface
    val listedKeys = remember(allApps, hiddenApps) {
        allApps.mapTo(mutableSetOf()) { it.key } - hiddenApps
    }
    val tags = remember(searchTags, listedKeys) { listedTagNames(searchTags, listedKeys) }
    val appsWithTag: (String) -> Set<String> = { tag ->
        val key = tagKey(tag)
        searchTags.filterValues { value ->
            parseSearchTags(value).any { tagKey(it) == key }
        }.keys
    }
    var editorTag by remember { mutableStateOf<String?>(null) }
    var tagToDelete by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = surface,
        topBar = {
            TopAppBar(
                windowInsets = topBarInsets,
                title = { Text(stringResource(R.string.applist_tags)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { editorTag = "" }) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = stringResource(R.string.applist_new_tag),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = surface),
            )
        },
    ) { padding ->
        if (tags.isEmpty()) {
            Text(
                stringResource(R.string.tags_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.padding(padding).padding(20.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                items(tags, key = { tagKey(it) }) { tag ->
                    val count = searchTags.count { (key, value) ->
                        key in listedKeys && parseSearchTags(value).any { tagMatchesSelection(it, tag) }
                    }
                    val aliases = tagAliases[tagKey(tag)].orEmpty()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editorTag = tag }
                            .padding(
                                start = (20 + 16 * tagDepth(tag)).dp,
                                end = 8.dp,
                                top = 10.dp,
                                bottom = 10.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Label,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tag, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                pluralStringResource(R.plurals.tags_app_count, count, count),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            )
                            if (aliases.isNotEmpty()) {
                                Text(
                                    stringResource(
                                        R.string.tags_aliases_summary,
                                        aliases.joinToString(", "),
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                )
                            }
                        }
                        IconButton(onClick = { tagToDelete = tag }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.applist_remove_tag, tag),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                }
            }
        }
    }

    tagToDelete?.let { tag ->
        AlertDialog(
            onDismissRequest = { tagToDelete = null },
            text = { Text(stringResource(R.string.tags_delete_confirm, tag)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTag(tag)
                        tagToDelete = null
                    },
                ) { Text(stringResource(R.string.tags_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { tagToDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    editorTag?.let { initial ->
        TagAppsDialog(
            initialTag = initial,
            allApps = allApps,
            appsWithTag = appsWithTag,
            nameOverrides = nameOverrides,
            iconSizeDp = iconSizeDp,
            initialAliases = tagAliases[tagKey(initial)].orEmpty(),
            showAliases = true,
            onConfirm = { previous, name, apps, aliases ->
                // "New tag" with an existing name never showed that tag's aliases: keep them.
                val unseen = if (initial.isBlank()) tagAliases[tagKey(name)].orEmpty() else emptyList()
                onSaveTag(previous, name, apps, unseen + aliases)
                editorTag = null
            },
            onDismiss = { editorTag = null },
        )
    }
}
