package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.finance.CurrencyUtils
import com.example.domain.maintenance.UnitMaintenanceHistoryEngine
import com.example.domain.maintenance.UnitMaintenanceHistoryItem
import com.example.domain.maintenance.UnitMaintenanceHistorySummary
import com.example.domain.maintenance.UnitMaintenanceOrigin
import com.example.domain.maintenance.UnitMaintenanceStatusFilter
import com.example.domain.model.MaintenancePriority
import com.example.domain.model.MaintenanceStatus
import com.example.domain.model.Property
import com.example.domain.model.RentalUnit
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnitMaintenanceHistorySummaryCard(
    unitLabel: String,
    summary: UnitMaintenanceHistorySummary,
    isTenantView: Boolean,
    isLoading: Boolean = false,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
    cardTestTag: String = "unit_maintenance_history_card",
    buttonTestTag: String = "open_unit_maintenance_history_button"
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = translucentCardSurfaceColor()),
        border = BorderStroke(1.dp, translucentCardBorder()),
        modifier = modifier
            .fillMaxWidth()
            .testTag(cardTestTag)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Unit Maintenance History",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = unitLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                StatusPill(
                    label = if (isLoading) "Syncing" else "${summary.totalCount} Logged",
                    tone = if (summary.openCount + summary.inProgressCount > 0) PillTone.INFO else PillTone.NEUTRAL
                )
            }

            if (isTenantView) {
                Surface(
                    color = StatusInfoBg,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = "Anonymized repair history",
                            tint = StatusInfo,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (summary.hasAnonymizedPriorLogs) {
                                "Includes anonymized repair logs from prior tenancies (no prior resident names)."
                            } else {
                                "Past repair logs for this unit exclude previous tenant names."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusInfo
                        )
                    }
                }
            }

            if (summary.totalCount > 0) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val activeCount = summary.openCount + summary.inProgressCount
                    if (activeCount > 0) {
                        StatusPill("$activeCount Active", PillTone.WARNING)
                    }
                    if (summary.completedCount > 0) {
                        StatusPill("${summary.completedCount} Completed", PillTone.SUCCESS)
                    }
                    if (summary.rejectedCount > 0) {
                        StatusPill("${summary.rejectedCount} Closed/Rejected", PillTone.NEUTRAL)
                    }
                }

                summary.latestEntryTitle?.let { title ->
                    val latestMeta = buildString {
                        append(title)
                        summary.latestCompletedAtEpochMs?.let { completedMs ->
                            append(" • Completed ")
                            append(CurrencyUtils.formatDate(completedMs))
                        }
                    }
                    Text(
                        text = latestMeta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                summary.latestResolutionNote?.let { note ->
                    Text(
                        text = "Resolution: $note",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else if (!isLoading) {
                Text(
                    text = "No past or active repair logs recorded for this unit yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedButton(
                onClick = onOpenHistory,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(buttonTestTag)
            ) {
                Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (summary.totalCount > 0) {
                        "View Repair Log (${summary.totalCount})"
                    } else {
                        "View Maintenance History"
                    },
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnitMaintenanceHistoryDialog(
    propertyName: String,
    unitNumber: String,
    historyState: UiState<List<UnitMaintenanceHistoryItem>>,
    isTenantView: Boolean,
    onDismiss: () -> Unit,
    onReportNewIssue: (() -> Unit)? = null
) {
    var selectedFilter by remember { mutableStateOf(UnitMaintenanceStatusFilter.ALL) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 16.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                border = BorderStroke(1.dp, translucentCardBorder()),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .heightIn(max = 760.dp)
                    .testTag("unit_maintenance_history_dialog")
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    RentFlowAtmosphereBackdrop(modifier = Modifier.fillMaxSize())
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Maintenance History",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = "$propertyName • Unit $unitNumber",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("close_unit_maintenance_history_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Close unit maintenance history"
                                )
                            }
                        }

                        if (isTenantView) {
                            Surface(
                                color = StatusInfoBg,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, StatusInfo.copy(alpha = 0.28f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .testTag("unit_history_privacy_banner")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.VerifiedUser,
                                        contentDescription = "Anonymized history",
                                        tint = StatusInfo,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Prior tenancy repair records are anonymized—previous resident names and personal attachments stay private.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StatusInfo
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }

                        val allItems = (historyState as? UiState.Success)?.data ?: emptyList()
                        val summary = remember(allItems) { UnitMaintenanceHistoryEngine.summarize(allItems) }
                        val filteredItems = remember(allItems, selectedFilter) {
                            UnitMaintenanceHistoryEngine.filterItems(allItems, selectedFilter)
                        }

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(UnitMaintenanceStatusFilter.entries, key = { it.name }) { filter ->
                                val count = when (filter) {
                                    UnitMaintenanceStatusFilter.ALL -> summary.totalCount
                                    UnitMaintenanceStatusFilter.OPEN -> summary.openCount
                                    UnitMaintenanceStatusFilter.IN_PROGRESS -> summary.inProgressCount
                                    UnitMaintenanceStatusFilter.COMPLETED -> summary.completedCount
                                    UnitMaintenanceStatusFilter.REJECTED -> summary.rejectedCount
                                }
                                FilterChip(
                                    selected = selectedFilter == filter,
                                    onClick = { selectedFilter = filter },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                                        selectedLabelColor = MaterialTheme.colorScheme.secondary
                                    ),
                                    label = { Text("${filter.label} ($count)") },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("unit_history_filter_${filter.name.lowercase()}")
                                )
                            }
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            modifier = Modifier.padding(top = 6.dp)
                        )

                        val stage = when (historyState) {
                            is UiState.Loading -> "loading"
                            is UiState.Error -> "error"
                            is UiState.Success -> "success"
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            Crossfade(
                                targetState = stage,
                                animationSpec = tween(durationMillis = 220),
                                label = "unit_history_stage",
                                modifier = Modifier.fillMaxSize()
                            ) { currentStage ->
                                when (currentStage) {
                                    "loading" -> LazyColumn(
                                        contentPadding = PaddingValues(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        item {
                                            DashboardCardListSkeleton(
                                                count = 3,
                                                variant = DashboardSkeletonVariant.OPERATIONS_CARD,
                                                testTag = "unit_maintenance_history_skeleton"
                                            )
                                        }
                                    }

                                    "error" -> Box(modifier = Modifier.padding(16.dp)) {
                                        ErrorBannerCard(
                                            (historyState as? UiState.Error)?.message
                                                ?: "Unable to load maintenance history for this unit."
                                        )
                                    }

                                    else -> AnimatedContent(
                                        targetState = selectedFilter to filteredItems,
                                        label = "unit_history_filtered_content",
                                        modifier = Modifier.fillMaxSize()
                                    ) { (activeFilter, itemsToShow) ->
                                        if (itemsToShow.isEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .verticalScroll(rememberScrollState())
                                                    .padding(16.dp)
                                            ) {
                                                if (allItems.isNotEmpty() && activeFilter != UnitMaintenanceStatusFilter.ALL) {
                                                    EmptyStateCard(
                                                        title = "No ${activeFilter.label} Repairs",
                                                        message = "There are no repair entries matching '${activeFilter.label}' for Unit $unitNumber.",
                                                        ctaLabel = "Show All Repairs",
                                                        onCtaClick = { selectedFilter = UnitMaintenanceStatusFilter.ALL },
                                                        showIllustration = false,
                                                        modifier = Modifier.testTag("unit_history_filter_empty")
                                                    )
                                                } else {
                                                    EmptyStateCard(
                                                        title = "No Repairs Logged Yet",
                                                        message = "Unit $unitNumber has no recorded repair tickets or completion logs yet.",
                                                        ctaLabel = if (onReportNewIssue != null) "Report New Issue" else null,
                                                        onCtaClick = onReportNewIssue,
                                                        art = EmptyStateArt.REPAIRS,
                                                        modifier = Modifier.testTag("unit_history_empty_state")
                                                    )
                                                }
                                            }
                                        } else {
                                            LazyColumn(
                                                contentPadding = PaddingValues(16.dp),
                                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .testTag("unit_history_list")
                                            ) {
                                                items(itemsToShow, key = { it.id }) { entry ->
                                                    UnitMaintenanceHistoryEntryCard(
                                                        item = entry,
                                                        isTenantView = isTenantView
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            if (onReportNewIssue != null) {
                                Button(
                                    onClick = onReportNewIssue,
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("unit_history_report_issue_button")
                                ) {
                                    Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Report New Issue", maxLines = 1)
                                }
                            }
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("unit_history_done_button")
                            ) {
                                Text("Close")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnitMaintenanceHistoryEntryCard(
    item: UnitMaintenanceHistoryItem,
    isTenantView: Boolean,
    modifier: Modifier = Modifier
) {
    val statusTone = when (item.status) {
        MaintenanceStatus.COMPLETED -> PillTone.SUCCESS
        MaintenanceStatus.REJECTED -> PillTone.ERROR
        MaintenanceStatus.IN_PROGRESS, MaintenanceStatus.ASSIGNED -> PillTone.INFO
        else -> PillTone.WARNING
    }
    val priorityTone = when (item.priority) {
        MaintenancePriority.URGENT -> PillTone.ERROR
        MaintenancePriority.HIGH -> PillTone.WARNING
        else -> PillTone.NEUTRAL
    }
    val originTone = when (item.origin) {
        UnitMaintenanceOrigin.CURRENT_TENANT -> PillTone.INFO
        UnitMaintenanceOrigin.PRIOR_TENANCY -> PillTone.NEUTRAL
        UnitMaintenanceOrigin.MANAGEMENT_VIEW -> PillTone.NEUTRAL
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = translucentCardSurfaceColor()),
        border = BorderStroke(1.dp, translucentCardBorder()),
        modifier = modifier
            .fillMaxWidth()
            .testTag("unit_history_item_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "${item.category.label} • ${item.submitterDisplayLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatusPill(item.status.label, statusTone)
                    StatusPill(item.priority.label, priorityTone)
                }
            }

            if (isTenantView) {
                StatusPill(
                    label = item.origin.badgeLabel,
                    tone = originTone
                )
            }

            if (item.summary.isNotBlank()) {
                Text(
                    text = item.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (item.reportedAtEpochMs > 0L) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Reported: ${CurrencyUtils.formatDate(item.reportedAtEpochMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (item.status == MaintenanceStatus.COMPLETED && item.completedAtEpochMs != null) {
                    Surface(
                        color = StatusSuccessBg,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.testTag("unit_history_completed_date_${item.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Completed date",
                                tint = StatusSuccess,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Completed: ${CurrencyUtils.formatDate(item.completedAtEpochMs)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = StatusSuccess
                            )
                        }
                    }
                } else if (item.updatedAtEpochMs > 0L) {
                    Text(
                        text = "Last Updated: ${CurrencyUtils.formatDate(item.updatedAtEpochMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!isTenantView && (!item.assignedStaffName.isNullOrBlank() || item.repairCostCents > 0L)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!item.assignedStaffName.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Engineering,
                                contentDescription = "Assigned technician",
                                tint = StatusInfo,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Technician: ${item.assignedStaffName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusInfo
                            )
                        }
                    }
                    if (item.repairCostCents > 0L) {
                        Text(
                            text = "Repair Cost: ${CurrencyUtils.formatKes(item.repairCostCents, true)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (!item.resolutionNote.isNullOrBlank()) {
                val noteBg = when (item.status) {
                    MaintenanceStatus.COMPLETED -> StatusSuccessBg
                    MaintenanceStatus.REJECTED -> StatusErrorBg
                    else -> StatusInfoBg
                }
                val noteFg = when (item.status) {
                    MaintenanceStatus.COMPLETED -> StatusSuccess
                    MaintenanceStatus.REJECTED -> StatusError
                    else -> StatusInfo
                }
                val noteHeading = when (item.status) {
                    MaintenanceStatus.COMPLETED -> "Resolution Note"
                    MaintenanceStatus.REJECTED -> "Closure Note"
                    else -> "Status Update Note"
                }
                Surface(
                    color = noteBg,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("unit_history_resolution_note_${item.id}")
                ) {
                    Text(
                        text = "$noteHeading: ${item.resolutionNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = noteFg,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PropertyUnitHistoryPickerDialog(
    property: Property,
    units: List<RentalUnit>,
    summariesByUnitId: Map<String, UnitMaintenanceHistorySummary>,
    onDismiss: () -> Unit,
    onSelectUnit: (RentalUnit) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, translucentCardBorder()),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .testTag("property_unit_history_picker_dialog")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Unit Repair Logs", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = property.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close unit picker")
                    }
                }

                if (units.isEmpty()) {
                    Text(
                        text = "No units have been added to ${property.name} yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.heightIn(max = 420.dp)
                    ) {
                        items(units, key = { it.id }) { unit ->
                            val summary = summariesByUnitId[unit.id] ?: UnitMaintenanceHistorySummary()
                            val activeCount = summary.openCount + summary.inProgressCount
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = translucentCardSurfaceColor()),
                                border = BorderStroke(1.dp, translucentCardBorder()),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectUnit(unit) }
                                    .testTag("picker_unit_history_${unit.id}")
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Unit ${unit.unitNumber}",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = "${unit.unitTypeEnum().label} • ${summary.totalCount} total • ${summary.completedCount} completed",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(
                                        label = if (activeCount > 0) "$activeCount Active" else "${summary.totalCount} Logs",
                                        tone = if (activeCount > 0) PillTone.WARNING else PillTone.NEUTRAL
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
