// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.settings

import dev.victorialauncher.ui.common.topBarInsets
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.victorialauncher.R
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.Folder
import dev.victorialauncher.data.folderIdFromToken
import dev.victorialauncher.ui.home.FolderIcon
import dev.victorialauncher.data.PrivateSpace
import dev.victorialauncher.data.concealsStored
import dev.victorialauncher.data.restoreConcealed
import dev.victorialauncher.ui.common.AppIcon
import dev.victorialauncher.ui.common.TagChoices

/**
 * Tick the apps that belong in a folder, and drag the ones already in it into the order they
 * should open in.
 *
 * The members are listed first, in their own order, rather than left to be found among every
 * installed app: their order is the thing being edited here, and it is not alphabetical.
 */
@Composable
fun FolderAppsScreen(
    folder: Folder?,
    allApps: List<AppInfo>,
    /** So a member that lives in a locked private space can be left out of this screen. */
    privateSpace: PrivateSpace,
    nameOverrides: Map<String, String>,
    iconSizeDp: Int,
    onSetInFolder: (AppInfo, Boolean) -> Unit,
    /** Drops a key nothing can resolve any more; see the row that offers it. */
    onForget: (String) -> Unit,
    onReorder: (List<String>) -> Unit,
    onBack: () -> Unit,
    /** The folders that can be inside this one (#188), drawn among its apps. */
    foldersById: Map<String, Folder> = emptyMap(),
    /** Takes a folder out of this one and back onto the home screen. */
    onMoveFolderOut: (String) -> Unit = {},
    /** Tags the folder can be filled from; empty while tags are off. */
    tags: List<String> = emptyList(),
    onLinkTag: (String) -> Unit = {},
    onUnlinkTag: () -> Unit = {},
) {
    val surface = MaterialTheme.colorScheme.surface
    // Apps and the folders kept inside this one (#188), in one order to drag them in.
    val members = folder?.apps.orEmpty()
    val memberSet = members.toSet()
    val appsByKey = remember(allApps) { allApps.associateBy { it.key } }
    // Left out rather than shown as a missing row, for the same reason as in the favorites
    // screen: a row saying an app is gone still says how many the locked space holds. With a
    // space that could not be read there is no serial to recognise its members by, so every
    // member that names nothing goes the same way.
    //
    // One predicate, and the reorder below puts members back with this same one: a rule that
    // hides more than the rule that restores loses everything between the two on the first
    // drag, because the screen writes back the whole list it was given.
    val conceal: (String) -> Boolean = remember(privateSpace, appsByKey) {
        { key -> folderIdFromToken(key) == null && privateSpace.concealsStored(key, key in appsByKey) }
    }
    val shownMembers = remember(members, conceal) { members.filterNot(conceal) }
    var query by remember { mutableStateOf("") }
    var choosingTag by remember { mutableStateOf(false) }
    val filteredApps = remember(allApps, query, nameOverrides) {
        val term = query.trim()
        if (term.isEmpty()) {
            emptyList()
        } else {
            allApps
                .filter {
                    (nameOverrides[it.key] ?: it.label).contains(term, ignoreCase = true) ||
                        it.componentName.packageName.contains(term, ignoreCase = true)
                }
                .sortedBy { (nameOverrides[it.key] ?: it.label).lowercase() }
        }
    }

    val listState = rememberLazyListState()
    // Back to the top on every change, or the list holds on to whichever row it was showing.
    LaunchedEffect(query) { listState.scrollToItem(0) }

    Scaffold(
        containerColor = surface,
        topBar = {
            TopAppBar(
                windowInsets = topBarInsets,
                title = { Text(folder?.name ?: stringResource(R.string.folder_title_fallback)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = surface),
            )
        },
    ) { padding ->
        if (folder == null) {
            Text(stringResource(R.string.folder_gone), modifier = Modifier.padding(padding).padding(20.dp))
            return@Scaffold
        }

        if (choosingTag) {
            FillFromTagDialog(
                tags = tags,
                replacesApps = members.any { folderIdFromToken(it) == null },
                onPick = { choosingTag = false; query = ""; onLinkTag(it) },
                onDismiss = { choosingTag = false },
            )
        }

        // Linked, the members are the tag's: nothing here adds, removes or reorders an app.
        val linkedTag = folder.tag
        // Clear of the keyboard, or the last results cannot be scrolled out from under it.
        Column(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()) {
            if (linkedTag != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.folder_linked_to_tag, linkedTag),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onUnlinkTag) { Text(stringResource(R.string.folder_unlink_tag)) }
                }
            } else if (tags.isNotEmpty()) {
                TextButton(
                    onClick = { choosingTag = true },
                    modifier = Modifier.padding(horizontal = 8.dp),
                ) { Text(stringResource(R.string.folder_fill_from_tag)) }
            }
            if (linkedTag == null) OutlinedTextField(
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
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(vertical = 8.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (linkedTag != null) {
                    items(shownMembers, key = { it }) { key ->
                        val app = appsByKey[key]
                        val sub = folderIdFromToken(key)?.let { foldersById[it] }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (sub != null) {
                                FolderIcon(
                                    sub.apps.mapNotNull { appsByKey[it] }, minOf(iconSizeDp, 44),
                                    MaterialTheme.colorScheme.onSurface, sub.icon,
                                )
                                Spacer(Modifier.width(16.dp))
                                Text(sub.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                Checkbox(checked = true, onCheckedChange = { onMoveFolderOut(sub.id) })
                            } else if (app != null) {
                                AppIcon(app = app, sizeDp = minOf(iconSizeDp, 44))
                                Spacer(Modifier.width(16.dp))
                                Text(nameOverrides[app.key] ?: app.label, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                } else if (query.isNotBlank()) {
                    items(filteredApps, key = { it.key }) { app ->
                        val checked = app.key in memberSet
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSetInFolder(app, !checked) }
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIcon(app = app, sizeDp = minOf(iconSizeDp, 44))
                            Spacer(Modifier.width(16.dp))
                            Text(
                                nameOverrides[app.key] ?: app.label,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                            )
                            Checkbox(checked = checked, onCheckedChange = { onSetInFolder(app, !checked) })
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                    }
                } else {
            item {
                ListSectionLabel(stringResource(R.string.folder_member_count, shownMembers.size))
            }

            item {
                ReorderableRows(
                    keys = shownMembers,
                    // Put back what was left out, by the rule that left it out, or the first
                    // drag would drop it.
                    onReorder = { order -> onReorder(restoreConcealed(members, order, conceal)) },
                ) { key ->
                    val app = appsByKey[key]
                    val sub = folderIdFromToken(key)?.let { foldersById[it] }
                    if (sub != null) {
                        FolderIcon(
                            sub.apps.mapNotNull { appsByKey[it] }, minOf(iconSizeDp, 44),
                            MaterialTheme.colorScheme.onSurface, sub.icon,
                        )
                        Spacer(Modifier.width(16.dp))
                        Text(sub.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Checkbox(checked = true, onCheckedChange = { onMoveFolderOut(sub.id) })
                    } else if (app != null) {
                        AppIcon(app = app, sizeDp = minOf(iconSizeDp, 44))
                        Spacer(Modifier.width(16.dp))
                        Text(
                            nameOverrides[app.key] ?: app.label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        Checkbox(checked = true, onCheckedChange = { onSetInFolder(app, false) })
                    } else {
                        // Installed when it was added, gone now — or a shortcut its publisher
                        // withdrew. Shown rather than skipped so the count matches what is
                        // listed, and with the same untick as the rows around it, because
                        // otherwise it is a member that can never be got rid of.
                        Text(
                            stringResource(R.string.folder_member_missing),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            modifier = Modifier.weight(1f),
                        )
                        Checkbox(checked = true, onCheckedChange = { onForget(key) })
                    }
                }
            }

            item {
                ListSectionLabel(stringResource(R.string.folder_add_apps))
            }

            items(allApps.filterNot { it.key in memberSet }, key = { it.key }) { app ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSetInFolder(app, true) }
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(app = app, sizeDp = minOf(iconSizeDp, 44))
                    Spacer(Modifier.width(16.dp))
                    Text(
                        nameOverrides[app.key] ?: app.label,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    Checkbox(checked = false, onCheckedChange = { onSetInFolder(app, true) })
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            }
                }
            }
        }
    }
}

@Composable
internal fun ListSectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
    )
}

@Composable
private fun FillFromTagDialog(
    tags: List<String>,
    /** Whether apps ticked in by hand are about to be replaced, which the dialog then says. */
    replacesApps: Boolean,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.folder_fill_from_tag)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (replacesApps) {
                    Text(
                        stringResource(R.string.folder_fill_replaces),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                }
                TagChoices(tags, onPick)
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
