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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.victorialauncher.R
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.ui.applist.parseSearchTags
import dev.victorialauncher.ui.common.TagAppsDialog
import dev.victorialauncher.ui.common.topBarInsets
import java.util.Locale

/** Create tags and choose which apps carry them without opening the app list first. */
@Composable
fun TagsScreen(
    allApps: List<AppInfo>,
    searchTags: Map<String, String>,
    nameOverrides: Map<String, String>,
    iconSizeDp: Int,
    onSaveTag: (String, String, Set<String>) -> Unit,
    onDeleteTag: (String) -> Unit,
    onBack: () -> Unit,
) {
    val surface = MaterialTheme.colorScheme.surface
    val tags = remember(searchTags) {
        searchTags.values
            .flatMap { parseSearchTags(it) }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .sortedBy { it.lowercase(Locale.ROOT) }
    }
    val appsWithTag: (String) -> Set<String> = { tag ->
        searchTags.filterValues { value ->
            parseSearchTags(value).any { it.equals(tag, ignoreCase = true) }
        }.keys
    }
    var editorTag by remember { mutableStateOf<String?>(null) }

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
                items(tags, key = { it.lowercase(Locale.ROOT) }) { tag ->
                    val count = appsWithTag(tag).size
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editorTag = tag }
                            .padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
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
                                stringResource(R.string.tags_app_count, count),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            )
                        }
                        IconButton(onClick = { onDeleteTag(tag) }) {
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

    editorTag?.let { initial ->
        TagAppsDialog(
            initialTag = initial,
            allApps = allApps,
            appsWithTag = appsWithTag,
            nameOverrides = nameOverrides,
            iconSizeDp = iconSizeDp,
            onConfirm = { name, apps ->
                onSaveTag(initial, name, apps)
                editorTag = null
            },
            onDismiss = { editorTag = null },
        )
    }
}
