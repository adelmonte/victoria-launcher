// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.applist

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.IconButton
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.LocalTextStyle
import dev.victorialauncher.ui.common.MOTION_MS
import dev.victorialauncher.ui.common.motionExpand
import dev.victorialauncher.ui.common.motionShrink
import dev.victorialauncher.ui.theme.launcherTextShadow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorialauncher.data.tagDepth
import dev.victorialauncher.data.listedTagNames
import dev.victorialauncher.data.realTagKeys
import dev.victorialauncher.data.tagKey
import dev.victorialauncher.data.tagMatchesSelection
import dev.victorialauncher.data.tagSearchNames
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.EdgeSide
import dev.victorialauncher.data.RippleParams
import dev.victorialauncher.data.ScrubStyle
import dev.victorialauncher.data.ScrubBubbleShape
import dev.victorialauncher.data.EntryKind
import dev.victorialauncher.data.Folder
import dev.victorialauncher.data.TagFolder
import dev.victorialauncher.data.folderToken
import dev.victorialauncher.data.renameTagPath
import dev.victorialauncher.ui.home.FolderIcon
import androidx.compose.material.icons.filled.Delete
import dev.victorialauncher.data.PRIVATE_SPACE_UNLOCKED_CLASS
import dev.victorialauncher.VictoriaApp
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.material.icons.filled.Add
import dev.victorialauncher.data.HomeAlignment
import dev.victorialauncher.data.IconSide
import dev.victorialauncher.data.ShortcutSwipe
import dev.victorialauncher.ui.common.AppIcon
import dev.victorialauncher.ui.common.TagAppsDialog
import dev.victorialauncher.ui.common.AppShortcutMenu
import dev.victorialauncher.ui.common.swipeForShortcuts
import dev.victorialauncher.ui.common.LocalIconConfig
import dev.victorialauncher.ui.common.recordTouchPosition
import dev.victorialauncher.ui.common.EditAppDialog
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.roundToInt
import dev.victorialauncher.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow

/**
 * Breathing room above A and below the settings row when no scrub has placed the list.
 *
 * Small, because nothing needs holding clear any more: the end fades now switch off when there
 * is nothing scrolled past them, so the first row is crisp where it rests rather than sitting
 * inside a permanent fade.
 */
private val IDLE_TOP_PADDING = 8.dp
private val IDLE_BOTTOM_PADDING = 32.dp

/** Smallest comfortable row, so a tap beside a small icon still lands on its app. */
private val MIN_ROW_HEIGHT = 48.dp

/** How far rows are held back from the edge the A-Z strip occupies. */
/**
 * How far rows are held off an edge the strip can appear on.
 *
 * A floor rather than the whole answer: what actually has to be cleared is the live touch
 * zone, which is as wide as its own setting and is there whether or not the letters are drawn.
 * Clearing only the letters left every row's left end under an invisible strip for anyone who
 * had turned them off, so tapping an icon opened the list instead of the app.
 */
private val STRIP_INSET = 56.dp

/** Sets the settings shortcut apart from the last app above it. */
private val SETTINGS_ROW_GAP = 20.dp

/**
 * Widest the list is allowed to get.
 *
 * A name is a short thing; stretched over a tablet it leaves the row mostly empty and puts the
 * A-Z strip a hand's width from what it is scrubbing. A phone held upright never reaches this.
 */
private val MAX_LIST_WIDTH = 600.dp

/** How far the list dissolves at each end. */
private val FADE_HEIGHT = 56.dp

/**
 * Gap above and below search results.
 *
 * The idle gaps exist so a scrubbed letter can be placed on the scrub line. Search has no
 * scrub and no line, so results simply start where the list does.
 */
private val SEARCH_EDGE_PADDING = 8.dp

/** How far either end of the list may be dragged past its content. */
private val MAX_EDGE_STRETCH = 40.dp

/**
 * How much of the collapse travel commits it. Shared with the swipe that opens the list, so
 * closing takes the same push as opening rather than roughly twice it.
 */
private const val COMMIT_FRACTION = 0.4f

/** The search extras that are each switched on in Settings. */
data class SearchFeatures(
    val tags: Boolean,
    val tagSuggestions: Boolean,
    val voiceSongButtons: Boolean,
)

/** How long typing has to stop before a typed tag name is applied. */
private const val TYPED_TAG_DELAY_MS = 600L

/**
 * Damping for the edge elastic. Under 1 so a fling into an end overshoots and comes back
 * once — a bumper, not a bounce.
 */
private const val EDGE_STRETCH_DAMPING = 0.55f

/**
 * With the finger over the apps: how close to the list's top or bottom it has to come before
 * the list scrolls by itself, and how fast it goes with the finger at the very edge.
 */
private const val AUTO_SCROLL_ZONE_DP = 72f
private const val AUTO_SCROLL_MAX_DP_PER_S = 900f

/** How faint a row is while focus hours hold its app back. */
private const val HELD_APP_ALPHA = 0.4f

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun AppListScreen(
    model: AppListModel,
    nameOverrides: Map<String, String>,
    scrub: ScrubState,
    iconSizeDp: Int,
    labelSizeSp: Int,
    band: ScrubBand,
    viewportHeightPx: Int,
    visible: Boolean,
    favoriteKeys: Set<String>,
    /** Apps focus hours hold back, drawn faint; [onLaunch] is what asks before opening one. */
    heldPackages: Set<String> = emptySet(),
    onLaunch: (AppInfo) -> Unit,
    onSetFavorite: (AppInfo, Boolean) -> Unit,
    onSetName: (AppInfo, String?) -> Unit,
    /** Other names search finds an app by (#206). */
    searchNicknames: Map<String, String> = emptyMap(),
    onSetNickname: (AppInfo, String?) -> Unit = { _, _ -> },
    searchFeatures: SearchFeatures,
    /** Comma-separated words search also finds each app by. */
    searchTags: Map<String, String> = emptyMap(),
    /** Other names that resolve to each canonical tag, keyed by tagKey. */
    tagAliases: Map<String, List<String>> = emptyMap(),
    onSetTags: (AppInfo, String?) -> Unit = { _, _ -> },
    allApps: List<AppInfo> = emptyList(),
    onSetTagApps: (String, String, Set<String>) -> Unit = { _, _, _ -> },
    savedTagFolders: List<TagFolder> = emptyList(),
    onSaveTagFolder: (String, List<String>) -> Unit = { _, _ -> },
    onDeleteTagFolder: (String) -> Unit = {},
    onChangeIcon: (AppInfo) -> Unit,
    onAppInfo: (AppInfo) -> Unit,
    onUnpinShortcut: (AppInfo) -> Unit,
    onHideApp: (AppInfo, Boolean) -> Unit,
    /** Which apps are hidden, so a search that turns one up can say so and put it back. */
    hiddenApps: Set<String>,
    onMoveToFolder: (AppInfo) -> Unit,
    /** Opens or closes a folder filed in the list. */
    onToggleFolder: (Folder) -> Unit = {},
    onManageFolder: (Folder) -> Unit = {},
    onDeleteFolder: (Folder) -> Unit = {},
    onSetFolderOnHome: (Folder, Boolean) -> Unit = { _, _ -> },
    onRemoveFromFolder: (Folder, AppInfo) -> Unit = { _, _ -> },
    /** Moves an app out of the folder it is listed in, into another (#218). */
    onMoveFolderApp: (Folder, AppInfo) -> Unit = { _, _ -> },
    onEditFolder: (Folder) -> Unit = {},
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    contentColor: Color,
    showAlphabet: Boolean,
    stripSide: EdgeSide,
    scrubStyle: ScrubStyle,
    scrubBubbleShape: ScrubBubbleShape,
    rippleParams: RippleParams,
    scrubReach: Float,
    /** Hoisted so a swipe that overshoots the opening animation can keep scrolling it. */
    listState: LazyListState,
    /**
     * How far the list still has to travel to be fully open; 0 once it has arrived. A lambda so
     * it is read while drawing: as a value, every frame of a swipe up recomposed the list.
     */
    enterPullPx: () -> Float,
    /** Whether the status bar is set to stay hidden here, so its gap is not reserved. */
    statusBarHidden: Boolean,
    /** The model a query runs against, which may carry hidden apps the list itself omits. */
    searchModel: AppListModel,
    /** Whether a sideways swipe on a row offers its app's shortcuts. */
    shortcutSwipe: ShortcutSwipe,
    /** False when the favorites are computed, so starring would write to a list nobody sees. */
    favoritesEditable: Boolean,
    /** Whether the list ends with a row that opens the launcher's own settings. */
    showSettingsRow: Boolean,
    /** Whether opening the list puts the cursor in the search box. */
    autoKeyboard: Boolean,
    /** Bumped when something has asked for the cursor to be in the search box. */
    searchFocusTick: Int,
    /** True while the overlay was opened straight into search, so no list shows until typing. */
    searchOnly: Boolean,
    /** What that empty search lists, newest first. */
    recentApps: List<AppInfo>,
    /** Rows a second to walk while a finger rests on a letter. */
    holdScrollSpeed: Int,
    /** Whether the rest of the list fades away while a letter is being scrubbed. */
    dimOthers: Boolean,
    /** Whether a work profile's apps say so after their name. */
    markWorkApps: Boolean,
    /** Width of the live edge zone, which rows have to clear whether or not letters show. */
    edgeZoneWidthDp: Int,
    /** How far the search field's buttons stand off the right edge to stay clear of its zone. */
    searchTrailingInset: Dp = 0.dp,
    /** Whether the launcher's own text carries a shadow for legibility. */
    textShadow: Boolean,
    /** How strong that shadow is. */
    textShadowStrength: Int,
    /** Whether a query matching nothing offers the words to the browser. */
    webSearchFallback: Boolean,
    onWebSearch: (String) -> Unit,
    /** Whether the last letters can reach the same line as the first. */
    lastLetterToLine: Boolean,
    searchEnabled: Boolean,
    searchAtBottom: Boolean,
    sectionTopPercent: Int,
    query: String,
    onQueryChange: (String) -> Unit,
    /** Called as the speech recognizer is put in front, which must not close the list. */
    onAwaitSpeech: () -> Unit,
    alignment: HomeAlignment,
    iconSide: IconSide,
) {
    val context = LocalContext.current
    val speechRecognizer = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        // It can arrive after the list has gone, when the activity was recreated underneath the
        // recognizer. A query nobody can see would take the edge strips away with it.
        if (!visible) return@rememberLauncherForActivityResult
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            ?.let(onQueryChange)
    }
    // Appended at the point of showing rather than stored in the label, so a rename still
    // wins and turning this off needs no re-reading of every app.
    val workSuffix = stringResource(R.string.app_work_suffix)
    fun displayName(app: AppInfo): String {
        val base = nameOverrides[app.key] ?: app.label
        return if (markWorkApps && app.work) base + workSuffix else base
    }

    // The gesture handlers below outlive the composition that created them, so they must not
    // capture this frame's callbacks — a dismiss half a minute old still has to close the
    // list that is up now.
    val currentDismiss by rememberUpdatedState(onDismiss)

    // Reading these here confines the invalidation to this composable: the home screen
    // behind the overlay never sees the letter change. currentY/currentPull stay as
    // function references so their callers read them in the draw phase, not composition.
    val scrubLetter = scrub.letter
    // The strip and the letter bubble step aside while the finger is choosing among the apps,
    // and come back when it returns to the edge. Read in the draw phase only.
    val lettersAlpha = animateFloatAsState(
        targetValue = if (scrub.onApps) 0f else 1f,
        animationSpec = tween(150),
        label = "lettersAlpha",
    )
    val scrubPlacement = scrub.placement
    val scrubbing = scrub.scrubbing
    val activeSide = scrub.side
    val scrubY = remember(scrub) { scrub::currentY }
    val pullPx = remember(scrub) { scrub::currentPull }
    val shiftPx = remember(scrub) { scrub::currentShift }

    // Searching is a different mode from scrubbing: the letters shrink to whatever matched,
    // so the strip is hidden and placement stays out of it until the query is cleared.
    val searching = searchEnabled && query.isNotBlank()
    // The touch zone is there with the letters hidden, so what has to be cleared is its
    // width, never mind whether anything is drawn in it.
    val stripInset = maxOf(STRIP_INSET, edgeZoneWidthDp.dp)
    val tagOptions = remember(searchTags, allApps, hiddenApps) {
        listedTagNames(searchTags, allApps.mapTo(mutableSetOf()) { it.key } - hiddenApps)
    }
    var selectedTags by remember { mutableStateOf(emptyList<String>()) }
    var tagChoice by remember { mutableStateOf(emptyList<String>()) }
    var tagGroupChoice by remember { mutableStateOf(emptyList<String>()) }
    var tagPromptedFor by remember { mutableStateOf("") }
    val searchBlank = searchOnly && query.isBlank() && selectedTags.isEmpty()
    val showingRecents = searchBlank && recentApps.isNotEmpty()
    val recentLabel = stringResource(R.string.applist_recent_search)
    val toggleTag: (String) -> Unit = { tag ->
        selectedTags = if (selectedTags.any { it.equals(tag, ignoreCase = true) }) {
            selectedTags.filterNot { it.equals(tag, ignoreCase = true) }
        } else {
            selectedTags + tag
        }
    }
    val addTagAndClear: (String) -> Unit = { tag ->
        if (selectedTags.none { it.equals(tag, ignoreCase = true) }) selectedTags = selectedTags + tag
        onQueryChange("")
        tagChoice = emptyList()
    }
    // A saved folder keeps a tag no app carries any more: dropping it would show more apps than
    // the folder names, where an empty list says why.
    val applyTags: (List<String>) -> Unit = { tags -> selectedTags = tags.distinctBy { tagKey(it) } }
    // A rename has to carry the filter with it, or the old name is pruned as a deleted tag.
    val saveTagApps: (String, String, Set<String>) -> Unit = { previous, name, keys ->
        if (previous.isNotBlank()) {
            selectedTags = selectedTags.map { renameTagPath(it, previous, name) }.distinctBy { tagKey(it) }
        }
        onSetTagApps(previous, name, keys)
    }
    val appsWithTag: (String) -> Set<String> = { tag ->
        val key = tagKey(tag)
        searchTags.filterValues { value ->
            parseSearchTags(value).any { tagKey(it) == key }
        }.keys
    }
    // A tag only hidden apps carry would be suggested and then filter to nothing.
    val suggestableKeys = remember(allApps, hiddenApps) { allApps.map { it.key }.toSet() - hiddenApps }
    val matchingTags = remember(
        query, tagOptions, searchTags, tagAliases, suggestableKeys, searchEnabled, selectedTags,
        searchFeatures,
    ) {
        val term = query.trim()
        if (!searchFeatures.tagSuggestions || !searchEnabled || term.isEmpty()) {
            emptyList()
        } else {
            val stackable = stackableTags(
                tagOptions,
                selectedTags,
                searchTags.filterKeys { it in suggestableKeys }.values,
                tagAliases,
                realTagKeys(searchTags.values),
            )
            matchSearchTags(term, stackable, tagAliases)
        }
    }
    LaunchedEffect(visible) {
        if (!visible) {
            selectedTags = emptyList()
            tagChoice = emptyList()
            tagGroupChoice = emptyList()
            tagPromptedFor = ""
        }
    }
    BackHandler(enabled = visible && selectedTags.isNotEmpty()) {
        selectedTags = emptyList()
    }
    var knownTagKeys by remember { mutableStateOf(selectableTagKeys(tagOptions)) }
    LaunchedEffect(tagOptions) {
        val now = selectableTagKeys(tagOptions)
        selectedTags = withoutRemovedTags(selectedTags, knownTagKeys, now)
        knownTagKeys = now
    }
    val displayModel = remember(
        model, searchModel, query, searchEnabled, searchOnly, searchNicknames, searchTags, tagAliases,
        hiddenApps, selectedTags, nameOverrides, markWorkApps, workSuffix, recentApps,
    ) {
        val term = query.trim()
        val queryActive = searchEnabled && term.isNotEmpty()
        val tagActive = selectedTags.isNotEmpty()
        when {
            !queryActive && !tagActive -> if (searchBlank) recentSearchModel(recentLabel, recentApps) else model
            else -> {
                val terms = term.split(',', ';', ' ').map { it.trim() }.filter { it.isNotEmpty() }
                val realTags = realTagKeys(searchTags.values)
                fun tagNamesOf(app: AppInfo): List<String> =
                    parseSearchTags(searchTags[app.key]).flatMap { tagSearchNames(it, tagAliases) }
                val filtered = searchModel.filtered { app ->
                    val visible = queryActive || app.key !in hiddenApps
                    val tagsOk = searchTagsMatch(searchTags[app.key], selectedTags, tagAliases, realTags)
                    val queryOk = !queryActive || run {
                        val names = tagNamesOf(app).joinToString(" ")
                        val tagHit = names.contains(term, ignoreCase = true) ||
                            (terms.size > 1 && terms.all { names.contains(it, ignoreCase = true) })
                        appMatchesQuery(
                            displayName(app), app.componentName.packageName, searchNicknames[app.key], term,
                        ) || tagHit
                    }
                    visible && tagsOk && queryOk
                }
                if (queryActive) {
                    filtered.rankedBy {
                        appSearchRank(
                            displayName(it), it.componentName.packageName, searchNicknames[it.key], tagNamesOf(it), term,
                        )
                    }
                } else {
                    filtered
                }
            }
        }
    }
    val anyAppMatches = remember(displayModel) {
        searching && displayModel.rows.any {
            it is AppListRow.Entry && appMatchesQuery(
                displayName(it.app), it.app.componentName.packageName, searchNicknames[it.app.key], query.trim(),
            )
        }
    }
    val typedTags = tagsToApplyWhileTyping(matchingTags, query, tagAliases, anyAppMatches)
    LaunchedEffect(query, typedTags) {
        val term = query.trim()
        if (typedTags.isEmpty()) {
            tagPromptedFor = ""
            return@LaunchedEffect
        }
        // Let typing finish before turning a tag name into a selection or a chooser.
        delay(TYPED_TAG_DELAY_MS)
        when {
            typedTags.size == 1 -> addTagAndClear(typedTags[0])
            tagPromptedFor != term -> {
                tagPromptedFor = term
                tagChoice = typedTags
            }
        }
    }
    // The edge zones live outside this composable and have to divide the band between the same
    // letters as the strip drawn here, which a tag filter cuts down.
    val filteredLetters = displayModel.letters.takeIf { selectedTags.isNotEmpty() }
    SideEffect { scrub.filteredLetters = filteredLetters }
    // Animated rather than switched, so an end does not snap from crisp to faded the moment
    // the first pixel scrolls past it.
    val topFade by animateFloatAsState(
        if (listState.canScrollBackward) 1f else 0f,
        label = "topFade",
    )
    val bottomFade by animateFloatAsState(
        if (listState.canScrollForward) 1f else 0f,
        label = "bottomFade",
    )

    /** Height of the pinned search field, so list-relative offsets can be compared to taps. */
    var searchHeightPx by remember { mutableIntStateOf(0) }

    // Each query or tag folder is a fresh list, so it starts at the top. Without this the
    // offset from whatever was scrolled before carries over, and a short result lands
    // somewhere past the end of the screen.
    // Not on the first composition, nor when closing resets the query and the tags: a scroll
    // asked for while hidden is still pending when the list next opens, and races the letter
    // it was opened at (see the placement effect below).
    var scrolledTags by remember { mutableStateOf(selectedTags) }
    LaunchedEffect(query, selectedTags) {
        val tagsChanged = selectedTags != scrolledTags
        scrolledTags = selectedTags
        if (visible && (query.isNotBlank() || tagsChanged)) listState.scrollToItem(0)
    }
    // Wherever the full list was left, the recent apps start at their heading.
    LaunchedEffect(showingRecents) {
        if (showingRecents) listState.scrollToItem(0)
    }

    // Rows outside the scrubbed letter fade out; the section itself never moves, because it
    // is the same list the whole time. Only ever read inside a graphicsLayer, so the fade
    // runs in the draw phase instead of recomposing every visible row 60 times a second.
    val othersAlpha by animateFloatAsState(
        // Only while a finger is travelling through the alphabet: a tap on the edge sets a
        // letter too, and fading out for it cost a quarter of a second of ghosted list on
        // every open.
        // Not while a held letter is walking the list: the whole point of that is to read what
        // goes past, and everything that went past was faded out. That is what made it look as
        // though only the held letter's own apps ever scrolled.
        // Not once the finger is over the apps either: it is choosing among them now.
        targetValue = if (scrubLetter != null && scrubbing && dimOthers && !scrub.holdScrolling && !scrub.onApps) {
            0f
        } else {
            1f
        },
        animationSpec = tween(durationMillis = 180),
        label = "othersAlpha",
    )
    // Where a scrubbed letter is parked. A setting because how far up the screen you can
    // still reach is a fact about the hand and the phone, not something to pick for anyone.
    val sectionTopPx = (viewportHeightPx * sectionTopPercent / 100f).roundToInt()

    // The LazyColumn always holds the full list — while scrubbing it's just hidden and
    // pre-scrolled, with the letter's apps drawn over the top. Filtering the rows themselves
    // meant that on release the unfiltered list was briefly parked back at A.
    // From the placement and not from the live letter: the letter is gone by the time a quick
    // tap has composed anything, and the list is placed by what was asked for, not by what is
    // still under a finger.
    val scrubRowIndex = remember(displayModel, scrubPlacement, showSettingsRow) {
        val letter = scrubPlacement?.letter ?: return@remember -1
        // Pushed past the last letter: whatever follows the alphabet, or the settings row when
        // nothing does (#169). With neither, the list just stays at the last letter.
        if (scrubPlacement.atEnd) {
            return@remember when {
                // Past the settings mark there is nowhere further to go than the row itself.
                displayModel.letters.lastOrNull() == SETTINGS_LETTER -> displayModel.rows.size
                displayModel.tailStart < displayModel.rows.size -> displayModel.tailStart
                showSettingsRow -> displayModel.rows.size
                else -> -1
            }
        }
        displayModel.letterIndex.firstOrNull { it.first == letter }?.second ?: -1
    }

    // Row indices of the highlighted section. Applied *after* the scroll lands, otherwise
    // the new letter lights up a frame before the list moves to it — that was the jitter.
    var highlightRange by remember { mutableStateOf(IntRange.EMPTY) }

    // Pull-to-collapse from either end, done the way pull-to-refresh is done: one
    // nested-scroll connection that actually *consumes* the drag. Held signed throughout —
    // positive is pulled down off the top, negative is pulled up off the bottom — so one
    // gesture serves both ends rather than each needing its own path.
    //
    // The previous versions watched the raw pointer stream without consuming, so the list
    // scrolled and the overlay tracked the pull at the same time, and reversing direction
    // left the two disagreeing. Consuming means the list can't scroll while there's a pull
    // outstanding, and winding back up spends the pull before the list moves again — so the
    // gesture is always in exactly one state.
    val density = LocalDensity.current
    // The travel a collapse is drawn over, and the share of it that commits — deliberately
    // the same fraction the swipe-up uses to open, so the two gestures answer alike.
    val dismissPullPx = with(density) { 150.dp.toPx() }
    val dismissCommitPx = dismissPullPx * COMMIT_FRACTION
    // Per-frame drag big enough to call a flick rather than a deliberate push.
    val fastDragPx = with(density) { 12.dp.toPx() }
    // How far a gesture may have scrolled the list and still count as starting at the end.
    val nearEndPx = with(density) { 48.dp.toPx() }
    val maxPullPx = with(density) { 320.dp.toPx() }
    val maxStretchPx = with(density) { MAX_EDGE_STRETCH.toPx() }
    // The idle gaps are there so a scrubbed letter can be placed on the scrub line with room
    // to spare. A pinned search field already separates the list from the screen edge, and the
    // full gap on top of it read as dead space — and as a gap that changed size the moment you
    // started typing. Whichever end the field is on gets the search gap either way.
    val restingTopPadding =
        if (searchEnabled && !searchAtBottom) SEARCH_EDGE_PADDING else IDLE_TOP_PADDING
    val restingBottomPadding =
        if (searchEnabled && searchAtBottom) SEARCH_EDGE_PADDING else IDLE_BOTTOM_PADDING
    val idleTopPaddingPx = with(density) { restingTopPadding.roundToPx() }
    val idleBottomPaddingPx = with(density) { restingBottomPadding.roundToPx() }

    /** Signed: positive pulled down off the top of the list, negative up off the bottom. */
    var overPull by remember { mutableFloatStateOf(0f) }
    val collapseAnim = remember { Animatable(0f) }
    var collapsing by remember { mutableStateOf(false) }
    // Entering and collapsing are the same transform in opposite directions, so the distance
    // left to travel on the way in is fed through the very same path.
    val collapseProvider: () -> Float = {
        val entering = enterPullPx()
        when {
            collapsing -> collapseAnim.value
            entering > 0f -> entering
            else -> overPull
        }
    }

    // Both ends of the list share one elastic. A drag past an end stretches it, a fling into
    // an end seeds it with the leftover *velocity*, and it always springs back to rest.
    // Seeding from velocity rather than jumping to a fixed peak is what stops a second fling
    // from snapping the list: the new spring carries on from wherever the old one was.
    var stretchPx by remember { mutableFloatStateOf(0f) }
    val stretchAnim = remember { Animatable(0f) }
    var stretchSettling by remember { mutableStateOf(false) }
    val stretchProvider: () -> Float = {
        val raw = if (stretchSettling) stretchAnim.value else stretchPx
        raw.coerceIn(-maxStretchPx, maxStretchPx)
    }

    // Lets the edge gesture ask which app is under the finger and open it. The gesture outlives
    // this composition, so it reads the latest model and launch callback rather than this
    // frame's. y arrives in screen space; the list's own top is measured to bring it home.
    val currentModel by rememberUpdatedState(displayModel)
    val currentOnLaunch by rememberUpdatedState(onLaunch)
    var listTopPx by remember { mutableFloatStateOf(0f) }
    val currentOnOpenSettings by rememberUpdatedState(onOpenSettings)
    DisposableEffect(scrub, listState) {
        fun itemAt(screenY: Float): LazyListItemInfo? {
            // Item offsets are measured from where the content starts, below the top content
            // padding; viewportStartOffset is that padding, negated. The stretch moves the rows
            // in the draw phase only, so the measured top does not include it.
            val local = screenY - listTopPx - stretchProvider() + listState.layoutInfo.viewportStartOffset
            return listState.layoutInfo.visibleItemsInfo
                .firstOrNull { local >= it.offset && local < it.offset + it.size }
        }
        scrub.appAt = appAt@{ screenY ->
            val item = itemAt(screenY) ?: return@appAt null
            (currentModel.rows.getOrNull(item.index) as? AppListRow.Entry)?.app
        }
        scrub.settingsAt = { screenY -> itemAt(screenY)?.key == "settings" }
        scrub.launchApp = { app -> currentOnLaunch(app) }
        scrub.openSettings = { currentOnOpenSettings() }
        onDispose {
            scrub.appAt = null
            scrub.settingsAt = null
            scrub.launchApp = null
            scrub.openSettings = null
        }
    }

    // Everything the overlay left behind has to be cleared explicitly, because it stays
    // composed while hidden: the tail padding and the collapse transform from the last scrub
    // would otherwise still be there the next time it opens.
    val focusManager = LocalFocusManager.current
    val searchFocus = remember { FocusRequester() }
    // Asked for after the overlay is actually placed: a focus request against a field that has
    // not been laid out yet throws, and the field arrives with the rest of the list.
    LaunchedEffect(searchFocusTick) {
        if (searchFocusTick > 0 && searchEnabled) runCatching { searchFocus.requestFocus() }
    }
    LaunchedEffect(visible, autoKeyboard, searchEnabled) {
        if (visible && autoKeyboard && searchEnabled) {
            runCatching { searchFocus.requestFocus() }
        }
    }
    LaunchedEffect(visible) {
        if (!visible) {
            focusManager.clearFocus()
            highlightRange = IntRange.EMPTY
            overPull = 0f
            stretchPx = 0f
            collapsing = false
            scrub.clearPlacement()
            return@LaunchedEffect
        }
        // Back to the top on the way in rather than on the way out, and only when nothing has
        // asked for a letter.
        //
        // Hidden, this overlay is measured but never placed, and a scroll waits for a layout
        // that is not coming — so a scroll-to-top issued on close sat pending from then until
        // the list was next placed, which is the moment it opens. It and the tap's own scroll
        // then woke on the same layout pass and raced for the scroll mutex, and when the stale
        // one landed second the list opened at A having been told to go to N. Only ever on the
        // first open after the launcher started, because only then is one left pending.
        if (scrub.placement == null) listState.scrollToItem(0)
    }

    // How much of the scrub placement padding is still sitting on screen at each end, over and
    // above the gap the list idles with. Positive means that end has further to travel.
    fun topGapRemaining(): Float {
        val info = listState.layoutInfo
        val first = info.visibleItemsInfo.firstOrNull() ?: return 0f
        // Not the first row at the top means the gap is long gone above us.
        if (first.index > 0) return 0f
        return (first.offset - info.viewportStartOffset).toFloat() - idleTopPaddingPx
    }

    /**
     * How much further the list could still scroll forward. Large whenever the end is not even
     * on screen; zero when parked against it.
     */
    fun forwardRoom(): Float {
        val info = listState.layoutInfo
        val last = info.visibleItemsInfo.lastOrNull() ?: return Float.MAX_VALUE
        if (last.index < displayModel.rows.size) return Float.MAX_VALUE
        val bottom = (last.offset - info.viewportStartOffset + last.size).toFloat()
        return bottom + idleBottomPaddingPx - viewportHeightPx
    }

    /**
     * Whether the placement padding can be retired without anything appearing to move.
     *
     * A list short enough to show both ends at once can never clear either gap by scrolling,
     * so it is let through rather than left holding the padding for good.
     */
    fun placementSettled(): Boolean {
        val items = listState.layoutInfo.visibleItemsInfo
        val first = items.firstOrNull() ?: return true
        if (first.index == 0 && items.last().index >= displayModel.rows.size) return true
        return topGapRemaining() <= 0f
    }

    // A manual scroll means the scrub placement has served its purpose, so the alignment gap
    // can go — but it is ordinary scrollable space, so the finger is allowed to travel through
    // it rather than having it pulled out from underneath. That matters at A, which the scrub
    // parks against the top of the scroll range: there is nothing above to scroll back into, so
    // retiring the gap there could only shift the rows themselves and the first section would
    // snap upward. Waiting until it has scrolled off the top makes the change invisible, and
    // once gone the idle gap is all that is left, so there is no scrolling back into it unless
    // A is picked again.
    /**
     * The most of the placement gap that may still be shown, which only ever falls.
     *
     * The gap a scrub opens above the letter is ordinary scrollable space, so having ridden the
     * letter up from the line you could ride it straight back down to it. This is the ratchet
     * asked for: once the letter has been carried up to a tenth of the screen, a tenth is as
     * far back down as it goes, and the room it came from is not handed back until the letter
     * is picked again.
     *
     * Enforced by refusing the scroll rather than by shrinking the padding. Shrinking it moves
     * the content by the same amount the finger just did — the two add up and the list bolts to
     * the top, which is what the first attempt at this did.
     */
    var gapCeilingPx by remember { mutableFloatStateOf(Float.MAX_VALUE) }

    /**
     * The most blank that may still be shown under the last row, which only ever falls.
     *
     * This is the mirror of [gapCeilingPx], and the mirroring works here where every previous
     * attempt did not, because of which direction it refuses. The blank under the last row
     * grows when you scroll forward, into nothing, and shrinks when you scroll back toward the
     * apps. Refusing it to grow therefore stops the last letter travelling up past the line —
     * and leaves scrolling back entirely free, which is the only way out of the end of a list
     * and the thing the earlier clamps took away.
     */
    var blankCeilingPx by remember { mutableFloatStateOf(Float.MAX_VALUE) }

    /**
     * Whether the room under the last app is still being held for a placement.
     *
     * This is how the end of the list gets what the start gets from its ratchet. The room is
     * what lets the last letters reach the line, and it is taken away as soon as the last row
     * has been scrolled off — invisibly, because by then it is below the viewport. Coming back
     * afterwards, the list ends at its last app and the letter sits where its own content puts
     * it, which is the same "it cannot return to the line" the first letter has, reached
     * without refusing a single scroll.
     *
     * Held apart from [highlightRange], which cannot answer this: that range is retired the
     * moment the gap above has nothing left to give, and above the last letter it has nothing
     * to give at the outset.
     */
    var bottomRoomLive by remember { mutableStateOf(false) }

    var userDragged by remember { mutableStateOf(false) }

    /**
     * How much room is still held above the first row for the placed letter to sit on the line.
     *
     * A ratchet: it gives way as it scrolls off the top and never opens back up. Retiring it in
     * one step instead meant the gap sat there at full size through the whole scroll and then
     * vanished, and the scroll had to be compensated by exactly the amount it lost or the list
     * jumped by the difference. Letting it out by however much has already gone past the top
     * edge is the same arithmetic done continuously, and it cannot be seen for the same reason:
     * what is taken away is only ever what is no longer on screen.
     */
    // Taken away the moment the last row leaves the screen, which is the whole of the ratchet
    // at this end. Invisible when it happens: what is removed is below the viewport.
    LaunchedEffect(bottomRoomLive) {
        if (!bottomRoomLive) return@LaunchedEffect
        // Once the last row's bottom has reached the bottom of the screen, every pixel of the
        // room is below the fold and taking it away moves nothing.
        //
        // The condition was "the last row has left the viewport", which never came true: the
        // room keeps that row inside the measured viewport for as long as it is held, so the
        // list waited forever and the room was never given back. Asking where the row's bottom
        // edge is asks the question that was meant all along.
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()
            // Far enough past the fold to cover the gap above the first row as well, since
            // that one is let go at the same moment and the list has to be able to absorb it.
            // Waiting only for the room itself to clear the bottom edge left nothing spare, so
            // the compensating scroll came up short by whatever it could not find — which is
            // the shift felt as the last letter reached the edge.
            val slack = (sectionTopPx - idleTopPaddingPx).coerceAtLeast(0)
            last != null && (
                // Scrolled back far enough that the final row is not even on screen.
                last.index < info.totalItemsCount - 1 ||
                    // Or it is, and there is room under it for both to go at once.
                    last.offset + last.size >= info.viewportEndOffset + slack
                )
        }
            // The layout has not caught up at the moment this starts: the scroll to the letter
            // is still in flight, so the first reading describes where the list was a frame ago
            // and says the room is already spent. Waiting for it to be false once means waiting
            // for the letter to actually arrive.
            .dropWhile { it }
            .first { it }
        bottomRoomLive = false
    }

    LaunchedEffect(userDragged, scrubLetter, bottomRoomLive) {
        // Not while the room under the last row is still held. Down there the gap above the
        // first row is doing nothing — row zero is a whole alphabet away — but retiring it
        // still shortens the list by its height, and the compensation for that is capped by
        // how much room is left below, which the held room has already spoken for. What is
        // left uncovered is the jump felt on the first drag away from the last letter. Both
        // are let go together instead, once the list is back among the apps and there is room
        // to absorb it.
        if (!userDragged || scrubLetter != null || highlightRange.isEmpty() || bottomRoomLive) {
            return@LaunchedEffect
        }
        snapshotFlow { placementSettled() }.first { it }
        if (highlightRange.isEmpty()) return@LaunchedEffect

        // The top padding falls from the scrub line back to the idle gap, so that is exactly
        // how far the content would rise — compensating by anything else leaves the list
        // jumping by the difference.
        //
        // Except against the bottom, where shrinking the padding shortens the scroll range by
        // the same amount and the clamp slides us back by whatever no longer fits, doing part
        // of the job already. Compensating the full amount on top of that is itself a jump, so
        // only what the clamp cannot absorb is asked for.
        val shrinkBy = (sectionTopPx - idleTopPaddingPx).toFloat()
        val compensate = minOf(shrinkBy, forwardRoom()).coerceAtLeast(0f)
        highlightRange = IntRange.EMPTY
        // dispatchRawDelta rather than scrollBy: the drag that got us here holds the scroll
        // mutex at UserInput priority, and a scrollBy would just be canceled by it.
        if (compensate > 0f) listState.dispatchRawDelta(-compensate)
    }

    LaunchedEffect(scrubRowIndex, scrubPlacement, displayModel) {
        if (scrubRowIndex < 0) return@LaunchedEffect
        // The next letter's header ends this section. Walking the rows to find it copied the
        // whole tail of the list on every one of the ~26 letter changes in a gesture.
        val end = displayModel.letterIndex.firstOrNull { it.second > scrubRowIndex }?.second ?: displayModel.rows.size

        // Room before the scroll, and a frame for it to land in. The scroll clamps against the
        // range as it stands when it runs, so asking for the room afterwards leaves the letter
        // stopped short of the line with the room arriving behind it.
        //
        // Offered to every placement rather than only to the last section. Whether a letter
        // needs any is not a question about which letter it is: it is whether the apps below it
        // are enough to push it up to the line, and the last several letters of an alphabet are
        // never enough between them. Guessing by position put the final letter on the line and
        // left the four or five before it short.
        if (lastLetterToLine && !bottomRoomLive) {
            bottomRoomLive = true
            withFrameNanos { }
        }

        listState.scrollToItem(scrubRowIndex)
        highlightRange = scrubRowIndex until end
        // A fresh placement opens the room again; from here the ratchet only closes it.
        gapCeilingPx = Float.MAX_VALUE
        blankCeilingPx = Float.MAX_VALUE
        if (bottomRoomLive) {
            // Now ask what the room was actually worth, once the scroll has landed. Blank left
            // under the last row means this letter leant on it and the ratchet has something to
            // hold; none means it reached the line on its own apps, and the room goes back
            // before it can add a screen of empty scrolling to the end of the list.
            //
            // Measured here and not left to the first drag: that reading arrives before the
            // list has settled and describes more blank than the placement left, so the ceiling
            // opened above the line and the list ran up into the difference before stopping.
            withFrameNanos { }
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()
            val blank = if (last != null && last.index == info.totalItemsCount - 1) {
                (info.viewportEndOffset - (last.offset + last.size)).toFloat()
            } else {
                0f
            }
            if (blank > 0f) blankCeilingPx = blank else bottomRoomLive = false
        }
        // This placement is fresh, so the next drag is the one that retires it.
        userDragged = false
    }

    // Walking on through a letter while the finger rests on it. A row at a time rather than a
    // fling, because the point is to read what goes past.
    val holdScrolling = scrub.holdScrolling
    LaunchedEffect(holdScrolling, holdScrollSpeed) {
        if (!holdScrolling) return@LaunchedEffect
        val rowPx = listState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.index > 0 }?.size?.toFloat() ?: return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val seconds = (now - last) / 1_000_000_000f
            last = now
            val delta = rowPx * holdScrollSpeed * seconds
            // dispatchRawDelta for the reason given where the gap is compensated: a scrollBy
            // takes the scroll mutex, and anything else that wants it — the placement scroll,
            // an overscroll settling — cancels this one. That cancellation propagates out of
            // the loop and the walk stops for good, a letter or two in, which is exactly how
            // it behaved.
            if (delta > 0f) listState.dispatchRawDelta(delta)
        }
    }

    // With the finger over the apps and near the top or bottom of the list, the list scrolls
    // that way by itself, faster the closer the finger gets, so every app of a letter longer
    // than the screen can still be reached without letting go. The rows moving under a still
    // finger change which one it is on, so the highlight is worked out again as they go.
    val onApps = scrub.onApps
    LaunchedEffect(onApps) {
        if (!onApps) return@LaunchedEffect
        val zonePx = with(density) { AUTO_SCROLL_ZONE_DP.dp.toPx() }
        val maxSpeedPx = with(density) { AUTO_SCROLL_MAX_DP_PER_S.dp.toPx() }
        var last = withFrameNanos { it }
        // A finger that arrives inside a zone starts at its edge, so only moving on toward the
        // end scrolls; otherwise arriving there sent the list off the letter at once (#179).
        // The zone grows back as the finger moves away.
        val arrivedAt = scrub.appsFingerY - listTopPx
        var topEdge = arrivedAt.coerceIn(0f, zonePx)
        var bottomEdge = Float.NaN
        while (true) {
            val now = withFrameNanos { it }
            val seconds = (now - last) / 1_000_000_000f
            last = now
            val y = scrub.appsFingerY - listTopPx
            val height = listState.layoutInfo.viewportSize.height
            if (bottomEdge.isNaN()) bottomEdge = arrivedAt.coerceIn(height - zonePx, height.toFloat())
            if (y > topEdge) topEdge = y.coerceAtMost(zonePx)
            if (y < bottomEdge) bottomEdge = y.coerceAtLeast(height - zonePx)
            val depth = when {
                y < topEdge -> -(topEdge - y) / zonePx
                y > bottomEdge -> (y - bottomEdge) / zonePx
                else -> 0f
            }.coerceIn(-1f, 1f)
            if (depth == 0f) continue
            // Squared, so the edge of the zone creeps and only its far end hurries.
            // dispatchRawDelta for the same reason the hold walk uses it.
            listState.dispatchRawDelta(depth * kotlin.math.abs(depth) * maxSpeedPx * seconds)
            scrub.setHover(scrub.hoverAt(scrub.appsFingerY))
        }
    }

    val scope = rememberCoroutineScope()

    val listConnection = remember(dismissPullPx, maxPullPx, maxStretchPx, fastDragPx, nearEndPx, viewportHeightPx, listState) {
        object : NestedScrollConnection {
            /** True between the first drag of a gesture and the fling that ends it. */
            private var dragging = false

            /**
             * Whether the drag in progress began with the list already parked against that
             * end, which is what makes a pull from it a collapse rather than a scroll.
             */
            private var topPullEligible = false
            private var bottomPullEligible = false

            /**
             * Whether this gesture may collapse the overlay.
             *
             * Requiring it to *begin* against the end meant scrolling back to the top and
             * pushing on did nothing, and a collapse only answered on a second, separate
             * drag. What actually needs guarding against is a flick slamming into the end and
             * shrinking the overlay mid-scroll — so a gesture arms if it barely scrolled the
             * list at all, or if it is travelling slowly by the time it gets there. A long
             * fast flick satisfies neither.
             */
            private var pullArmed = false

            /** How far this gesture has scrolled the list, to tell a pull from a flick. */
            private var scrolledInGesture = 0f

            /** The edge spring, held so a finger arriving mid-settle can take it over. */
            private var settleJob: Job? = null

            private fun stretch(delta: Float) {
                // Rubber band: the further it goes, the less each pixel counts.
                val resistance = 1f - (abs(stretchPx) / maxStretchPx).coerceIn(0f, 0.9f)
                stretchPx = (stretchPx + delta * resistance).coerceIn(-maxStretchPx, maxStretchPx)
            }

            /**
             * Runs the edge spring without making the fling wait for it.
             *
             * Awaited inside onPostFling it held the connection in its settling state for the
             * spring's whole duration, and every guard below turns a drag away while that is
             * true — so a flick that coasted into the end swallowed the next pull entirely and
             * the collapse only answered on the swipe after. Launched separately it can simply
             * be cancelled the moment a finger comes back down.
             */
            private fun startSettle(velocity: Float) {
                settleJob?.cancel()
                settleJob = scope.launch { settleStretch(velocity) }
            }

            /** Ends a settle in progress and hands its position back to the finger. */
            private fun takeOverSettle() {
                settleJob?.cancel()
                settleJob = null
                if (stretchSettling) {
                    stretchPx = stretchAnim.value.coerceIn(-maxStretchPx, maxStretchPx)
                    stretchSettling = false
                }
            }

            private suspend fun settleStretch(velocity: Float) {
                val headroom = (1f - abs(stretchPx) / maxStretchPx).coerceIn(0f, 1f)
                stretchSettling = true
                try {
                    stretchAnim.snapTo(stretchPx.coerceIn(-maxStretchPx, maxStretchPx))
                    stretchPx = 0f
                    stretchAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = EDGE_STRETCH_DAMPING,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                        // Scaled by what headroom is left before the clamp: seeding a full
                        // fling on top of an already-stretched edge drives the spring past
                        // maxStretchPx, and the draw clamps it there for a few frames — a
                        // flat spot in the middle of the motion, which reads as a hitch.
                        initialVelocity = (velocity * headroom).coerceIn(
                            -maxStretchPx * 12f,
                            maxStretchPx * 12f,
                        ),
                    )
                } finally {
                    // Handing the live value back means an interrupted settle continues from
                    // where it was instead of snapping flat.
                    stretchPx = stretchAnim.value.coerceIn(-maxStretchPx, maxStretchPx)
                    stretchSettling = false
                }
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.Drag && !dragging) {
                    dragging = true
                    // Cancellation is not instant, so the state is handed over here and now
                    // rather than a frame later when the coroutine notices.
                    takeOverSettle()
                    // A finger on the list, as opposed to a programmatic scrub scroll.
                    userDragged = true
                    // Scrolling means looking rather than typing, and the keyboard is covering
                    // half of what is being looked at. It stays gone until the field is tapped
                    // again, since coming back on its own is how it got in the way.
                    focusManager.clearFocus()
                    // Collapsing has to be a deliberate pull from rest. Letting a scroll that
                    // merely *arrives* at an end turn into one is what made a fast flick
                    // shrink and fade the whole list halfway through the gesture.
                    topPullEligible = !listState.canScrollBackward
                    bottomPullEligible = !listState.canScrollForward
                    pullArmed = false
                    scrolledInGesture = 0f
                }
                if (collapsing || stretchSettling) return Offset.Zero
                // The gap a placement opens above the first row closes and stays closed.
                //
                // Only ever this gap, and only while row zero is on screen. There is no
                // matching clamp at the other end: the first letter is left by its heading
                // rising, so refusing the other direction costs nothing, while the last letter
                // is left by its heading descending — refusing that leaves the end of the list
                // with no way out but further in. What the end needs instead is for the room
                // to be taken away once it is behind you, which is done in the layout rather
                // than here.
                //
                // A fling counts as much as a finger. Gated on Drag alone, letting go mid-swipe
                // handed the gap straight back, which is a ratchet that undoes itself.
                // Each half gated on what actually outlives the placement it belongs to.
                //
                // Both used to sit behind highlightRange, which is cleared within a frame of
                // placing anything but the first letter — placementSettled() calls a placement
                // spent the moment row zero is not the one on screen, and above every other
                // letter it never is. So every clamp written for the end of the list has been
                // behind a condition that was already false, which is why none of them did
                // anything at all.
                if (source == NestedScrollSource.Drag || source == NestedScrollSource.Fling) {
                    val info = listState.layoutInfo
                    val first = info.visibleItemsInfo.firstOrNull()
                    if (first != null && first.index == 0 && !highlightRange.isEmpty()) {
                        val gap = (first.offset - info.viewportStartOffset).toFloat()
                        if (gap < gapCeilingPx) gapCeilingPx = gap
                        if (available.y > 0f) {
                            val room = (gapCeilingPx - gap).coerceAtLeast(0f)
                            if (available.y > room) {
                                // Handed to the elastic rather than swallowed, the same as at
                                // the other end. Pulling on past a gap that will not open is
                                // the list being pulled off the top of itself, and that should
                                // mean here what it means down there.
                                val excess = available.y - room
                                val resistance = 1f - (abs(overPull) / maxPullPx).coerceIn(0f, 0.75f)
                                overPull = (overPull + excess * resistance)
                                    .coerceIn(-maxPullPx, maxPullPx)
                                return available
                            }
                        }
                    }
                    val last = info.visibleItemsInfo.lastOrNull()
                    if (bottomRoomLive && last != null && last.index == info.totalItemsCount - 1) {
                        val blank = (info.viewportEndOffset - (last.offset + last.size)).toFloat()
                        if (blank < blankCeilingPx) blankCeilingPx = blank
                        if (available.y < 0f) {
                            val room = (blankCeilingPx - blank).coerceAtLeast(0f)
                            if (-available.y > room) {
                                // Refused, but not swallowed. Consuming it outright left
                                // nothing for the elastic to pick up, so pulling on past the
                                // line stopped meaning anything and the list could no longer
                                // be pulled off its end to go home. What the clamp will not
                                // spend on scrolling goes where it would have gone had the
                                // list simply run out, which is what it has done.
                                val excess = available.y + room
                                val resistance = 1f - (abs(overPull) / maxPullPx).coerceIn(0f, 0.75f)
                                overPull = (overPull + excess * resistance)
                                    .coerceIn(-maxPullPx, maxPullPx)
                                return available
                            }
                        }
                    }
                }
                // Spend whatever is outstanding before the list is allowed to move again, so
                // winding a gesture back never has the two running at once.
                if (overPull > 0f && available.y < 0f) {
                    val used = maxOf(available.y, -overPull)
                    overPull = (overPull + used).coerceAtLeast(0f)
                    return Offset(0f, used)
                }
                if (overPull < 0f && available.y > 0f) {
                    val used = minOf(available.y, -overPull)
                    overPull = (overPull + used).coerceAtMost(0f)
                    return Offset(0f, used)
                }
                if (stretchPx > 0f && available.y < 0f) {
                    val used = maxOf(available.y, -stretchPx)
                    stretchPx += used
                    return Offset(0f, used)
                }
                if (stretchPx < 0f && available.y > 0f) {
                    val used = minOf(available.y, -stretchPx)
                    stretchPx += used
                    return Offset(0f, used)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                // Only a finger stretches an end; a fling that runs out of content is dealt
                // with in onPostFling, where its velocity is still known.
                if (collapsing || stretchSettling || source != NestedScrollSource.Drag) {
                    return Offset.Zero
                }
                scrolledInGesture += abs(consumed.y)
                if (available.y == 0f) return Offset.Zero
                if (scrolledInGesture <= nearEndPx || abs(available.y) <= fastDragPx) pullArmed = true
                val startedAtThisEnd = if (available.y > 0f) topPullEligible else bottomPullEligible
                val pulling = startedAtThisEnd || pullArmed
                if (pulling) {
                    // Signed: pulled down off the top is positive, pulled up off the bottom is
                    // negative, and every reader below works off the sign rather than a
                    // separate flag for which end is in play.
                    val resistance = 1f - (abs(overPull) / maxPullPx).coerceIn(0f, 0.75f)
                    overPull = (overPull + available.y * resistance).coerceIn(-maxPullPx, maxPullPx)
                    return available
                }
                stretch(available.y)
                return available
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                dragging = false
                pullArmed = false
                scrolledInGesture = 0f
                if (collapsing || stretchSettling) return Velocity.Zero
                if (overPull != 0f) {
                    val pulled = overPull
                    val away = if (pulled > 0f) 1f else -1f
                    // Flung on past the threshold counts even when the pull itself is short.
                    val flungAway = available.y * away > 800f
                    val dismissing = abs(pulled) > dismissCommitPx ||
                        (flungAway && abs(pulled) > dismissCommitPx * 0.4f)
                    collapsing = true
                    try {
                        collapseAnim.snapTo(pulled)
                        overPull = 0f
                        if (dismissing) {
                            collapseAnim.animateTo(
                                // Off whichever edge it was heading for.
                                targetValue = viewportHeightPx.toFloat() * away,
                                animationSpec = tween(240, easing = FastOutLinearInEasing),
                            )
                            currentDismiss()
                        } else {
                            collapseAnim.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                            )
                        }
                    } finally {
                        // Also on the way out of a canceled fling — the next gesture landing
                        // on top of this one — or the overlay stays parked halfway down the
                        // screen for good. Nothing of it is on screen by then either way,
                        // because a hidden overlay is measured but never placed.
                        collapsing = false
                    }
                    return available
                }
                if (stretchPx != 0f) {
                    startSettle(available.y)
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (collapsing || stretchSettling || available.y == 0f) return Velocity.Zero
                startSettle(available.y)
                return available
            }
        }
    }

    // Long-press anywhere in the list (not just favorites) to edit that app.
    // Keyed by row rather than by app: the same app can be listed twice, under its letter and
    // in an open folder or a section, and a long press opened the menu on both.
    var menuForKey by remember { mutableStateOf<String?>(null) }
    val folderById = remember(displayModel) {
        displayModel.rows.filterIsInstance<AppListRow.FolderRow>().associate { it.folder.id to it.folder }
    }
    var menuOffset by remember { mutableStateOf(DpOffset.Zero) }
    var editDialogFor by remember { mutableStateOf<AppInfo?>(null) }
    LaunchedEffect(visible) {
        if (!visible) {
            menuForKey = null
            editDialogFor = null
        }
    }
    val touchPosition = remember { mutableStateOf(Offset.Zero) }

    // The vertical span the rows actually occupy. A tap inside it belongs to the list even
    // when it misses a label — a section header, the gap under the last app of a letter —
    // and dismissing on those is what made the list feel like it was fighting you.
    fun isOnListContent(y: Float): Boolean {
        val info = listState.layoutInfo
        val first = info.visibleItemsInfo.firstOrNull() ?: return false
        val last = info.visibleItemsInfo.last()
        return y >= first.offset - info.viewportStartOffset &&
            y < last.offset + last.size - info.viewportStartOffset
    }

    // Same reason as the home screen: the rows inherit the ambient style, so one provider
    // puts the shadow behind every name rather than each call naming it.
    CompositionLocalProvider(
        LocalTextStyle provides LocalTextStyle.current.copy(
            shadow = launcherTextShadow(textShadow, contentColor, textShadowStrength),
        ),
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(listConnection)
            .pointerInput(listState) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val start = down.position
                    var claimed = false
                    var moved = false
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.isConsumed) claimed = true
                        val delta = change.position - start
                        if (delta.getDistance() > viewConfiguration.touchSlop) moved = true

                        if (!change.pressed) break
                    }

                    // A tap no row, letter or scroll claimed, landing clear of the list
                    // itself = a tap on the wallpaper.
                    // Taps are in overlay space and the list is in its own; only a field above it
                    // shifts the two apart.
                    val listOffset = if (searchEnabled && !searchAtBottom) searchHeightPx else 0
                    if (claimed || moved || isOnListContent(start.y - listOffset)) return@awaitEachGesture

                    currentDismiss()
                }
            },
    ) {
      Box(
          modifier = Modifier
              .fillMaxSize()
              .graphicsLayer {
                  val pulled = collapseProvider()
                  val progress = (abs(pulled) / dismissPullPx).coerceIn(0f, 1f)
                  translationY = pulled * 0.6f
                  val scale = 1f - 0.12f * progress
                  scaleX = scale
                  scaleY = scale
                  alpha = 1f - 0.85f * progress
              },
      ) {
        // The keyboard covers the bottom of the overlay, and with a field pinned down there
        // the window used to be panned bodily up to reveal it, taking the top of the results
        // off screen with it. Insetting instead leaves the overlay where it is and gives the
        // list the space that is actually left.
        // Ignoring visibility deliberately: a plain statusBarsPadding follows the bar as it
        // fades, and the inset drops to zero the instant the fade ends, so the whole overlay
        // jumped up into the space. The gap is held by what the setting asks for instead, which
        // does not change while the list is open.
        Column(
            modifier = Modifier
                // Sideways the camera cutout runs down an edge rather than along the top, and
                // the list ran under it. Horizontal sides only, so upright is unchanged.
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                // Capped and held against the strip's own side, so on a wide screen the names
                // stay next to the letters being scrubbed instead of a screen away from them.
                .widthIn(max = MAX_LIST_WIDTH)
                .align(if (activeSide == EdgeSide.LEFT) Alignment.TopStart else Alignment.TopEnd)
                .fillMaxSize()
                .then(
                    if (statusBarHidden) {
                        Modifier
                    } else {
                        Modifier.windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                    }
                )
                .imePadding()
        ) {
        val onSpeechRecognizer: () -> Boolean = {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PROMPT, context.getString(R.string.applist_search))
            runCatching { speechRecognizer.launch(intent) }.isSuccess.also { if (it) onAwaitSpeech() }
        }
        val onSearchGo: () -> Unit = {
            val first = displayModel.rows.filterIsInstance<AppListRow.Entry>().firstOrNull()
            val tags = tagsToOffer(matchingTags, anyAppMatches = first != null)
            when {
                first != null -> onLaunch(first.app)
                tags.size > 1 -> tagChoice = tags
                tags.size == 1 -> addTagAndClear(tags[0])
                webSearchFallback && displayModel.rows.isEmpty() && query.isNotBlank() ->
                    onWebSearch(query.trim())
            }
        }
        if (searchEnabled && !searchAtBottom) {
            // Pinned above the list rather than scrolling with it as a first item: every row
            // index the scrub placement works from would shift by one, and the field would
            // disappear the moment you scrolled.
            SearchField(
                listVisible = visible,
                trailingInset = searchTrailingInset,
                query = query,
                onQueryChange = onQueryChange,
                contentColor = contentColor,
                onGo = onSearchGo,
                onDismiss = onDismiss,
                onSpeechRecognizer = onSpeechRecognizer,
                searchFeatures = searchFeatures,
                tags = tagOptions,
                selectedTags = selectedTags,
                onToggleTag = toggleTag,
                onClearTags = { selectedTags = emptyList() },
                savedTagFolders = savedTagFolders,
                onApplyTags = applyTags,
                onSaveTagFolder = onSaveTagFolder,
                onDeleteTagFolder = onDeleteTagFolder,
                allApps = allApps,
                appsWithTag = appsWithTag,
                nameOverrides = nameOverrides,
                iconSizeDp = iconSizeDp,
                onSetTagApps = saveTagApps,
                modifier = Modifier
                    .onSizeChanged { searchHeightPx = it.height }
                    .focusRequester(searchFocus),
            )
        }
        if (searchFeatures.tags && !searchEnabled) {
            TagPickerRow(
                listVisible = visible,
                tags = tagOptions,
                selectedTags = selectedTags,
                contentColor = contentColor,
                stripSide = stripSide,
                stripInset = stripInset,
                onToggleTag = toggleTag,
                onClearTags = { selectedTags = emptyList() },
                savedTagFolders = savedTagFolders,
                onApplyTags = applyTags,
                onSaveTagFolder = onSaveTagFolder,
                onDeleteTagFolder = onDeleteTagFolder,
                allApps = allApps,
                appsWithTag = appsWithTag,
                nameOverrides = nameOverrides,
                iconSizeDp = iconSizeDp,
                onSetTagApps = saveTagApps,
            )
        }
        // The last tags stay in the row while it closes.
        var chipTags by remember { mutableStateOf(selectedTags) }
        if (selectedTags.isNotEmpty()) chipTags = selectedTags
        AnimatedVisibility(visible = selectedTags.isNotEmpty(), enter = motionExpand, exit = motionShrink) {
            TagChipsRow(
                tags = chipTags,
                contentColor = contentColor,
                stripSide = stripSide,
                stripInset = stripInset,
                onRemove = toggleTag,
                onClear = { selectedTags = emptyList() },
            )
        }
        Box(modifier = Modifier.weight(1f)) {
        CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { listTopPx = it.positionInRoot().y }
                .graphicsLayer {
                    translationY = stretchProvider()
                    // The mask below blends against this layer alone, so it can take the
                    // rows' alpha away without touching anything drawn behind them.
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    // Dissolves the rows at both ends rather than painting black over them.
                    // A painted fade had to be opaque enough to hide text, which left a hard
                    // step wherever its edge met the overlay — glaring against a pinned search
                    // field, and darker still where two of them met. Taking the rows' own
                    // alpha instead leaves the background exactly as it was, so they fade into
                    // it however light or dark the wallpaper dim has made it.
                    val fade = (FADE_HEIGHT.toPx() / size.height).coerceIn(0f, 0.5f)
                    if (fade > 0f) {
                        // Each end fades only while something is actually scrolled past it.
                        // A fade that is always on dims the first and last rows even at rest,
                        // which is what the gap above A was there to hold them clear of.
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 1f - topFade),
                                fade to Color.Black,
                                1f - fade to Color.Black,
                                1f to Color.Black.copy(alpha = 1f - bottomFade),
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                },
            // Room above A and below Z, so every letter lands on the same line — including the
            // last, which used to stop wherever its own content ran out because there was
            // nothing underneath to scroll it up with (#71). The cost is a screen's worth of
            // empty space past the settings row while a letter is placed, which is why it is
            // only there while one is: at rest the list ends where its content does.
            contentPadding = with(density) {
                val top = when {
                    searching || showingRecents -> SEARCH_EDGE_PADDING
                    scrubLetter != null || !highlightRange.isEmpty() -> sectionTopPx.toDp()
                    else -> restingTopPadding
                }
                // The strip is drawn over this list, not beside it, so the side it occupies
                // has to be held clear. Held on every side the setting allows, not on the one
                // this scrub happened to come from: with both edges enabled that was whichever
                // edge you opened from, so every row jumped across the screen when you next
                // opened from the other one. A margin against an edge the strip can appear on
                // is worth more than a list that will not stay still.
                PaddingValues(
                    start = if (stripSide != EdgeSide.RIGHT) stripInset else 0.dp,
                    end = if (stripSide != EdgeSide.LEFT) stripInset else 0.dp,
                    top = top,
                    bottom = when {
                        searching -> SEARCH_EDGE_PADDING
                        // Whatever is left of the screen below the line, so the last letters
                        // have something to be scrolled up into.
                        //
                        // Held for as long as the list is open rather than only while a letter
                        // is placed. Added at the moment of placement it was a jump: the scroll
                        // range grew and the rows moved under the scroll that was already
                        // happening, so the end of the alphabet arrived with a lurch while the
                        // start slid. Steady room costs a screen of empty space under the last
                        // app, which is the whole of what this setting is agreeing to.
                        lastLetterToLine && bottomRoomLive ->
                            (viewportHeightPx - sectionTopPx).coerceAtLeast(0).toDp()
                        else -> restingBottomPadding
                    },
                )
            },
        ) {
            if (searching && query.isNotBlank() && matchingTags.isNotEmpty()) {
                item(key = "tagmatch") {
                    Row(
                        modifier = Modifier
                            .animateItem(fadeInSpec = tween(MOTION_MS), placementSpec = null, fadeOutSpec = tween(MOTION_MS))
                            .fillMaxWidth()
                            .clickable {
                                if (matchingTags.size == 1) {
                                    addTagAndClear(matchingTags[0])
                                } else {
                                    tagChoice = matchingTags
                                }
                            }
                            .padding(horizontal = 24.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Label,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                matchingTags.joinToString(", "),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                stringResource(R.string.applist_filter_tags),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            )
                        }
                    }
                }
            }

            if (searching && webSearchFallback && displayModel.rows.isEmpty()) {
                item(key = "websearch") {
                    val term = query.trim()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onWebSearch(term) }
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.width(16.dp))
                        Text(
                            stringResource(R.string.applist_search_web, term),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            if (selectedTags.isNotEmpty() && displayModel.rows.isEmpty()) {
                item(key = "tagempty") {
                    Box(
                        modifier = Modifier
                            .animateItem(fadeInSpec = tween(MOTION_MS), placementSpec = null, fadeOutSpec = tween(MOTION_MS))
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp, vertical = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            stringResource(R.string.applist_no_tag_matches),
                            color = contentColor.copy(alpha = 0.7f),
                            fontSize = (labelSizeSp + 1).sp,
                        )
                    }
                }
            }

            itemsIndexed(
                items = displayModel.rows,
                // The section is part of the key because the same app legitimately appears
                // twice: once under its letter and again under a section that repeats it.
                key = { _, row -> rowKey(row) },
                // Headers and app rows are laid out nothing alike; telling the list so lets
                // it reuse each kind against its own pool while scrubbing.
                contentType = { _, row ->
                    when (row) {
                        is AppListRow.Header -> 0
                        is AppListRow.Entry -> 1
                        is AppListRow.FolderRow -> 2
                        is AppListRow.TagGroup -> 3
                    }
                },
            ) { index, row ->
                Box(
                    // Read in the draw phase on purpose: the scrub fade would otherwise
                    // recompose every visible row on every frame of the 180ms tween.
                    // With no list behind the search, the recent apps and the results fade in.
                    modifier = Modifier
                        .then(
                            if (!searchOnly) Modifier else Modifier.animateItem(
                                fadeInSpec = tween(MOTION_MS), placementSpec = null, fadeOutSpec = null,
                            ),
                        )
                        .graphicsLayer {
                            alpha = if (index in highlightRange) 1f else othersAlpha
                        },
                ) {
                when (row) {
                    is AppListRow.Header -> SectionHeader(row.text, labelSizeSp, contentColor, alignment)
                    is AppListRow.TagGroup -> TagGroupRow(
                        tags = row.tags,
                        selectedTags = selectedTags,
                        contentColor = contentColor,
                        labelSizeSp = labelSizeSp,
                        alignment = alignment,
                        onClick = {
                            if (row.tags.size == 1) toggleTag(row.tags[0])
                            else tagGroupChoice = row.tags
                        },
                    )
                    is AppListRow.FolderRow -> FolderListRow(
                        row = row,
                        contentColor = contentColor,
                        alignment = alignment,
                        iconSide = iconSide,
                        iconSizeDp = iconSizeDp,
                        labelSizeSp = labelSizeSp,
                        onHome = favoriteKeys.contains(folderToken(row.folder.id)),
                        menuExpanded = menuForKey == rowKey(row),
                        menuOffset = menuOffset,
                        touchPosition = touchPosition,
                        onToggle = { onToggleFolder(row.folder) },
                        onLongPress = { offset -> menuOffset = offset; menuForKey = rowKey(row) },
                        onDismissMenu = { menuForKey = null },
                        onManage = { menuForKey = null; onManageFolder(row.folder) },
                        onEdit = { menuForKey = null; onEditFolder(row.folder) },
                        onSetOnHome = { menuForKey = null; onSetFolderOnHome(row.folder, it) },
                        onDelete = { menuForKey = null; onDeleteFolder(row.folder) },
                    )
                    is AppListRow.Entry -> Box(
                        // A folder's apps sit in from it, so where the folder ends is plain.
                        Modifier.padding(
                            start = if (row.inFolder && alignment == HomeAlignment.LEFT) FOLDER_INDENT else 0.dp,
                            end = if (row.inFolder && alignment == HomeAlignment.RIGHT) FOLDER_INDENT else 0.dp,
                        ).alpha(if (row.app.packageName in heldPackages) HELD_APP_ALPHA else 1f)
                    ) { AppRow(
                        shortcutSwipe = shortcutSwipe,
                        favoritesEditable = favoritesEditable,
                        contentColor = contentColor,
                        alignment = alignment,
                        iconSide = iconSide,
                        app = row.app,
                        label = displayName(row.app),
                        iconSizeDp = iconSizeDp,
                        labelSizeSp = labelSizeSp,
                        isFavorite = favoriteKeys.contains(row.app.key),
                        hovered = { scrub.hoverKey == row.app.key },
                        menuExpanded = menuForKey == rowKey(row),
                        menuOffset = menuOffset,
                        touchPosition = touchPosition,
                        onLaunch = { onLaunch(row.app) },
                        onLongPress = { offset -> menuOffset = offset; menuForKey = rowKey(row) },
                        onDismissMenu = { menuForKey = null },
                        onSetFavorite = { onSetFavorite(row.app, it) },
                        onEdit = { editDialogFor = row.app },
                        onAppInfo = { onAppInfo(row.app) },
                        onUnpin = { onUnpinShortcut(row.app) },
                        onHide = { onHideApp(row.app, row.app.key !in hiddenApps) },
                        isHidden = row.app.key in hiddenApps,
                        onMoveToFolder = {
                            val from = row.section?.removePrefix("folder:")
                                ?.takeIf { row.inFolder }
                                ?.let { id -> folderById[id] }
                            if (from != null) onMoveFolderApp(from, row.app) else onMoveToFolder(row.app)
                        },
                        onRemoveFromFolder = row.section?.removePrefix("folder:")
                            ?.takeIf { row.inFolder }
                            ?.let { id -> folderById[id] }
                            ?.takeIf { it.tag == null }
                            ?.let { folder -> { onRemoveFromFolder(folder, row.app) } },
                    ) }
                }
                }
            }

            // Settings shortcut, pinned after Z. Optional: it is the one row in a list of
            // apps that is not an app, and someone who knows the long press is there has no
            // use for it.
            if (showSettingsRow && !searchBlank) item(key = "settings", contentType = "settings") {
                // Set apart from the apps above it: it is the one row here that is not one.
                Spacer(Modifier.height(SETTINGS_ROW_GAP))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        // Shown in full while the strip is on its mark or a finger is over it,
                        // the way a letter's apps are (#221).
                        .graphicsLayer {
                            alpha = if (scrubRowIndex == displayModel.rows.size || scrub.hoverKey == SETTINGS_HOVER_KEY) {
                                1f
                            } else {
                                othersAlpha
                            }
                        }
                        .clickable(onClick = onOpenSettings)
                        .heightIn(min = MIN_ROW_HEIGHT)
                        .padding(horizontal = 28.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = when (alignment) {
                        HomeAlignment.LEFT -> Arrangement.Start
                        HomeAlignment.CENTER -> Arrangement.Center
                        HomeAlignment.RIGHT -> Arrangement.End
                    },
                ) {
                    if (alignment == HomeAlignment.RIGHT) {
                        Text(
                            stringResource(R.string.action_open_settings),
                            color = contentColor.copy(alpha = 0.8f),
                            fontSize = labelSizeSp.sp,
                        )
                        Spacer(Modifier.width(16.dp))
                        Icon(Icons.Filled.Settings, contentDescription = null, tint = contentColor.copy(alpha = 0.8f))
                    } else {
                        Icon(Icons.Filled.Settings, contentDescription = null, tint = contentColor.copy(alpha = 0.8f))
                        Spacer(Modifier.width(16.dp))
                        Text(
                            stringResource(R.string.action_open_settings),
                            color = contentColor.copy(alpha = 0.8f),
                            fontSize = labelSizeSp.sp,
                        )
                    }
                }
            }
        }
        }

        }
        if (searchEnabled && searchAtBottom) {
            SearchField(
                listVisible = visible,
                trailingInset = searchTrailingInset,
                query = query,
                onQueryChange = onQueryChange,
                contentColor = contentColor,
                onGo = onSearchGo,
                onDismiss = onDismiss,
                onSpeechRecognizer = onSpeechRecognizer,
                searchFeatures = searchFeatures,
                atBottom = true,
                tags = tagOptions,
                selectedTags = selectedTags,
                onToggleTag = toggleTag,
                onClearTags = { selectedTags = emptyList() },
                savedTagFolders = savedTagFolders,
                onApplyTags = applyTags,
                onSaveTagFolder = onSaveTagFolder,
                onDeleteTagFolder = onDeleteTagFolder,
                allApps = allApps,
                appsWithTag = appsWithTag,
                nameOverrides = nameOverrides,
                iconSizeDp = iconSizeDp,
                onSetTagApps = saveTagApps,
                modifier = Modifier.focusRequester(searchFocus),
            )
        }
        }

        if (showAlphabet && !searching && !searchBlank) {
            EdgeScrubber(
                letters = displayModel.letters,
                scrubY = scrubY,
                pullPx = pullPx,
                band = band,
                side = activeSide,
                style = scrubStyle,
                ripple = rippleParams,
                reach = scrubReach,
                shiftPx = shiftPx,
                color = contentColor,
                modifier = Modifier
                    .align(
                        if (activeSide == EdgeSide.LEFT) Alignment.CenterStart else Alignment.CenterEnd
                    )
                    .graphicsLayer { alpha = lettersAlpha.value },
            )
        }

        editDialogFor?.let { target ->
            EditAppDialog(
                currentName = displayName(target),
                onConfirmName = { name -> onSetName(target, name); editDialogFor = null },
                onChangeIcon = { name ->
                    if (name.trim() != displayName(target)) onSetName(target, name.trim())
                    onChangeIcon(target)
                    editDialogFor = null
                },
                onDismiss = { editDialogFor = null },
                currentNickname = searchNicknames[target.key].orEmpty(),
                onConfirmNickname = { onSetNickname(target, it) },
                currentTags = searchTags[target.key].orEmpty().takeIf { searchFeatures.tags },
                onConfirmTags = { onSetTags(target, it) },
            )
        }

        // Bubble for the current letter, dragged out from the strip and springing back.
        if (scrubLetter != null && scrubBubbleShape != ScrubBubbleShape.HIDDEN) {
            val bubble = 72.dp
            val halfPx = with(density) { (bubble / 2).toPx() }
            val insetPx = with(density) { scrubBubbleInsetDp(scrubReach).dp.toPx() }
            Surface(
                color = Color.Black.copy(alpha = 0.6f),
                shape = when (scrubBubbleShape) {
                    ScrubBubbleShape.CIRCLE -> CircleShape
                    ScrubBubbleShape.SQUARE -> RectangleShape
                    else -> RoundedCornerShape(22.dp)
                },
                modifier = Modifier
                    .align(if (activeSide == EdgeSide.LEFT) Alignment.TopStart else Alignment.TopEnd)
                    .offset {
                        val x = insetPx + pullPx()
                        IntOffset(
                            x = if (activeSide == EdgeSide.LEFT) x.roundToInt() else -x.roundToInt(),
                            y = ((scrubY() ?: 0f) - halfPx).roundToInt(),
                        )
                    }
                    .size(bubble)
                    .graphicsLayer { alpha = lettersAlpha.value },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val swatch = scrubSwatch(scrubLetter)
                    if (swatch == null) {
                        Text(
                            scrubLetter.toString(),
                            color = Color.White,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    } else {
                        // Sorting by color: the bubble shows the color under the finger.
                        Box(
                            Modifier
                                .fillMaxSize(0.6f)
                                .background(swatch, CircleShape),
                        )
                    }
                }
            }
        }
      }
    }
    }
    tagChoice.takeIf { it.isNotEmpty() }?.let { choices ->
        AlertDialog(
            onDismissRequest = { tagChoice = emptyList() },
            title = { Text(stringResource(R.string.applist_tags)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    choices.forEach { tag ->
                        TextButton(
                            onClick = { addTagAndClear(tag) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(tag, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { tagChoice = emptyList() }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
    tagGroupChoice.takeIf { it.isNotEmpty() }?.let { choices ->
        AlertDialog(
            onDismissRequest = { tagGroupChoice = emptyList() },
            title = { Text(stringResource(R.string.applist_tags)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    choices.forEach { tag ->
                        val checked = selectedTags.any { it.equals(tag, ignoreCase = true) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { toggleTag(tag) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = checked, onCheckedChange = null)
                            Spacer(Modifier.width(12.dp))
                            Text(tag)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { tagGroupChoice = emptyList() }) {
                    Text(stringResource(R.string.action_done))
                }
            },
            dismissButton = if (selectedTags.isNotEmpty()) {
                {
                    TextButton(onClick = {
                        selectedTags = emptyList()
                        tagGroupChoice = emptyList()
                    }) {
                        Text(stringResource(R.string.applist_clear_tags))
                    }
                }
            } else {
                null
            },
        )
    }
}

@Composable
private fun SectionHeader(text: String, labelSizeSp: Int, contentColor: Color, alignment: HomeAlignment) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp),
        contentAlignment = when (alignment) {
            HomeAlignment.LEFT -> Alignment.CenterStart
            HomeAlignment.CENTER -> Alignment.Center
            HomeAlignment.RIGHT -> Alignment.CenterEnd
        },
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = (labelSizeSp + 2).sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
        )
    }
}

@Composable
private fun TagGroupRow(
    tags: List<String>,
    selectedTags: List<String>,
    contentColor: Color,
    labelSizeSp: Int,
    alignment: HomeAlignment,
    onClick: () -> Unit,
) {
    val active = tags.any { tag -> selectedTags.any { it.equals(tag, ignoreCase = true) } }
    val tint = if (active) MaterialTheme.colorScheme.primary else contentColor.copy(alpha = 0.75f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .background(
                color = if (active) contentColor.copy(alpha = 0.12f) else Color.Transparent,
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = when (alignment) {
            HomeAlignment.LEFT -> Arrangement.Start
            HomeAlignment.CENTER -> Arrangement.Center
            HomeAlignment.RIGHT -> Arrangement.End
        },
    ) {
        Icon(Icons.Filled.Label, contentDescription = null, tint = tint)
        Spacer(Modifier.width(10.dp))
        Text(
            text = tags.joinToString(", "),
            color = if (active) MaterialTheme.colorScheme.primary else contentColor,
            fontSize = labelSizeSp.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AppRow(
    shortcutSwipe: ShortcutSwipe,
    /** False when the favorites are computed, so starring would write to a list nobody sees. */
    favoritesEditable: Boolean,
    contentColor: Color,
    alignment: HomeAlignment,
    iconSide: IconSide,
    touchPosition: MutableState<Offset>,
    app: AppInfo,
    label: String,
    iconSizeDp: Int,
    labelSizeSp: Int,
    isFavorite: Boolean,
    /** The finger of an edge gesture is resting on this row. */
    hovered: () -> Boolean,
    menuExpanded: Boolean,
    menuOffset: DpOffset,
    onLaunch: () -> Unit,
    onLongPress: (DpOffset) -> Unit,
    onDismissMenu: () -> Unit,
    onSetFavorite: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onAppInfo: () -> Unit,
    onUnpin: () -> Unit,
    onHide: () -> Unit,
    onMoveToFolder: () -> Unit,
    /** Hidden apps only ever reach this list through a search. */
    isHidden: Boolean,
    /** Set for an app listed inside an open folder. */
    onRemoveFromFolder: (() -> Unit)? = null,
) {
    // Same press treatment as the home screen: the stock ripple all but vanishes against a
    // wallpaper, and without any feedback a tap that did register reads as one that didn't.
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val density = LocalDensity.current
    var shortcutMenu by remember { mutableStateOf(false) }
    val popupConfig = LocalIconConfig.current

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // Ahead of the inset, so the long-press menu is still placed against the
                // whole row rather than 20dp to the left of the finger.
                .recordTouchPosition(touchPosition)
                .swipeForShortcuts(shortcutSwipe, app.kind == EntryKind.APP) {
                    shortcutMenu = true
                }
                .padding(horizontal = 20.dp)
                .background(
                    color = if (pressed) contentColor.copy(alpha = 0.15f) else Color.Transparent,
                    shape = RoundedCornerShape(18.dp),
                )
                // Read while drawing, so the finger moving from row to row repaints one rectangle
                // instead of recomposing every visible row.
                .drawBehind {
                    if (hovered()) {
                        drawRoundRect(
                            color = contentColor.copy(alpha = 0.15f),
                            cornerRadius = CornerRadius(18.dp.toPx()),
                        )
                    }
                }
                .combinedClickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onLaunch,
                    onLongClick = {
                        onLongPress(
                            with(density) {
                                DpOffset(touchPosition.value.x.toDp(), touchPosition.value.y.toDp())
                            }
                        )
                    },
                )
                // The whole row is the target, not the label: at small icon sizes the strip
                // left to tap was thinner than a fingertip.
                .heightIn(min = MIN_ROW_HEIGHT)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = when (alignment) {
                HomeAlignment.LEFT -> Arrangement.Start
                HomeAlignment.CENTER -> Arrangement.Center
                HomeAlignment.RIGHT -> Arrangement.End
            },
        ) {
            val gap = if (LocalIconConfig.current.showIcons) 16.dp else 0.dp
            // fill = false so the label takes only the width it needs and the icon stays
            // beside it; a plain weight spans the row and pins the icon to the far edge.
            val labelModifier = Modifier.weight(1f, fill = false)
            val text: @Composable () -> Unit = {
                Text(
                    label,
                    // Dimmed, because a hidden app only ever turns up here through a search
                    // and nothing else on the row says it is one. A shortcut its publisher
                    // has switched off gets the same treatment, for the same reason: it is
                    // listed, but tapping it only explains why it will not open.
                    color = if (isHidden || app.disabled || app.unavailable) contentColor.copy(alpha = 0.5f) else contentColor,
                    fontSize = labelSizeSp.sp,
                    modifier = labelModifier,
                    textAlign = when (alignment) {
                        HomeAlignment.LEFT -> TextAlign.Start
                        HomeAlignment.CENTER -> TextAlign.Center
                        HomeAlignment.RIGHT -> TextAlign.End
                    },
                )
            }
            // Centerd rows balance the icon with a spacer on the label's far side, so the
            // text lands on the screen's center line rather than the pair straddling it.
            val showIcons = LocalIconConfig.current.showIcons
            val balance: @Composable () -> Unit = {
                if (alignment == HomeAlignment.CENTER && showIcons) {
                    Spacer(Modifier.width(iconSizeDp.dp + gap))
                }
            }
            if (iconSide == IconSide.RIGHT) {
                balance()
                text()
                Spacer(Modifier.width(gap))
                AppIcon(app = app, sizeDp = iconSizeDp)
            } else {
                AppIcon(app = app, sizeDp = iconSizeDp)
                Spacer(Modifier.width(gap))
                text()
                balance()
            }
        }

        AppShortcutMenu(app, shortcutMenu, labelSizeSp) { shortcutMenu = false }

        // With every switch off there is nothing to list, and an empty card would still open.
        val hasItems = hasAppMenuItems(
            app.kind,
            favorite = favoritesEditable && popupConfig.popupShowFavorite,
            edit = popupConfig.popupShowEdit,
            appInfo = popupConfig.popupShowAppInfo,
            moveToFolder = popupConfig.popupShowMoveFolder,
            hide = popupConfig.popupShowHide,
            removeFromFolder = onRemoveFromFolder != null,
        )
        DropdownMenu(expanded = menuExpanded && hasItems, onDismissRequest = onDismissMenu, offset = menuOffset) {
            // Not offered while the favorites keep themselves. Starring an app wrote to a list
            // nothing was drawing, so the app never appeared and there was nothing on screen to
            // say why — which is what #77 reported as favorites being broken.
            if (favoritesEditable && popupConfig.popupShowFavorite) {
                DropdownMenuItem(
                    text = { Text(stringResource(if (isFavorite) R.string.applist_remove_favorite else R.string.applist_add_favorite)) },
                    leadingIcon = {
                        Icon(
                            if (isFavorite) Icons.Filled.StarBorder else Icons.Filled.Star,
                            contentDescription = null,
                        )
                    },
                    onClick = { onDismissMenu(); onSetFavorite(!isFavorite) },
                )
            }
            if (popupConfig.popupShowEdit) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_edit_icon_and_name)) },
                    leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
                    onClick = { onDismissMenu(); onEdit() },
                )
            }
            // Only an installed app has a settings screen to open; a row that stands for
            // something else — a shortcut, the private space — would send the system looking
            // for a package that is not there.
            if (app.kind == EntryKind.APP && popupConfig.popupShowAppInfo) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_app_info)) },
                    leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                    onClick = { onDismissMenu(); onAppInfo() },
                )
            }
            if (app.kind == EntryKind.PRIVATE_SPACE && app.componentName.className == PRIVATE_SPACE_UNLOCKED_CLASS) {
                val context = LocalContext.current
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.private_space_install_apps)) },
                    leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    onClick = {
                        onDismissMenu()
                        val repo = (context.applicationContext as VictoriaApp).appRepository
                        if (!repo.openPrivateSpaceStore(context)) {
                            Toast.makeText(context, R.string.private_space_install_failed, Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            }
            if (app.kind == EntryKind.PRIVATE_SPACE) {
                val context = LocalContext.current
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.private_space_settings)) },
                    leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                    onClick = {
                        onDismissMenu()
                        val repo = (context.applicationContext as VictoriaApp).appRepository
                        if (!repo.openPrivateSpaceSettings(context)) {
                            Toast.makeText(context, R.string.private_space_settings_failed, Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            }
            // Hands the shortcut back to the app that pinned it, which is the only way one
            // ever leaves: nothing uninstalls a shortcut.
            if (app.kind == EntryKind.SHORTCUT) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_remove_shortcut)) },
                    leadingIcon = { Icon(Icons.Filled.LinkOff, contentDescription = null) },
                    onClick = { onDismissMenu(); onUnpin() },
                )
            }
            if (popupConfig.popupShowMoveFolder) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_move_to_folder)) },
                    leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null) },
                    onClick = { onDismissMenu(); onMoveToFolder() },
                )
            }
            onRemoveFromFolder?.let { remove ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.home_folder_remove_app)) },
                    leadingIcon = { Icon(Icons.Filled.LinkOff, contentDescription = null) },
                    onClick = { onDismissMenu(); remove() },
                )
            }
            if (popupConfig.popupShowHide) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                if (isHidden) R.string.applist_unhide else R.string.applist_hide
                            )
                        )
                    },
                    leadingIcon = {
                        Icon(
                            if (isHidden) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = null,
                        )
                    },
                    onClick = { onDismissMenu(); onHide() },
                )
            }
        }
    }
}

private fun rowKey(row: AppListRow): String = when (row) {
    is AppListRow.Header -> "header:${row.text}"
    is AppListRow.TagGroup -> "tagrow:${row.letter}"
    is AppListRow.FolderRow -> "folderrow:${row.folder.id}"
    is AppListRow.Entry -> row.section?.let { "$it:${row.app.key}" } ?: row.app.key
}

private val FOLDER_INDENT = 24.dp

/** A folder filed in the list. A tap opens it in place, as it does on the home screen. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderListRow(
    row: AppListRow.FolderRow,
    contentColor: Color,
    alignment: HomeAlignment,
    iconSide: IconSide,
    iconSizeDp: Int,
    labelSizeSp: Int,
    onHome: Boolean,
    menuExpanded: Boolean,
    menuOffset: DpOffset,
    touchPosition: MutableState<Offset>,
    onToggle: () -> Unit,
    onLongPress: (DpOffset) -> Unit,
    onDismissMenu: () -> Unit,
    onManage: () -> Unit,
    onSetOnHome: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit = {},
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val density = LocalDensity.current
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .recordTouchPosition(touchPosition)
                .padding(horizontal = 20.dp)
                .background(
                    color = if (pressed) contentColor.copy(alpha = 0.15f) else Color.Transparent,
                    shape = RoundedCornerShape(18.dp),
                )
                .combinedClickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onToggle,
                    onLongClick = {
                        onLongPress(
                            with(density) {
                                DpOffset(touchPosition.value.x.toDp(), touchPosition.value.y.toDp())
                            }
                        )
                    },
                )
                .heightIn(min = MIN_ROW_HEIGHT)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = when (alignment) {
                HomeAlignment.LEFT -> Arrangement.Start
                HomeAlignment.CENTER -> Arrangement.Center
                HomeAlignment.RIGHT -> Arrangement.End
            },
        ) {
            val gap = if (LocalIconConfig.current.showIcons) 16.dp else 0.dp
            val icon: @Composable () -> Unit = {
                FolderIcon(row.members, iconSizeDp, contentColor, row.folder.icon)
            }
            val text: @Composable () -> Unit = {
                Text(
                    row.folder.name,
                    color = contentColor,
                    fontSize = labelSizeSp.sp,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            if (iconSide == IconSide.RIGHT) {
                text()
                Spacer(Modifier.width(gap))
                icon()
            } else {
                icon()
                Spacer(Modifier.width(gap))
                text()
            }
        }

        DropdownMenu(expanded = menuExpanded, onDismissRequest = onDismissMenu, offset = menuOffset) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_edit_icon_and_name)) },
                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                onClick = onEdit,
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.home_folder_choose_apps)) },
                leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
                onClick = onManage,
            )
            DropdownMenuItem(
                text = {
                    Text(stringResource(if (onHome) R.string.folder_remove_from_home else R.string.folder_add_to_home))
                },
                leadingIcon = { Icon(if (onHome) Icons.Filled.StarBorder else Icons.Filled.Star, contentDescription = null) },
                onClick = { onSetOnHome(!onHome) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.home_folder_delete)) },
                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                onClick = onDelete,
            )
        }
    }
}

private const val GOOGLE_APP_PACKAGE = "com.google.android.googlequicksearchbox"

private fun startGoogleIntent(context: Context, intents: List<Intent>): Boolean {
    for (intent in intents) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(intent) }.isSuccess) return true
    }
    return false
}

private fun launchGoogleVoiceSearch(context: Context): Boolean = startGoogleIntent(
    context,
    listOf(
        Intent().setClassName(GOOGLE_APP_PACKAGE, "$GOOGLE_APP_PACKAGE.VoiceSearchActivity"),
        Intent("$GOOGLE_APP_PACKAGE.VOICE_SEARCH").setPackage(GOOGLE_APP_PACKAGE),
    ),
)

private fun launchGoogleSongSearch(context: Context): Boolean = startGoogleIntent(
    context,
    listOf(
        Intent("$GOOGLE_APP_PACKAGE.MUSIC_SEARCH").setPackage(GOOGLE_APP_PACKAGE),
        Intent("$GOOGLE_APP_PACKAGE.action.SONG_SEARCH").setPackage(GOOGLE_APP_PACKAGE),
        Intent().setClassName(GOOGLE_APP_PACKAGE, "$GOOGLE_APP_PACKAGE.MusicSearchActivity"),
    ),
)

/** The app list's own search box, styled against the wallpaper rather than a surface. */
@Composable
private fun SearchField(
    listVisible: Boolean,
    trailingInset: Dp,
    query: String,
    onQueryChange: (String) -> Unit,
    contentColor: Color,
    onGo: () -> Unit,
    onDismiss: () -> Unit,
    /** The system's recognizer, for a phone without the Google app; false when there is none. */
    onSpeechRecognizer: () -> Boolean,
    searchFeatures: SearchFeatures,
    tags: List<String> = emptyList(),
    selectedTags: List<String> = emptyList(),
    onToggleTag: (String) -> Unit = {},
    onClearTags: () -> Unit = {},
    savedTagFolders: List<TagFolder> = emptyList(),
    onApplyTags: (List<String>) -> Unit = {},
    onSaveTagFolder: (String, List<String>) -> Unit = { _, _ -> },
    onDeleteTagFolder: (String) -> Unit = {},
    allApps: List<AppInfo> = emptyList(),
    appsWithTag: (String) -> Set<String> = { emptySet() },
    nameOverrides: Map<String, String> = emptyMap(),
    iconSizeDp: Int = 56,
    onSetTagApps: (String, String, Set<String>) -> Unit = { _, _, _ -> },
    atBottom: Boolean = false,
    modifier: Modifier = Modifier,
) {
    // Held with its cursor so that text arriving from outside, such as a key typed on the home
    // screen, leaves the cursor after it rather than in front (#224).
    var field by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    val value = if (field.text == query) field else TextFieldValue(query, TextRange(query.length))
    val context = LocalContext.current
    OutlinedTextField(
        value = value,
        onValueChange = {
            field = it
            if (it.text != query) onQueryChange(it.text)
        },
        singleLine = true,
        // The key is already there and already means this; asking is the long way round to the
        // one app you have just finished spelling. Nothing happens when nothing matched.
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onGo() }),
        placeholder = { Text(stringResource(R.string.applist_search), color = contentColor.copy(alpha = 0.6f)) },
        leadingIcon = {
            Icon(Icons.Filled.Search, contentDescription = null, tint = contentColor.copy(alpha = 0.7f))
        },
        trailingIcon = {
            // The edge zone lies over the list while the query is empty, and would take a tap
            // meant for one of these. Typing removes the zone, and the room goes to the text.
            Row(
                modifier = Modifier.padding(end = if (query.isEmpty()) trailingInset else 0.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (searchFeatures.tags) {
                    TagMenuButton(
                        listVisible = listVisible,
                        tags = tags,
                        selectedTags = selectedTags,
                        contentColor = contentColor,
                        onToggleTag = onToggleTag,
                        onClearTags = onClearTags,
                        savedTagFolders = savedTagFolders,
                        onApplyTags = onApplyTags,
                        onSaveTagFolder = onSaveTagFolder,
                        onDeleteTagFolder = onDeleteTagFolder,
                        allApps = allApps,
                        appsWithTag = appsWithTag,
                        nameOverrides = nameOverrides,
                        iconSizeDp = iconSizeDp,
                        onSetTagApps = onSetTagApps,
                    )
                }
                if (searchFeatures.voiceSongButtons) {
                    IconButton(onClick = {
                        if (launchGoogleVoiceSearch(context)) {
                            onDismiss()
                        } else if (!onSpeechRecognizer()) {
                            Toast.makeText(context, R.string.applist_google_unavailable, Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(
                            Icons.Filled.Mic,
                            contentDescription = stringResource(R.string.applist_voice_search),
                            tint = contentColor.copy(alpha = 0.7f),
                        )
                    }
                    IconButton(onClick = {
                        if (launchGoogleSongSearch(context)) {
                            onDismiss()
                        } else {
                            Toast.makeText(context, R.string.applist_google_unavailable, Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(
                            Icons.Filled.MusicNote,
                            contentDescription = stringResource(R.string.applist_song_search),
                            tint = contentColor.copy(alpha = 0.7f),
                        )
                    }
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.icon_picker_clear_search),
                            tint = contentColor.copy(alpha = 0.7f),
                        )
                    }
                }
            }
        },
        shape = RoundedCornerShape(28.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = contentColor,
            unfocusedTextColor = contentColor,
            cursorColor = contentColor,
            focusedBorderColor = contentColor.copy(alpha = 0.5f),
            unfocusedBorderColor = contentColor.copy(alpha = 0.3f),
            // No fill of its own. A fixed black tint read as a separate panel laid over the
            // overlay, and how separate depended on the wallpaper dim underneath it: barely
            // visible undimmed, a slab of black at full dim. Transparent composites to
            // exactly the overlay's own background at every dim, so the outline and the icons
            // are what say this is a field.
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
        ),
        modifier = modifier
            // The overlay draws under both system bars, so without this the field sits behind
            // the clock at the top, or the gesture pill at the bottom.
            .then(
                if (atBottom) {
                    // The column's own ime padding has already cleared the keyboard, so
                    // adding the gesture bar on top of it would double the gap.
                    Modifier.windowInsetsPadding(WindowInsets.navigationBars.exclude(WindowInsets.ime))
                } else {
                    // The status bar is the column's problem now, so that the rows clear it too.
                    Modifier
                }
            )
            .fillMaxWidth()
            .padding(
                // Edge to edge: the field is the search surface, not a card inset from it.
                top = if (atBottom) 8.dp else 12.dp,
                bottom = if (atBottom) 12.dp else 8.dp,
            ),
    )
}

/** Opens the tag picker from the search field, with every tag offered as a checkbox. */
@Composable
private fun TagMenuButton(
    listVisible: Boolean,
    tags: List<String>,
    selectedTags: List<String>,
    contentColor: Color,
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
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                Icons.Filled.Label,
                contentDescription = stringResource(R.string.applist_filter_tags),
                tint = if (selectedTags.isEmpty()) contentColor.copy(alpha = 0.7f) else contentColor,
            )
        }
        TagPickerMenu(
            listVisible = listVisible,
            expanded = expanded,
            onDismissRequest = { expanded = false },
            tags = tags,
            selectedTags = selectedTags,
            onToggleTag = onToggleTag,
            onClearTags = onClearTags,
            savedTagFolders = savedTagFolders,
            onApplyTags = onApplyTags,
            onSaveTagFolder = onSaveTagFolder,
            onDeleteTagFolder = onDeleteTagFolder,
            allApps = allApps,
            appsWithTag = appsWithTag,
            nameOverrides = nameOverrides,
            iconSizeDp = iconSizeDp,
            onSetTagApps = onSetTagApps,
        )
    }
}

/** The tag picker itself. Taps leave it open so several tags can be stacked in one go. */
@Composable
private fun TagPickerMenu(
    listVisible: Boolean,
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    tags: List<String>,
    selectedTags: List<String>,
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
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    var folderName by remember { mutableStateOf("") }
    var tagEditorFor by remember { mutableStateOf<String?>(null) }
    // The closed list stays composed, so its menu and dialogs would otherwise stay up over home.
    LaunchedEffect(listVisible) {
        if (!listVisible) {
            onDismissRequest()
            showSaveDialog = false
            tagEditorFor = null
        }
    }
    DropdownMenu(expanded = expanded, onDismissRequest = onDismissRequest) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.applist_new_tag)) },
            leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
            onClick = {
                tagEditorFor = ""
                onDismissRequest()
            },
        )
        if (selectedTags.isNotEmpty()) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.applist_clear_tags)) },
                leadingIcon = { Icon(Icons.Filled.Close, contentDescription = null) },
                onClick = onClearTags,
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.applist_save_tag_folder)) },
                leadingIcon = { Icon(Icons.Filled.Save, contentDescription = null) },
                onClick = {
                    folderName = ""
                    showSaveDialog = true
                    onDismissRequest()
                },
            )
        }
        if (savedTagFolders.isNotEmpty()) {
            Text(
                stringResource(R.string.applist_saved_tag_folders),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            savedTagFolders.forEach { folder ->
                DropdownMenuItem(
                    text = { Text(folder.name) },
                    leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { onDeleteTagFolder(folder.id) }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.applist_delete_tag_folder),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    onClick = {
                        onApplyTags(folder.tags)
                        onDismissRequest()
                    },
                )
            }
        }
        tags.forEach { tag ->
            val selected = selectedTags.any { it.equals(tag, ignoreCase = true) }
            DropdownMenuItem(
                text = {
                    Text(
                        tag,
                        modifier = Modifier.padding(start = (tagDepth(tag) * 12).dp),
                    )
                },
                leadingIcon = { Checkbox(checked = selected, onCheckedChange = null) },
                trailingIcon = {
                    IconButton(onClick = {
                        tagEditorFor = tag
                        onDismissRequest()
                    }) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.applist_edit_tag_apps, tag),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                onClick = { onToggleTag(tag) },
            )
        }
    }
    if (showSaveDialog) {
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

/** Shown when search is off, so the tag picker does not depend on there being a search box. */
@Composable
private fun TagPickerRow(
    listVisible: Boolean,
    tags: List<String>,
    selectedTags: List<String>,
    contentColor: Color,
    stripSide: EdgeSide,
    stripInset: Dp,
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
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (stripSide != EdgeSide.RIGHT) stripInset else 8.dp,
                end = if (stripSide != EdgeSide.LEFT) stripInset else 8.dp,
                top = 8.dp,
                bottom = 4.dp,
            ),
    ) {
        Box {
            Surface(
                color = contentColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(50),
                modifier = Modifier.clickable { expanded = true },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.Label,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(
                            if (selectedTags.isEmpty()) R.string.applist_tags
                            else R.string.applist_tags_selected,
                            selectedTags.size,
                        ),
                        color = contentColor,
                        fontSize = 14.sp,
                    )
                }
            }
            TagPickerMenu(
                listVisible = listVisible,
                expanded = expanded,
                onDismissRequest = { expanded = false },
                tags = tags,
                selectedTags = selectedTags,
                onToggleTag = onToggleTag,
                onClearTags = onClearTags,
                savedTagFolders = savedTagFolders,
                onApplyTags = onApplyTags,
                onSaveTagFolder = onSaveTagFolder,
                onDeleteTagFolder = onDeleteTagFolder,
                allApps = allApps,
                appsWithTag = appsWithTag,
                nameOverrides = nameOverrides,
                iconSizeDp = iconSizeDp,
                onSetTagApps = onSetTagApps,
            )
        }
    }
}

/** The tags chosen so far, stacked above the list like the name of an on-demand folder. */
@Composable
private fun TagChipsRow(
    tags: List<String>,
    contentColor: Color,
    stripSide: EdgeSide,
    stripInset: Dp,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (stripSide != EdgeSide.RIGHT) stripInset else 8.dp,
                end = if (stripSide != EdgeSide.LEFT) stripInset else 8.dp,
                top = 4.dp,
                bottom = 4.dp,
            )
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tags.forEach { tag ->
            Surface(
                color = contentColor.copy(alpha = 0.16f),
                shape = RoundedCornerShape(50),
                modifier = Modifier.clickable { onRemove(tag) },
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(tag, color = contentColor, fontSize = 13.sp)
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.applist_remove_tag, tag),
                        tint = contentColor.copy(alpha = 0.8f),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
        Surface(
            color = contentColor.copy(alpha = 0.1f),
            shape = RoundedCornerShape(50),
            modifier = Modifier.clickable(onClick = onClear),
        ) {
            Text(
                stringResource(R.string.applist_clear_tags),
                color = contentColor.copy(alpha = 0.85f),
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}
