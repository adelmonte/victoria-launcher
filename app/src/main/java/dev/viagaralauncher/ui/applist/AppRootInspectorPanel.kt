// SPDX-License-Identifier: GPL-3.0-or-later
package dev.viagaralauncher.ui.applist

import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import dev.viagaralauncher.R
import dev.viagaralauncher.data.AppInfo
import dev.viagaralauncher.root.AppBatteryInspectionData
import dev.viagaralauncher.root.AppInspectionData
import dev.viagaralauncher.root.AppProcessStatus
import dev.viagaralauncher.root.AppRootInspector
import dev.viagaralauncher.root.PowerImpactLevel
import dev.viagaralauncher.ui.common.AppIcon
import dev.viagaralauncher.ui.theme.dynamicBorderColor
import dev.viagaralauncher.ui.theme.dynamicSurfaceColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

@Immutable
data class AppInspectionTarget(
    val app: AppInfo,
    val displayName: String,
    val anchorBounds: Rect? = null,
)

private enum class InspectorTab {
    MEMORY,
    ACTIONS,
    NETWORK,
    BATTERY,
    PERMISSIONS,
}

private enum class DataPeriod {
    TODAY,
    LAST_7_DAYS,
    TOTAL,
}

/**
 * Animated in-app overlay displaying live root-backed telemetry (CPU, RAM PSS, real-time and
 * historical network usage, battery drain, permissions, and quick root actions) for an app.
 */
@Composable
fun AppRootInspectorOverlay(
    target: AppInspectionTarget?,
    onDismiss: () -> Unit,
    onOpenNetworkMonitor: () -> Unit,
) {
    var activeTarget by remember { mutableStateOf<AppInspectionTarget?>(null) }
    val openAnim = remember { Animatable(0f) }

    LaunchedEffect(target) {
        if (target != null) {
            activeTarget = target
            openAnim.snapTo(0f)
            openAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        } else if (activeTarget != null) {
            openAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 190),
            )
            activeTarget = null
        }
    }

    val currentTarget = activeTarget ?: return
    val progress = openAnim.value.coerceIn(0f, 1f)

    BackHandler(enabled = activeTarget != null) {
        onDismiss()
    }

    val density = LocalDensity.current
    val screenHeightPx = with(density) { LocalConfiguration.current.screenHeightDp.dp.toPx() }
    val originYFraction = remember(currentTarget.anchorBounds, screenHeightPx) {
        val bounds = currentTarget.anchorBounds
        if (bounds != null && screenHeightPx > 0f) {
            (bounds.centerY() / screenHeightPx).coerceIn(0.12f, 0.88f)
        } else {
            0.35f
        }
    }
    val startOffsetYPx = remember(currentTarget.anchorBounds, screenHeightPx) {
        val bounds = currentTarget.anchorBounds
        if (bounds != null && screenHeightPx > 0f) {
            (bounds.centerY() - screenHeightPx * 0.5f) * 0.35f
        } else {
            -with(density) { 40.dp.toPx() }
        }
    }

    val systemBarsPadding = WindowInsets.systemBars.asPaddingValues()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(20f)
            .background(Color.Black.copy(alpha = 0.52f * progress))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(systemBarsPadding),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scale = 0.78f + (0.22f * progress)
                    scaleX = scale
                    scaleY = scale
                    alpha = progress
                    translationY = startOffsetYPx * (1f - progress)
                    transformOrigin = TransformOrigin(0.5f, originYFraction)
                },
            contentAlignment = Alignment.Center,
        ) {
            AppRootInspectorPanelContent(
                app = currentTarget.app,
                displayName = currentTarget.displayName,
                onDismissRequest = onDismiss,
                onOpenNetworkMonitor = {
                    onDismiss()
                    onOpenNetworkMonitor()
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppRootInspectorPanelContent(
    app: AppInfo,
    displayName: String,
    onDismissRequest: () -> Unit,
    onOpenNetworkMonitor: () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var inspectionData by remember(app.packageName) { mutableStateOf<AppInspectionData?>(null) }
    var isLoading by remember(app.packageName) { mutableStateOf(true) }
    var isRefreshing by remember(app.packageName) { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(InspectorTab.MEMORY) }
    var selectedPeriod by remember { mutableStateOf(DataPeriod.TODAY) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var feedbackIsError by remember { mutableStateOf(false) }

    LaunchedEffect(feedbackMessage) {
        if (feedbackMessage != null) {
            delay(2800L)
            feedbackMessage = null
        }
    }

    val onShowFeedback: (String, Boolean) -> Unit = { msg, isErr ->
        feedbackMessage = msg
        feedbackIsError = isErr
    }

    fun refreshData(showIndicator: Boolean = false) {
        scope.launch {
            if (showIndicator) isRefreshing = true
            val result = AppRootInspector.inspectApp(context, app.packageName)
            result.fold(
                onSuccess = { data -> inspectionData = data },
                onFailure = { err ->
                    if (showIndicator) {
                        onShowFeedback(err.message ?: context.getString(R.string.root_inspector_root_failed), true)
                    }
                },
            )
            isLoading = false
            isRefreshing = false
        }
    }

    LaunchedEffect(app.packageName) {
        while (isActive) {
            val result = AppRootInspector.inspectApp(context, app.packageName)
            result.fold(
                onSuccess = { data -> inspectionData = data },
                onFailure = { /* Retain existing data on transient error */ },
            )
            isLoading = false
            delay(2000L)
        }
    }

    val dismissThresholdPx = with(density) { 110.dp.toPx() }

    Surface(
        modifier = Modifier
            .fillMaxWidth(0.94f)
            .fillMaxHeight(0.86f)
            .offset { IntOffset(0, dragOffsetY.roundToInt()) }
            .clip(RoundedCornerShape(24.dp))
            .border(1.dp, dynamicBorderColor(), RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
        color = dynamicSurfaceColor().copy(alpha = 0.96f),
        tonalElevation = 8.dp,
        shadowElevation = 16.dp,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                // Drag handle pill (swipe down to close)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 5.dp)
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragEnd = {
                                    if (dragOffsetY > dismissThresholdPx) {
                                        onDismissRequest()
                                    } else {
                                        dragOffsetY = 0f
                                    }
                                },
                                onDragCancel = { dragOffsetY = 0f },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffsetY = (dragOffsetY + dragAmount.y).coerceAtLeast(0f)
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(3.5.dp)
                            .clip(CircleShape)
                            .background(colorScheme.onSurface.copy(alpha = 0.24f)),
                    )
                }

                // Header: Icon + Name + Status Badge + Refresh/Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    AppIcon(
                        app = app,
                        sizeDp = 38,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(10.dp)),
                    )

                    Spacer(Modifier.width(10.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Top,
                    ) {
                        Text(
                            text = displayName,
                            color = colorScheme.onSurface,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = app.packageName,
                            color = colorScheme.onSurface.copy(alpha = 0.55f),
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(3.dp))

                        val currentStatus = inspectionData?.status ?: AppProcessStatus.STOPPED
                        val badgeColor = when (currentStatus) {
                            AppProcessStatus.FOREGROUND -> Color(0xFF10B981)
                            AppProcessStatus.BACKGROUND -> Color(0xFF3B82F6)
                            AppProcessStatus.STOPPED -> colorScheme.onSurface.copy(alpha = 0.45f)
                        }
                        val badgeText = when (currentStatus) {
                            AppProcessStatus.FOREGROUND -> stringResource(R.string.root_inspector_status_foreground)
                            AppProcessStatus.BACKGROUND -> stringResource(R.string.root_inspector_status_background)
                            AppProcessStatus.STOPPED -> stringResource(R.string.root_inspector_status_stopped)
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            StatusPill(text = badgeText, color = badgeColor)
                            if (currentStatus != AppProcessStatus.STOPPED) {
                                StatusPill(
                                    text = stringResource(R.string.root_inspector_live_active),
                                    color = Color(0xFF10B981),
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        IconButton(
                            onClick = { refreshData(showIndicator = true) },
                            enabled = !isRefreshing,
                            modifier = Modifier.size(30.dp),
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = colorScheme.primary,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = stringResource(R.string.action_reset),
                                    tint = colorScheme.onSurface.copy(alpha = 0.75f),
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismissRequest,
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.action_close),
                                tint = colorScheme.onSurface.copy(alpha = 0.75f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(32.dp),
                                color = colorScheme.primary,
                                strokeWidth = 3.dp,
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.root_inspector_loading),
                                color = colorScheme.onSurface.copy(alpha = 0.65f),
                                fontSize = 12.sp,
                            )
                        }
                    }
                } else {
                    val data = inspectionData
                    if (data == null) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.root_inspector_root_failed),
                                color = colorScheme.error,
                                fontSize = 13.sp,
                            )
                        }
                    } else {
                        // Hardware Metrics: CPU & RAM
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            MetricCard(
                                modifier = Modifier.weight(1f),
                                title = stringResource(R.string.root_inspector_cpu),
                                value = "${String.format(Locale.US, "%.1f", data.totalCpuPercent)}%",
                                icon = Icons.Filled.Speed,
                                accentColor = if (data.totalCpuPercent > 0.0) Color(0xFFF59E0B) else colorScheme.onSurface.copy(alpha = 0.5f),
                            )
                            MetricCard(
                                modifier = Modifier.weight(1f),
                                title = stringResource(R.string.root_inspector_ram),
                                value = "${String.format(Locale.US, "%.1f", data.ramTotalMb)} MB",
                                icon = Icons.Filled.Memory,
                                accentColor = if (data.ramTotalMb > 0) Color(0xFF6366F1) else colorScheme.onSurface.copy(alpha = 0.5f),
                            )
                        }

                        Spacer(Modifier.height(5.dp))

                        // Real-time Speed Cards: Download & Upload
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            RealtimeSpeedCard(
                                modifier = Modifier.weight(1f),
                                title = stringResource(R.string.root_inspector_speed_download),
                                speedBps = data.rxSpeedBps,
                                isDownload = true,
                            )
                            RealtimeSpeedCard(
                                modifier = Modifier.weight(1f),
                                title = stringResource(R.string.root_inspector_speed_upload),
                                speedBps = data.txSpeedBps,
                                isDownload = false,
                            )
                        }

                        Spacer(Modifier.height(5.dp))

                        DataUsageCard(
                            data = data,
                            selectedPeriod = selectedPeriod,
                            onPeriodSelect = { selectedPeriod = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenNetworkMonitor),
                        )

                        Spacer(Modifier.height(6.dp))

                        // Tab selector row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            TabButton(
                                title = stringResource(R.string.root_inspector_tab_memory),
                                icon = Icons.Filled.Memory,
                                selected = selectedTab == InspectorTab.MEMORY,
                                onClick = { selectedTab = InspectorTab.MEMORY },
                                modifier = Modifier.weight(1f),
                            )
                            TabButton(
                                title = stringResource(R.string.root_inspector_tab_actions),
                                icon = Icons.Filled.Settings,
                                selected = selectedTab == InspectorTab.ACTIONS,
                                onClick = { selectedTab = InspectorTab.ACTIONS },
                                modifier = Modifier.weight(1f),
                            )
                            TabButton(
                                title = stringResource(R.string.root_inspector_tab_network),
                                icon = Icons.Filled.NetworkCheck,
                                selected = selectedTab == InspectorTab.NETWORK,
                                onClick = { selectedTab = InspectorTab.NETWORK },
                                modifier = Modifier.weight(1f),
                            )
                            TabButton(
                                title = stringResource(R.string.root_inspector_tab_battery),
                                icon = Icons.Filled.BatteryChargingFull,
                                selected = selectedTab == InspectorTab.BATTERY,
                                onClick = { selectedTab = InspectorTab.BATTERY },
                                modifier = Modifier.weight(1f),
                            )
                            TabButton(
                                title = stringResource(R.string.root_inspector_tab_permissions),
                                icon = Icons.Filled.Security,
                                selected = selectedTab == InspectorTab.PERMISSIONS,
                                onClick = { selectedTab = InspectorTab.PERMISSIONS },
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        // Scrollable Tab Body
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colorScheme.onSurface.copy(alpha = 0.04f))
                                .border(1.dp, colorScheme.outline.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                .padding(10.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                when (selectedTab) {
                                    InspectorTab.MEMORY -> {
                                        MemoryTabContent(data)
                                        Spacer(Modifier.height(16.dp))
                                        Text(
                                            text = stringResource(R.string.root_inspector_processes_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = colorScheme.onSurface,
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        ProcessesTabContent(
                                            data = data,
                                            onKillPid = { pid ->
                                                scope.launch {
                                                    val killed = AppRootInspector.killProcess(pid)
                                                    if (killed) {
                                                        onShowFeedback(context.getString(R.string.root_inspector_toast_kill_success, pid), false)
                                                        refreshData(showIndicator = true)
                                                    } else {
                                                        onShowFeedback(context.getString(R.string.root_inspector_toast_kill_error), true)
                                                    }
                                                }
                                            },
                                        )
                                    }
                                    InspectorTab.ACTIONS -> {
                                        ActionsTabContent(
                                            app = app,
                                            onRefreshData = { refreshData(showIndicator = true) },
                                            onDismissRequest = onDismissRequest,
                                            onShowFeedback = onShowFeedback,
                                        )
                                    }
                                    InspectorTab.NETWORK -> NetworkTabContent(data)
                                    InspectorTab.BATTERY -> BatteryTabContent(data)
                                    InspectorTab.PERMISSIONS -> PermissionsTabContent(data)
                                }
                            }
                        }
                    }
                }
            }

            // In-panel Feedback Banner
            AnimatedVisibility(
                visible = feedbackMessage != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp, start = 14.dp, end = 14.dp),
            ) {
                feedbackMessage?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (feedbackIsError) colorScheme.errorContainer else colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, if (feedbackIsError) colorScheme.error else colorScheme.primary),
                        shadowElevation = 8.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (feedbackIsError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = if (feedbackIsError) colorScheme.onErrorContainer else colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = if (feedbackIsError) colorScheme.onErrorContainer else colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(text: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 5.dp, vertical = 1.5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = text,
            color = color,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.3.sp,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colorScheme.onSurface.copy(alpha = 0.05f))
            .border(1.dp, colorScheme.outline.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f, fill = false),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = title,
                    color = colorScheme.onSurface.copy(alpha = 0.7f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Spacer(Modifier.width(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = value,
                    color = colorScheme.onSurface,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        color = accentColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun RealtimeSpeedCard(
    title: String,
    speedBps: Long,
    isDownload: Boolean,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val accentColor = if (isDownload) Color(0xFF10B981) else Color(0xFF06B6D4)
    val icon = if (isDownload) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward
    val isLive = speedBps > 0L
    val formattedSpeed = if (isLive) AppRootInspector.formatSpeed(speedBps) else "0 B/s"

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colorScheme.onSurface.copy(alpha = 0.05f))
            .border(
                1.dp,
                if (isLive) accentColor.copy(alpha = 0.35f) else colorScheme.outline.copy(alpha = 0.12f),
                RoundedCornerShape(10.dp),
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f, fill = false),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = title,
                    color = colorScheme.onSurface.copy(alpha = 0.7f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                )
                if (isLive) {
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(accentColor),
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = "${if (isDownload) "↓" else "↑"} $formattedSpeed",
                color = if (isLive) accentColor else colorScheme.onSurface,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun DataUsageCard(
    data: AppInspectionData,
    selectedPeriod: DataPeriod,
    onPeriodSelect: (DataPeriod) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val (rxBytes, txBytes) = when (selectedPeriod) {
        DataPeriod.TODAY -> data.rxBytesToday to data.txBytesToday
        DataPeriod.LAST_7_DAYS -> data.rxBytes7Days to data.txBytes7Days
        DataPeriod.TOTAL -> data.rxBytes to data.txBytes
    }
    val totalBytes = rxBytes + txBytes

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colorScheme.onSurface.copy(alpha = 0.05f))
            .border(1.dp, colorScheme.outline.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DataUsage,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.root_inspector_data_usage),
                        color = colorScheme.onSurface.copy(alpha = 0.65f),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.width(4.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PeriodPill(
                        label = stringResource(R.string.root_inspector_period_today),
                        selected = selectedPeriod == DataPeriod.TODAY,
                        onClick = { onPeriodSelect(DataPeriod.TODAY) },
                    )
                    PeriodPill(
                        label = stringResource(R.string.root_inspector_period_7days),
                        selected = selectedPeriod == DataPeriod.LAST_7_DAYS,
                        onClick = { onPeriodSelect(DataPeriod.LAST_7_DAYS) },
                    )
                    PeriodPill(
                        label = stringResource(R.string.root_inspector_period_total),
                        selected = selectedPeriod == DataPeriod.TOTAL,
                        onClick = { onPeriodSelect(DataPeriod.TOTAL) },
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DataUsageMetricColumn(
                    label = stringResource(R.string.root_inspector_download),
                    value = AppRootInspector.formatBytes(rxBytes),
                    color = Color(0xFF10B981),
                )
                DataUsageMetricColumn(
                    label = stringResource(R.string.root_inspector_upload),
                    value = AppRootInspector.formatBytes(txBytes),
                    color = Color(0xFF06B6D4),
                )
                DataUsageMetricColumn(
                    label = stringResource(R.string.root_inspector_total_data),
                    value = AppRootInspector.formatBytes(totalBytes),
                    color = colorScheme.primary,
                    alignEnd = true,
                )
            }
        }
    }
}

@Composable
private fun DataUsageMetricColumn(
    label: String,
    value: String,
    color: Color,
    alignEnd: Boolean = false,
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
        Text(
            text = label,
            color = colorScheme.onSurface.copy(alpha = 0.55f),
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = value,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
private fun PeriodPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val bg = if (selected) colorScheme.primary.copy(alpha = 0.22f) else colorScheme.onSurface.copy(alpha = 0.06f)
    val textCol = if (selected) colorScheme.primary else colorScheme.onSurface.copy(alpha = 0.65f)
    val borderCol = if (selected) colorScheme.primary.copy(alpha = 0.4f) else Color.Transparent

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(bg)
            .border(1.dp, borderCol, RoundedCornerShape(5.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 5.dp, vertical = 1.5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = textCol,
            fontSize = 8.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun TabButton(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val bg = if (selected) colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent
    val contentColor = if (selected) colorScheme.primary else colorScheme.onSurface.copy(alpha = 0.6f)
    val borderCol = if (selected) colorScheme.primary.copy(alpha = 0.35f) else Color.Transparent

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, borderCol, RoundedCornerShape(8.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(vertical = 5.dp, horizontal = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = title,
                color = contentColor,
                fontSize = 8.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
    )
}

@Composable
private fun KeyValueRow(label: String, value: String) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            color = colorScheme.onSurface.copy(alpha = 0.65f),
            fontSize = 11.sp,
        )
        Text(
            text = value,
            color = colorScheme.onSurface,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun MemoryTabContent(data: AppInspectionData) {
    val colorScheme = MaterialTheme.colorScheme
    Column {
        SectionLabel(stringResource(R.string.root_inspector_mem_distribution_title))
        Spacer(Modifier.height(8.dp))

        val total = data.ramTotalMb.coerceAtLeast(0.1)
        val dalvikPct = ((data.ramDalvikMb / total) * 100).coerceIn(0.0, 100.0)
        val nativePct = ((data.ramNativeMb / total) * 100).coerceIn(0.0, 100.0)
        val graphicsPct = ((data.ramGraphicsMb / total) * 100).coerceIn(0.0, 100.0)

        MemoryBarItem(
            label = stringResource(R.string.root_inspector_mem_dalvik),
            valueMb = data.ramDalvikMb,
            percentage = dalvikPct.toFloat(),
            color = Color(0xFF3B82F6),
        )
        Spacer(Modifier.height(8.dp))
        MemoryBarItem(
            label = stringResource(R.string.root_inspector_mem_native),
            valueMb = data.ramNativeMb,
            percentage = nativePct.toFloat(),
            color = Color(0xFF10B981),
        )
        Spacer(Modifier.height(8.dp))
        MemoryBarItem(
            label = stringResource(R.string.root_inspector_mem_graphics),
            valueMb = data.ramGraphicsMb,
            percentage = graphicsPct.toFloat(),
            color = Color(0xFFF59E0B),
        )

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.12f))
        Spacer(Modifier.height(10.dp))

        KeyValueRow(
            label = stringResource(R.string.root_inspector_package_uid),
            value = if (data.uid > 0) "${data.uid} (u0_a${data.uid % 100000})" else stringResource(R.string.root_inspector_uid_unknown),
        )
        Spacer(Modifier.height(4.dp))
        KeyValueRow(
            label = stringResource(R.string.root_inspector_installed_version),
            value = "${data.versionName} (${data.versionCode})",
        )
    }
}

@Composable
private fun MemoryBarItem(
    label: String,
    valueMb: Double,
    percentage: Float,
    color: Color,
) {
    val colorScheme = MaterialTheme.colorScheme
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                color = colorScheme.onSurface.copy(alpha = 0.8f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = "${String.format(Locale.US, "%.1f", valueMb)} MB",
                color = colorScheme.onSurface,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(3.dp))
        LinearProgressIndicator(
            progress = { (percentage / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = color,
            trackColor = color.copy(alpha = 0.15f),
        )
    }
}

@Composable
private fun ProcessesTabContent(
    data: AppInspectionData,
    onKillPid: (Int) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Column {
        if (!data.topActivity.isNullOrBlank()) {
            SectionLabel(stringResource(R.string.root_inspector_fg_activity_title))
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF10B981).copy(alpha = 0.12f))
                    .border(1.dp, Color(0xFF10B981).copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    text = data.topActivity,
                    color = Color(0xFF10B981),
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        SectionLabel(stringResource(R.string.root_inspector_active_processes_title, data.processes.size))
        Spacer(Modifier.height(6.dp))

        if (data.processes.isEmpty()) {
            Text(
                text = stringResource(R.string.root_inspector_no_processes),
                color = colorScheme.onSurface.copy(alpha = 0.5f),
                fontSize = 11.sp,
            )
        } else {
            data.processes.forEach { proc ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colorScheme.onSurface.copy(alpha = 0.05f))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = proc.name,
                            color = colorScheme.onSurface,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "PID: ${proc.pid} · User: ${proc.user} · CPU: ${String.format(Locale.US, "%.1f", proc.cpuPercent)}%",
                            color = colorScheme.onSurface.copy(alpha = 0.6f),
                            fontSize = 10.sp,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colorScheme.error.copy(alpha = 0.15f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onKillPid(proc.pid) },
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.root_inspector_action_kill_pid),
                            color = colorScheme.error,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        SectionLabel(stringResource(R.string.root_inspector_bg_services_title, data.activeServices.size))
        Spacer(Modifier.height(6.dp))

        if (data.activeServices.isEmpty()) {
            Text(
                text = stringResource(R.string.root_inspector_no_services),
                color = colorScheme.onSurface.copy(alpha = 0.5f),
                fontSize = 11.sp,
            )
        } else {
            data.activeServices.forEach { serviceName ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(colorScheme.onSurface.copy(alpha = 0.05f))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = serviceName,
                        color = colorScheme.onSurface.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }
    }
}

@Composable
private fun NetworkTabContent(data: AppInspectionData) {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.root_inspector_net_usage_title),
                color = colorScheme.onSurface.copy(alpha = 0.55f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.root_inspector_action_show_more),
                color = colorScheme.primary,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable {
                        try {
                            val intent = Intent(Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS).apply {
                                setData(Uri.parse("package:${data.packageName}"))
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            try {
                                val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    setData(Uri.parse("package:${data.packageName}"))
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(fallback)
                            } catch (_: Exception) {
                                Toast.makeText(context, context.getString(R.string.root_inspector_action_unavailable), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
        Spacer(Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(colorScheme.onSurface.copy(alpha = 0.05f))
                .padding(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                NetworkUsageRow(
                    label = stringResource(R.string.root_inspector_net_today),
                    rx = data.rxBytesToday,
                    tx = data.txBytesToday,
                )
                HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.1f))
                NetworkUsageRow(
                    label = stringResource(R.string.root_inspector_net_7days),
                    rx = data.rxBytes7Days,
                    tx = data.txBytes7Days,
                )
                HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.1f))
                NetworkUsageRow(
                    label = stringResource(R.string.root_inspector_net_total),
                    rx = data.rxBytes,
                    tx = data.txBytes,
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        SectionLabel(stringResource(R.string.root_inspector_active_connections_title))
        Spacer(Modifier.height(6.dp))

        if (data.activeConnections.isEmpty()) {
            Text(
                text = stringResource(R.string.root_inspector_no_connections),
                color = colorScheme.onSurface.copy(alpha = 0.5f),
                fontSize = 11.sp,
            )
        } else {
            data.activeConnections.forEach { conn ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colorScheme.onSurface.copy(alpha = 0.05f))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFF3B82F6).copy(alpha = 0.15f))
                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                ) {
                                    Text(
                                        text = conn.protocol,
                                        color = Color(0xFF3B82F6),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = conn.remoteAddress,
                                    color = colorScheme.onSurface,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "Local: ${conn.localAddress}",
                                color = colorScheme.onSurface.copy(alpha = 0.55f),
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = conn.state,
                            color = if (conn.state == "ESTABLISHED" || conn.state == "ESTAB") Color(0xFF10B981) else colorScheme.onSurface.copy(alpha = 0.6f),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NetworkUsageRow(label: String, rx: Long, tx: Long) {
    val colorScheme = MaterialTheme.colorScheme
    Column {
        Text(
            text = label,
            color = colorScheme.onSurface.copy(alpha = 0.85f),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "↓ ${AppRootInspector.formatBytes(rx)}",
                color = Color(0xFF10B981),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = "↑ ${AppRootInspector.formatBytes(tx)}",
                color = Color(0xFF06B6D4),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = "Total: ${AppRootInspector.formatBytes(rx + tx)}",
                color = colorScheme.primary,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PermissionsTabContent(data: AppInspectionData) {
    val colorScheme = MaterialTheme.colorScheme
    Column {
        SectionLabel(stringResource(R.string.root_inspector_permissions_title, data.permissions.size))
        Spacer(Modifier.height(8.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            data.permissions.forEach { perm ->
                val bg = if (perm.isGranted) {
                    if (perm.isDangerous) Color(0xFF10B981).copy(alpha = 0.14f) else colorScheme.primary.copy(alpha = 0.12f)
                } else {
                    colorScheme.onSurface.copy(alpha = 0.05f)
                }
                val textCol = if (perm.isGranted) {
                    if (perm.isDangerous) Color(0xFF10B981) else colorScheme.primary
                } else {
                    colorScheme.onSurface.copy(alpha = 0.45f)
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(bg)
                        .border(1.dp, textCol.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (perm.isGranted) "✓" else "✕",
                            color = textCol,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = perm.label,
                            color = textCol,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BatteryTabContent(data: AppInspectionData) {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val battery = data.batteryData ?: AppBatteryInspectionData()

    Column {
        SectionLabel(stringResource(R.string.root_inspector_battery_telemetry_title))
        Spacer(Modifier.height(8.dp))

        val (impactColor, impactLabel) = when (battery.powerImpact) {
            PowerImpactLevel.VERY_HIGH -> Color(0xFFEF4444) to stringResource(R.string.root_inspector_power_impact_very_high)
            PowerImpactLevel.HIGH -> Color(0xFFF97316) to stringResource(R.string.root_inspector_power_impact_high)
            PowerImpactLevel.MEDIUM -> Color(0xFFF59E0B) to stringResource(R.string.root_inspector_power_impact_medium)
            PowerImpactLevel.LOW -> Color(0xFF10B981) to stringResource(R.string.root_inspector_power_impact_low)
            PowerImpactLevel.MINIMAL -> colorScheme.onSurface.copy(alpha = 0.6f) to stringResource(R.string.root_inspector_power_impact_minimal)
            PowerImpactLevel.UNAVAILABLE -> colorScheme.onSurface.copy(alpha = 0.45f) to stringResource(R.string.root_inspector_power_impact_unavailable)
        }
        val impactBg = if (battery.powerImpact == PowerImpactLevel.MINIMAL || battery.powerImpact == PowerImpactLevel.UNAVAILABLE) {
            colorScheme.onSurface.copy(alpha = 0.05f)
        } else {
            impactColor.copy(alpha = 0.15f)
        }
        val impactBorder = if (battery.powerImpact == PowerImpactLevel.MINIMAL || battery.powerImpact == PowerImpactLevel.UNAVAILABLE) {
            colorScheme.outline.copy(alpha = 0.15f)
        } else {
            impactColor.copy(alpha = 0.4f)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(impactBg)
                .border(1.dp, impactBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Speed,
                    contentDescription = null,
                    tint = impactColor,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = impactLabel,
                    color = impactColor,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MetricCard(
                modifier = Modifier.weight(1f),
                title = stringResource(R.string.root_inspector_battery_estimated_drain),
                value = "${String.format(Locale.US, "%.1f", battery.totalMah)} mAh",
                icon = Icons.Filled.BatteryChargingFull,
                accentColor = Color(0xFF10B981),
                subtitle = stringResource(R.string.root_inspector_battery_percent_battery, String.format(Locale.US, "%.2f", battery.percentTotalDrain)),
            )
            MetricCard(
                modifier = Modifier.weight(1f),
                title = stringResource(R.string.root_inspector_battery_bg_wakelocks),
                value = formatDurationSecLabel(battery.wakelockTimeSec),
                icon = Icons.Filled.Security,
                accentColor = if (battery.wakelockTimeSec > 60) Color(0xFFF97316) else Color(0xFF3B82F6),
                subtitle = stringResource(R.string.root_inspector_battery_alarms_count, battery.wakeupAlarmsCount),
            )
        }

        Spacer(Modifier.height(12.dp))
        SectionLabel(stringResource(R.string.root_inspector_battery_split_title))
        Spacer(Modifier.height(6.dp))

        val totalCalc = (battery.foregroundMah + battery.backgroundMah).coerceAtLeast(0.01)
        val fgPct = ((battery.foregroundMah / totalCalc) * 100.0).toFloat().coerceIn(0f, 100f)
        val bgPct = ((battery.backgroundMah / totalCalc) * 100.0).toFloat().coerceIn(0f, 100f)

        BatteryProgressItem(
            label = stringResource(R.string.root_inspector_battery_foreground),
            valueMah = battery.foregroundMah,
            percentage = fgPct,
            color = Color(0xFF10B981),
        )
        Spacer(Modifier.height(6.dp))
        BatteryProgressItem(
            label = stringResource(R.string.root_inspector_battery_background),
            valueMah = battery.backgroundMah,
            percentage = bgPct,
            color = Color(0xFFF97316),
        )

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.12f))
        Spacer(Modifier.height(10.dp))

        SectionLabel(stringResource(R.string.root_inspector_battery_hardware_title))
        Spacer(Modifier.height(8.dp))

        KeyValueRow(
            label = stringResource(R.string.root_inspector_battery_cpu),
            value = "${String.format(Locale.US, "%.1f", battery.cpuMah)} mAh",
        )
        Spacer(Modifier.height(4.dp))
        KeyValueRow(
            label = stringResource(R.string.root_inspector_battery_wakelocks),
            value = "${String.format(Locale.US, "%.1f", battery.wakelockMah)} mAh",
        )
        Spacer(Modifier.height(4.dp))
        KeyValueRow(
            label = stringResource(R.string.root_inspector_battery_mobile_radio),
            value = "${String.format(Locale.US, "%.1f", battery.mobileRadioMah)} mAh",
        )
        Spacer(Modifier.height(4.dp))
        KeyValueRow(
            label = stringResource(R.string.root_inspector_battery_wifi),
            value = "${String.format(Locale.US, "%.1f", battery.wifiMah)} mAh",
        )

        Spacer(Modifier.height(10.dp))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                    runCatching {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            this.data = Uri.parse("package:${data.packageName}")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }
                },
            color = colorScheme.primary.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.25f)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.BatteryAlert,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.root_inspector_battery_optimize_btn),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun BatteryProgressItem(
    label: String,
    valueMah: Double,
    percentage: Float,
    color: Color,
) {
    val colorScheme = MaterialTheme.colorScheme
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                color = colorScheme.onSurface.copy(alpha = 0.8f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = "${String.format(Locale.US, "%.1f", valueMah)} mAh (${String.format(Locale.US, "%.0f", percentage)}%)",
                color = colorScheme.onSurface,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
            )
        }
        Spacer(Modifier.height(3.dp))
        LinearProgressIndicator(
            progress = { (percentage / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = color,
            trackColor = colorScheme.surfaceVariant.copy(alpha = 0.5f),
        )
    }
}

private fun formatDurationSecLabel(seconds: Long): String {
    if (seconds <= 0L) return "0s"
    val h = seconds / 3600L
    val m = (seconds % 3600L) / 60L
    val s = seconds % 60L
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m ${s}s"
        else -> "${s}s"
    }
}

@Composable
private fun ActionButton(
    label: String,
    icon: ImageVector,
    backgroundColor: Color,
    textColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(backgroundColor)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(vertical = 8.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                color = textColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun ActionsTabContent(
    app: AppInfo,
    onRefreshData: () -> Unit,
    onDismissRequest: () -> Unit,
    onShowFeedback: (String, Boolean) -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.root_inspector_actions_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = colorScheme.onSurface,
        )
        Spacer(Modifier.height(2.dp))
        ActionButton(
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.root_inspector_action_launch),
            icon = Icons.Filled.PlayArrow,
            backgroundColor = colorScheme.primary.copy(alpha = 0.16f),
            textColor = colorScheme.primary,
            borderColor = colorScheme.primary.copy(alpha = 0.35f),
            onClick = {
                AppRootInspector.launchApp(context, app.packageName)
                onDismissRequest()
            },
        )
        ActionButton(
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.root_inspector_action_force_stop),
            icon = Icons.Filled.StopCircle,
            backgroundColor = colorScheme.error.copy(alpha = 0.16f),
            textColor = colorScheme.error,
            borderColor = colorScheme.error.copy(alpha = 0.35f),
            onClick = {
                scope.launch {
                    if (AppRootInspector.forceStopApp(app.packageName)) {
                        onShowFeedback(context.getString(R.string.root_inspector_toast_stopped), false)
                        onRefreshData()
                    } else {
                        onShowFeedback(context.getString(R.string.root_inspector_toast_kill_error), true)
                    }
                }
            },
        )
        ActionButton(
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.root_inspector_action_clear_cache),
            icon = Icons.Filled.CleaningServices,
            backgroundColor = colorScheme.onSurface.copy(alpha = 0.08f),
            textColor = colorScheme.onSurface.copy(alpha = 0.9f),
            borderColor = colorScheme.outline.copy(alpha = 0.2f),
            onClick = {
                scope.launch {
                    if (AppRootInspector.clearAppCache(app.packageName)) {
                        onShowFeedback(context.getString(R.string.root_inspector_toast_cache_cleared), false)
                        onRefreshData()
                    } else {
                        onShowFeedback(context.getString(R.string.root_inspector_toast_kill_error), true)
                    }
                }
            },
        )
        ActionButton(
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.root_inspector_action_app_info),
            icon = Icons.Filled.Settings,
            backgroundColor = colorScheme.onSurface.copy(alpha = 0.08f),
            textColor = colorScheme.onSurface.copy(alpha = 0.9f),
            borderColor = colorScheme.outline.copy(alpha = 0.2f),
            onClick = {
                runCatching {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${app.packageName}"),
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
                onDismissRequest()
            },
        )
        ActionButton(
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.root_inspector_action_uninstall),
            icon = Icons.Filled.Delete,
            backgroundColor = colorScheme.error.copy(alpha = 0.16f),
            textColor = colorScheme.error,
            borderColor = colorScheme.error.copy(alpha = 0.35f),
            onClick = {
                scope.launch {
                    if (AppRootInspector.uninstallApp(app.packageName)) {
                        onShowFeedback(context.getString(R.string.root_inspector_toast_stopped), false)
                        onDismissRequest()
                    } else {
                        onShowFeedback(context.getString(R.string.root_inspector_toast_kill_error), true)
                    }
                }
            },
        )
        ActionButton(
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.root_inspector_action_prevent_bg),
            icon = Icons.Filled.Block,
            backgroundColor = colorScheme.onSurface.copy(alpha = 0.08f),
            textColor = colorScheme.onSurface.copy(alpha = 0.9f),
            borderColor = colorScheme.outline.copy(alpha = 0.2f),
            onClick = {
                scope.launch {
                    if (AppRootInspector.restrictBackgroundUsage(app.packageName, context)) {
                        onShowFeedback(context.getString(R.string.root_inspector_toast_stopped), false)
                        onRefreshData()
                    } else {
                        onShowFeedback(context.getString(R.string.root_inspector_toast_kill_error), true)
                    }
                }
            },
        )
    }
}
