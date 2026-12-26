// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.applist

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.victorialauncher.R
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.TagFolder
import dev.victorialauncher.data.tagKey
import dev.victorialauncher.service.HapticUtil
import dev.victorialauncher.ui.common.MOTION_MS
import dev.victorialauncher.ui.common.TagAppsDialog

private val CHIP_HEIGHT = 36.dp
private val CHIP_TICK_WIDTH = 20.dp

/**
 * The tag picker: every tag as a chip, ticked in place so the results filter as it is used. It
 * takes room of its own beside the search field rather than lying over the list, and leaves the
 * keyboard alone.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TagPickerPanel(
    maxHeight: Dp,
    tags: List<String>,
    selectedTags: List<String>,
    /** See [tagAppCounts]. */
    counts: Map<String, Int>,
    aliases: Map<String, List<String>>,
    hapticsEnabled: Boolean,
    onToggleTag: (String) -> Unit,
    onClearTags: () -> Unit,
    savedTagFolders: List<TagFolder>,
    onApplyTags: (List<String>) -> Unit,
    onSaveTagFolder: (String, List<String>) -> Unit,
    onDeleteTagFolder: (String) -> Unit,
    allApps: List<AppInfo>,
    appsWithTag: (String) -> Set<String>,
    nameOverrides: Map<String, String>,
    iconSizeDp: Int,
    onSetTagApps: (String, String, Set<String>) -> Unit,
    onDeleteTag: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    var editing by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf("") }
    val pinned = remember { selectedTags }
    var showSaveDialog by remember { mutableStateOf(false) }
    var tagEditorFor by remember { mutableStateOf<String?>(null) }
    var tagToDelete by remember { mutableStateOf<String?>(null) }
    val filterable = tags.size > TAG_FILTER_THRESHOLD
    val ordered = tagPickerOrder(tags, selectedTags, pinned)
    // Deleting a tag can take the field away, and what was typed in it must not linger.
    val term = if (filterable) filter else ""
    val shown = tagsNamed(ordered, term, aliases)

    BackHandler { if (editing) editing = false else onClose() }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            // A tap between the chips is not a tap on the wallpaper, which closes the list.
            .pointerInput(Unit) { detectTapGestures {} },
    ) {
        // The list's legibility shadow is for text on the wallpaper, not on a surface.
        CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(shadow = null)) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = if (filterable) 12.dp else 16.dp, top = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // The narrowing field stands in for the title, so it costs no row of its own.
                    if (filterable) {
                        TagFilterField(filter, Modifier.weight(1f)) { filter = it }
                    } else {
                        Text(
                            stringResource(R.string.applist_tags),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (selectedTags.isNotEmpty()) {
                        TextButton(onClick = onClearTags) { Text(stringResource(R.string.applist_tags_clear)) }
                    }
                    if (tags.isNotEmpty() || savedTagFolders.isNotEmpty()) {
                        TextButton(onClick = { editing = !editing }) {
                            Text(stringResource(if (editing) R.string.action_done else R.string.applist_tags_edit))
                        }
                    }
                    IconButton(onClick = onClose) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.applist_tags_close))
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 12.dp, end = 12.dp, bottom = 6.dp),
                ) {
                    if (term.isEmpty() && savedTagFolders.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            savedTagFolders.forEach { folder ->
                                ActionChip(
                                    label = folder.name,
                                    icon = Icons.Filled.Folder,
                                    onClick = { onApplyTags(folder.tags) },
                                    onDelete = if (editing) {
                                        { onDeleteTagFolder(folder.id) }
                                    } else {
                                        null
                                    },
                                    deleteDescription = stringResource(R.string.applist_delete_tag_folder),
                                )
                            }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        shown.forEach { tag ->
                            val selected = selectedTags.any { it.equals(tag, ignoreCase = true) }
                            val count = counts[tagKey(tag)] ?: 0
                            if (editing) {
                                ActionChip(
                                    label = tag,
                                    icon = Icons.Filled.Edit,
                                    onClick = { tagEditorFor = tag },
                                    description = stringResource(R.string.applist_edit_tag_apps, tag),
                                    onDelete = { tagToDelete = tag },
                                    deleteDescription = stringResource(R.string.applist_delete_tag, tag),
                                )
                            } else {
                                TagChip(
                                    tag = tag,
                                    count = count,
                                    selected = selected,
                                    onClick = {
                                        HapticUtil.tick(view, hapticsEnabled)
                                        onToggleTag(tag)
                                    },
                                    onLongClick = { editing = true },
                                )
                            }
                        }
                        ActionChip(
                            label = stringResource(R.string.applist_new_tag),
                            icon = Icons.Filled.Add,
                            onClick = { tagEditorFor = "" },
                        )
                        // Last, so that appearing with the first tick it moves no other chip.
                        if (selectedTags.isNotEmpty() && !editing) {
                            ActionChip(
                                label = stringResource(R.string.applist_save_tag_folder),
                                icon = Icons.Filled.Save,
                                onClick = { showSaveDialog = true },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text(stringResource(R.string.applist_save_tag_folder)) },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text(stringResource(R.string.home_folder_name_label)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = folderName.isNotBlank(),
                    onClick = {
                        onSaveTagFolder(folderName.trim(), selectedTags)
                        showSaveDialog = false
                    },
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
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
    tagEditorFor?.let { initial ->
        TagAppsDialog(
            initialTag = initial,
            allApps = allApps,
            appsWithTag = appsWithTag,
            nameOverrides = nameOverrides,
            iconSizeDp = iconSizeDp,
            onConfirm = { previous, name, apps, _ ->
                onSetTagApps(previous, name, apps)
                tagEditorFor = null
            },
            onDismiss = { tagEditorFor = null },
        )
    }
}

@Composable
private fun TagFilterField(value: String, modifier: Modifier, onValueChange: (String) -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = modifier,
        decorationBox = { field ->
            Row(
                modifier = Modifier
                    .height(44.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = muted, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(stringResource(R.string.applist_tags_find), style = style, color = muted, maxLines = 1)
                    }
                    field()
                }
                if (value.isNotEmpty()) {
                    IconButton(onClick = { onValueChange("") }) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.icon_picker_clear_search),
                            tint = muted,
                        )
                    }
                }
            }
        },
    )
}

/** A tag to filter by: its name and how many apps it shows, ticked and filled once chosen. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TagChip(
    tag: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    /** What it is drawn with until ticked; a chip on the wallpaper takes the list's color. */
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    labelStyle: TextStyle = MaterialTheme.typography.labelLarge,
    countStyle: TextStyle = MaterialTheme.typography.labelMedium,
    /** The finger of an edge gesture is resting on this chip. */
    hovered: () -> Boolean = { false },
) {
    val colors = MaterialTheme.colorScheme
    val fill by animateColorAsState(
        if (selected) colors.primaryContainer else Color.Transparent,
        tween(MOTION_MS),
        label = "tagFill",
    )
    val text by animateColorAsState(
        if (selected) colors.onPrimaryContainer else contentColor,
        tween(MOTION_MS),
        label = "tagText",
    )
    val tick by animateFloatAsState(if (selected) 1f else 0f, tween(MOTION_MS), label = "tagTick")
    // Split between the two sides until ticked, so a chip keeps its width and none reflows.
    val side = CHIP_TICK_WIDTH / 2 * (1f - tick)
    val apps = pluralStringResource(R.plurals.tags_app_count, count, count)
    val description = stringResource(
        if (selected) R.string.applist_tag_chip_selected else R.string.applist_tag_chip,
        tag,
        apps,
    )
    val editLabel = stringResource(R.string.applist_tags_edit)
    val shape = RoundedCornerShape(10.dp)
    Surface(
        color = fill,
        contentColor = text,
        shape = shape,
        border = BorderStroke(1.dp, if (selected) Color.Transparent else borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClickLabel = editLabel.takeIf { onLongClick != null },
                onLongClick = onLongClick,
            )
            .semantics(mergeDescendants = true) { contentDescription = description },
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = CHIP_HEIGHT)
                // Read in the draw phase, like the app rows' own highlight.
                .drawBehind { if (hovered()) drawRect(text.copy(alpha = 0.2f)) }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.width(side))
            Box(Modifier.width(CHIP_TICK_WIDTH * tick).clipToBounds()) {
                if (tick > 0f) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
            Text(
                tag,
                style = labelStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 200.dp),
            )
            Text(
                count.toString(),
                style = countStyle,
                color = text.copy(alpha = 0.6f),
                modifier = Modifier.padding(start = 6.dp),
            )
            Spacer(Modifier.width(side))
        }
    }
}

/** A chip that does something rather than filters, with a bin of its own where it can go. */
@Composable
private fun ActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    description: String? = null,
    onDelete: (() -> Unit)? = null,
    deleteDescription: String? = null,
) {
    val shape = RoundedCornerShape(10.dp)
    Surface(
        color = Color.Transparent,
        shape = shape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.minimumInteractiveComponentSize(),
    ) {
        Row(
            modifier = Modifier.height(CHIP_HEIGHT),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .clickable(onClick = onClick)
                    .semantics(mergeDescendants = true) { description?.let { contentDescription = it } }
                    .height(CHIP_HEIGHT)
                    .padding(start = 10.dp, end = if (onDelete == null) 12.dp else 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 200.dp),
                )
            }
            if (onDelete != null) {
                Box(
                    modifier = Modifier
                        .size(width = 44.dp, height = CHIP_HEIGHT)
                        .clickable(onClick = onDelete),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = deleteDescription,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
