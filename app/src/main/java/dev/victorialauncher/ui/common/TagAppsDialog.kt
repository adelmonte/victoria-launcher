// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.common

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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.victorialauncher.R
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.cleanTagAliases
import dev.victorialauncher.data.normalizeTagPath
import dev.victorialauncher.data.previousNameForSave
import dev.victorialauncher.data.tagKey
import java.util.Locale

/**
 * Create a tag, or change which apps carry it. The whole list stays in place while boxes are
 * ticked, so several apps can be picked without the list jumping under the finger.
 */
@Composable
fun TagAppsDialog(
    initialTag: String,
    allApps: List<AppInfo>,
    appsWithTag: (String) -> Set<String>,
    nameOverrides: Map<String, String>,
    iconSizeDp: Int,
    /** Previous name (see previousNameForSave), name, apps and aliases. */
    onConfirm: (String, String, Set<String>, List<String>) -> Unit,
    onDismiss: () -> Unit,
    initialAliases: List<String> = emptyList(),
    showAliases: Boolean = false,
) {
    var tagName by remember(initialTag) { mutableStateOf(initialTag) }
    var aliasText by remember(initialTag) { mutableStateOf(initialAliases.joinToString(", ")) }
    var query by remember { mutableStateOf("") }
    var touched by remember(initialTag) { mutableStateOf(initialTag.isNotBlank()) }
    var selected by remember(initialTag) {
        mutableStateOf(if (initialTag.isNotBlank()) appsWithTag(initialTag) else emptySet())
    }
    // The tag whose members the ticks started from.
    var seededKey by remember(initialTag) { mutableStateOf(tagKey(initialTag)) }
    LaunchedEffect(tagName) {
        if (!touched) {
            selected = appsWithTag(tagName)
            seededKey = tagKey(tagName)
        }
    }
    // Tags of apps that are not listed here are kept, but not counted as picked.
    val listedKeys = remember(allApps) { allApps.mapTo(mutableSetOf()) { it.key } }
    val pickedCount = selected.count { it in listedKeys }
    // A parent tag can have no apps of its own, and still needs renaming.
    val parentOnly = initialTag.isNotBlank() && appsWithTag(initialTag).isEmpty()
    val shownName: (AppInfo) -> String = { nameOverrides[it.key] ?: it.label }
    val filtered = remember(allApps, query, nameOverrides) {
        val term = query.trim()
        val sorted = allApps.sortedBy { shownName(it).lowercase(Locale.getDefault()) }
        if (term.isEmpty()) sorted else sorted.filter {
            shownName(it).contains(term, ignoreCase = true) ||
                it.componentName.packageName.contains(term, ignoreCase = true)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.surface,
            topBar = {
                TopAppBar(
                    windowInsets = topBarInsets,
                    title = { Text(stringResource(R.string.applist_tag_apps_title)) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                            )
                        }
                    },
                    actions = {
                        TextButton(
                            // A tag exists only on apps, so saving one with none would delete it.
                            enabled = normalizeTagPath(tagName).isNotEmpty() &&
                                (pickedCount > 0 || parentOnly),
                            onClick = {
                                val tag = normalizeTagPath(tagName)
                                val aliases = cleanTagAliases(
                                    tag,
                                    aliasText.split(',', ';', '\n'),
                                )
                                val previous = previousNameForSave(initialTag, tag, seededKey)
                                onConfirm(previous, tag, selected, aliases)
                            },
                        ) { Text(stringResource(R.string.action_save)) }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            },
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                OutlinedTextField(
                    value = tagName,
                    onValueChange = { tagName = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.applist_tag_name)) },
                    supportingText = { Text(stringResource(R.string.tag_name_hint)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                )
                if (showAliases) {
                    OutlinedTextField(
                        value = aliasText,
                        onValueChange = { aliasText = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.tag_aliases_label)) },
                        supportingText = { Text(stringResource(R.string.tag_aliases_hint)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.applist_search)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.icon_picker_clear_search),
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                )
                Text(
                    pluralStringResource(R.plurals.applist_tag_apps_count, pickedCount, pickedCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(filtered, key = { it.key }) { app ->
                        val checked = app.key in selected
                        val toggle = {
                            touched = true
                            selected = if (checked) selected - app.key else selected + app.key
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { toggle() }
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIcon(app = app, sizeDp = minOf(iconSizeDp, 44))
                            Spacer(Modifier.width(16.dp))
                            Text(
                                shownName(app),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                            )
                            Checkbox(checked = checked, onCheckedChange = { toggle() })
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                    }
                }
            }
        }
    }
}
