package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.repository.AnnotationPositionUpdate
import com.example.domain.finance.CurrencyUtils
import com.example.domain.finance.PdfPrintAndShareHelper
import com.example.domain.model.Announcement
import com.example.domain.model.AnnotationColor
import com.example.domain.model.AnnotationVisibility
import com.example.domain.model.DigitalSignature
import com.example.domain.model.DocumentAnnotation
import com.example.domain.model.DocumentOcrSource
import com.example.domain.model.DocumentType
import com.example.domain.model.Invoice
import com.example.domain.model.Lease
import com.example.domain.model.Payment
import com.example.domain.model.PaymentReceiptPdf
import com.example.domain.model.ScannedDocument
import com.example.domain.model.UserRole
import com.example.ui.media.DocumentScanProcessor
import com.example.ui.theme.MidnightInk
import com.example.ui.theme.MutedCobalt
import com.example.ui.theme.StatusError
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentVaultDialog(
    title: String,
    subtitle: String,
    documents: List<ScannedDocument>,
    canUpload: Boolean,
    canDeleteDoc: (ScannedDocument) -> Boolean,
    canToggleTenantVisibility: Boolean,
    isBusy: Boolean,
    onScanNewDocument: () -> Unit,
    onToggleTenantVisibility: (ScannedDocument, Boolean) -> Unit,
    onDeleteDocument: (ScannedDocument) -> Unit,
    onDismiss: () -> Unit,
    preferPreviewSheet: Boolean = false,
    leases: List<Lease> = emptyList(),
    paymentReceipts: List<PaymentReceiptPdf> = emptyList(),
    payments: List<Payment> = emptyList(),
    invoices: List<Invoice> = emptyList(),
    announcements: List<Announcement> = emptyList(),
    landlordFallbackSignature: DigitalSignature? = null,
    tenantFallbackSignature: DigitalSignature? = null,
    fallbackSignaturesByLeaseId: Map<String, Pair<DigitalSignature?, DigitalSignature?>> = emptyMap(),
    initialTab: DocumentVaultTab = DocumentVaultTab.LEASES,
    nowEpochMs: Long = System.currentTimeMillis(),
    annotations: List<DocumentAnnotation> = emptyList(),
    authorUid: String = "",
    authorName: String = "",
    authorRole: UserRole = UserRole.TENANT,
    onActivePreviewDocChanged: ((String?) -> Unit)? = null,
    onCreateAnnotation: ((DocumentAnnotation) -> Unit)? = null,
    onUpdateAnnotation: ((existing: DocumentAnnotation, noteText: String, color: AnnotationColor, highlightedText: String?, visibility: AnnotationVisibility, sharedParticipantUids: List<String>) -> Unit)? = null,
    onDeleteAnnotation: ((DocumentAnnotation) -> Unit)? = null,
    onBatchMoveAnnotations: ((List<AnnotationPositionUpdate>) -> Unit)? = null,
    onBatchRecolorAnnotations: ((List<DocumentAnnotation>, AnnotationColor) -> Unit)? = null,
    onBatchUpdateAnnotationVisibility: ((List<DocumentAnnotation>, AnnotationVisibility, List<String>) -> Unit)? = null,
    onBatchDeleteAnnotations: ((List<DocumentAnnotation>) -> Unit)? = null
) {
    SensitiveScreenScopeEffect()
    var filterState by remember { mutableStateOf(DocumentVaultFilterState()) }
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    var tabScopedDuringFilter by remember { mutableStateOf(false) }
    var showDateRangePicker by remember { mutableStateOf(false) }
    var activeVaultDocId by remember { mutableStateOf<String?>(null) }
    var activePreviewDoc by remember { mutableStateOf<TenantPreviewDocument?>(null) }
    var activePreviewVaultDoc by remember { mutableStateOf<ScannedDocument?>(null) }

    LaunchedEffect(activePreviewDoc?.annotationTarget?.documentId) {
        onActivePreviewDocChanged?.invoke(activePreviewDoc?.annotationTarget?.documentId)
    }
    DisposableEffect(Unit) {
        onDispose { onActivePreviewDocChanged?.invoke(null) }
    }

    val updateFilters: (DocumentVaultFilterState) -> Unit = { next ->
        val wasActive = filterState.hasActiveFilters
        filterState = next
        if (!next.hasActiveFilters || !wasActive) {
            tabScopedDuringFilter = false
        }
    }

    val allCategorized = remember(
        documents,
        leases,
        paymentReceipts,
        payments,
        invoices,
        announcements,
        landlordFallbackSignature,
        tenantFallbackSignature,
        fallbackSignaturesByLeaseId
    ) {
        buildCategorizedVaultState(
            documents = documents,
            leases = leases,
            paymentReceipts = paymentReceipts,
            payments = payments,
            invoices = invoices,
            announcements = announcements,
            landlordFallbackSignature = landlordFallbackSignature,
            tenantFallbackSignature = tenantFallbackSignature,
            fallbackSignaturesByLeaseId = fallbackSignaturesByLeaseId
        )
    }

    val filteredCategorized = remember(allCategorized, filterState, nowEpochMs) {
        buildCategorizedVaultState(
            documents = documents,
            leases = leases,
            paymentReceipts = paymentReceipts,
            payments = payments,
            invoices = invoices,
            announcements = announcements,
            landlordFallbackSignature = landlordFallbackSignature,
            tenantFallbackSignature = tenantFallbackSignature,
            fallbackSignaturesByLeaseId = fallbackSignaturesByLeaseId,
            filterState = filterState,
            nowEpochMs = nowEpochMs
        )
    }

    val isFilteringActive = filterState.hasActiveFilters
    val isUnifiedMode = isFilteringActive && !tabScopedDuringFilter
    val tabCounts = if (isFilteringActive) filteredCategorized else allCategorized
    val displayedItems = if (isUnifiedMode) {
        filteredCategorized.unifiedEntries
    } else {
        filteredCategorized.itemsFor(selectedTab)
    }

    val activeVaultDoc = remember(activeVaultDocId, documents) {
        activeVaultDocId?.let { id -> documents.firstOrNull { it.id == id } }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        BackHandler { onDismiss() }

        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize().testTag("document_vault_dialog")
        ) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "$subtitle • ${allCategorized.totalCount} item(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("doc_vault_close_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close document vault")
                            }
                        },
                        actions = {
                            if (canUpload) {
                                Button(
                                    onClick = onScanNewDocument,
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = MutedCobalt),
                                    modifier = Modifier.padding(end = 8.dp).heightIn(min = 48.dp).testTag("doc_vault_scan_button")
                                ) {
                                    Icon(Icons.Filled.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Scan")
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                    )
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier.fillMaxSize().padding(innerPadding)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            OutlinedTextField(
                                value = filterState.searchQuery,
                                onValueChange = { updateFilters(filterState.copy(searchQuery = it)) },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                trailingIcon = if (filterState.searchQuery.isNotEmpty()) {
                                    {
                                        IconButton(
                                            onClick = { updateFilters(filterState.copy(searchQuery = "")) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("doc_vault_search_clear_button")
                                        ) {
                                            Icon(
                                                Icons.Filled.Close,
                                                contentDescription = stringResource(R.string.doc_vault_clear_search)
                                            )
                                        }
                                    }
                                } else {
                                    null
                                },
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.doc_vault_search_placeholder),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("doc_vault_search_input")
                            )

                            DocumentVaultFilterChipsRow(
                                filterState = filterState,
                                onSelectDatePreset = { preset ->
                                    if (preset == VaultDateRangePreset.CUSTOM) {
                                        showDateRangePicker = true
                                    } else {
                                        updateFilters(filterState.copy(datePreset = preset))
                                    }
                                },
                                onOpenCustomDatePicker = { showDateRangePicker = true },
                                onToggleVerifiedOnly = {
                                    updateFilters(filterState.copy(verifiedOnly = !filterState.verifiedOnly))
                                },
                                onSelectSourceFilter = { source ->
                                    val nextSource = if (filterState.sourceFilter == source) {
                                        VaultSourceFilter.ALL
                                    } else {
                                        source
                                    }
                                    updateFilters(filterState.copy(sourceFilter = nextSource))
                                },
                                onResetFilters = {
                                    filterState = DocumentVaultFilterState()
                                    tabScopedDuringFilter = false
                                }
                            )
                        }
                    }

                    val tabEntries = DocumentVaultTab.entries
                    SecondaryTabRow(
                        selectedTabIndex = tabEntries.indexOf(selectedTab),
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.testTag("doc_vault_tab_row")
                    ) {
                        tabEntries.forEach { tab ->
                            val isSelected = if (isUnifiedMode) false else selectedTab == tab
                            val count = tabCounts.countFor(tab)
                            val labelRes = when (tab) {
                                DocumentVaultTab.LEASES -> R.string.doc_vault_tab_leases
                                DocumentVaultTab.RECEIPTS -> R.string.doc_vault_tab_receipts
                                DocumentVaultTab.NOTICES -> R.string.doc_vault_tab_notices
                            }
                            val tabIcon = when (tab) {
                                DocumentVaultTab.LEASES -> Icons.Filled.Description
                                DocumentVaultTab.RECEIPTS -> Icons.Filled.Receipt
                                DocumentVaultTab.NOTICES -> Icons.Filled.Campaign
                            }
                            Tab(
                                selected = isSelected,
                                onClick = {
                                    selectedTab = tab
                                    if (isFilteringActive) {
                                        tabScopedDuringFilter = true
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag(tab.testTag),
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = tabIcon,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "${stringResource(labelRes)} ($count)",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            )
                        }
                    }

                    AnimatedVisibility(visible = isFilteringActive) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("doc_vault_unified_banner")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.FilterAlt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isUnifiedMode) {
                                            stringResource(
                                                R.string.doc_vault_unified_results_count,
                                                filteredCategorized.unifiedEntries.size
                                            )
                                        } else {
                                            stringResource(
                                                R.string.doc_vault_scoped_results_count,
                                                displayedItems.size,
                                                selectedTab.label
                                            )
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("doc_vault_unified_banner_text")
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (!isUnifiedMode) {
                                        TextButton(
                                            onClick = { tabScopedDuringFilter = false },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("doc_vault_show_all_categories_button")
                                        ) {
                                            Text(
                                                text = stringResource(R.string.doc_vault_show_all_categories),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }
                                    TextButton(
                                        onClick = {
                                            filterState = DocumentVaultFilterState()
                                            tabScopedDuringFilter = false
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("doc_vault_banner_reset_button")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.doc_vault_reset_filters),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (displayedItems.isEmpty()) {
                        val emptyTitle = if (isFilteringActive) {
                            stringResource(R.string.doc_vault_empty_filtered_title)
                        } else {
                            when (selectedTab) {
                                DocumentVaultTab.LEASES -> stringResource(R.string.doc_vault_empty_leases_title)
                                DocumentVaultTab.RECEIPTS -> stringResource(R.string.doc_vault_empty_receipts_title)
                                DocumentVaultTab.NOTICES -> stringResource(R.string.doc_vault_empty_notices_title)
                            }
                        }
                        val emptyMessage = if (isFilteringActive) {
                            stringResource(R.string.doc_vault_empty_filtered_message)
                        } else {
                            when (selectedTab) {
                                DocumentVaultTab.LEASES -> stringResource(R.string.doc_vault_empty_leases_message)
                                DocumentVaultTab.RECEIPTS -> stringResource(R.string.doc_vault_empty_receipts_message)
                                DocumentVaultTab.NOTICES -> stringResource(R.string.doc_vault_empty_notices_message)
                            }
                        }
                        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                            EmptyStateCard(
                                title = emptyTitle,
                                message = emptyMessage,
                                ctaLabel = when {
                                    isFilteringActive -> stringResource(R.string.doc_vault_reset_filters)
                                    canUpload -> "Scan Document"
                                    else -> null
                                },
                                onCtaClick = when {
                                    isFilteringActive -> ({
                                        filterState = DocumentVaultFilterState()
                                        tabScopedDuringFilter = false
                                    })
                                    canUpload -> onScanNewDocument
                                    else -> null
                                },
                                showIllustration = false,
                                modifier = Modifier.testTag("doc_vault_empty_state")
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag(
                                    if (isUnifiedMode) "doc_vault_unified_list"
                                    else "doc_vault_list_${selectedTab.name.lowercase()}"
                                )
                        ) {
                            items(displayedItems, key = { it.key }) { entry ->
                                when (entry) {
                                    is DocumentVaultEntry.LeaseEntry -> VaultLeaseCard(
                                        entry = entry,
                                        showCategoryBadge = isUnifiedMode,
                                        onClick = {
                                            activePreviewVaultDoc = null
                                            activePreviewDoc = entry.toPreviewDocument()
                                        }
                                    )
                                    is DocumentVaultEntry.StoredReceiptEntry,
                                    is DocumentVaultEntry.PaymentReceiptEntry -> VaultReceiptCard(
                                        entry = entry,
                                        showCategoryBadge = isUnifiedMode,
                                        onClick = {
                                            activePreviewVaultDoc = null
                                            activePreviewDoc = entry.toPreviewDocument()
                                        }
                                    )
                                    is DocumentVaultEntry.NoticeEntry -> VaultNoticeCard(
                                        entry = entry,
                                        showCategoryBadge = isUnifiedMode,
                                        onClick = {
                                            activePreviewVaultDoc = null
                                            activePreviewDoc = entry.toPreviewDocument()
                                        }
                                    )
                                    is DocumentVaultEntry.ScannedEntry -> ScannedDocumentCard(
                                        document = entry.document,
                                        showCategoryBadge = isUnifiedMode,
                                        onClick = {
                                            if (preferPreviewSheet) {
                                                activePreviewVaultDoc = entry.document
                                                activePreviewDoc = entry.toPreviewDocument()
                                            } else {
                                                activeVaultDocId = entry.document.id
                                            }
                                        }
                                    )
                                }
                            }
                            item { Spacer(Modifier.height(12.dp)) }
                        }
                    }
                }
            }
        }
    }

    if (showDateRangePicker) {
        VaultDateRangePickerModal(
            initialStartUtcMs = filterState.customStartUtcMs,
            initialEndUtcMs = filterState.customEndUtcMs,
            onDismiss = { showDateRangePicker = false },
            onConfirmRange = { startUtcMs, endUtcMs ->
                updateFilters(
                    filterState.copy(
                        datePreset = VaultDateRangePreset.CUSTOM,
                        customStartUtcMs = startUtcMs,
                        customEndUtcMs = endUtcMs
                    )
                )
                showDateRangePicker = false
            }
        )
    }

    activePreviewDoc?.let { previewDoc ->
        val vaultDoc = activePreviewVaultDoc
        val targetDocId = previewDoc.annotationTarget?.documentId
        val scopedAnnotations by remember(annotations, targetDocId) {
            derivedStateOf {
                if (targetDocId.isNullOrBlank()) emptyList()
                else annotations.filter { it.documentId == targetDocId }
            }
        }
        TenantDocumentPreviewSheet(
            document = previewDoc,
            canDeleteVaultDoc = vaultDoc != null && canDeleteDoc(vaultDoc),
            onDeleteVaultDocument = { doc ->
                onDeleteDocument(doc)
                activePreviewDoc = null
                activePreviewVaultDoc = null
            },
            annotations = scopedAnnotations,
            authorUid = authorUid,
            authorName = authorName,
            authorRole = authorRole,
            onCreateAnnotation = onCreateAnnotation,
            onUpdateAnnotation = onUpdateAnnotation,
            onDeleteAnnotation = onDeleteAnnotation,
            onBatchMoveAnnotations = onBatchMoveAnnotations,
            onBatchRecolorAnnotations = onBatchRecolorAnnotations,
            onBatchUpdateAnnotationVisibility = onBatchUpdateAnnotationVisibility,
            onBatchDeleteAnnotations = onBatchDeleteAnnotations,
            onDismiss = {
                activePreviewDoc = null
                activePreviewVaultDoc = null
            }
        )
    }

    if (activeVaultDoc != null) {
        ScannedDocumentViewerDialog(
            document = activeVaultDoc,
            canDelete = canDeleteDoc(activeVaultDoc),
            canToggleTenantVisibility = canToggleTenantVisibility,
            isBusy = isBusy,
            onToggleTenantVisibility = { visible ->
                onToggleTenantVisibility(activeVaultDoc, visible)
            },
            onDelete = {
                onDeleteDocument(activeVaultDoc)
                activeVaultDocId = null
            },
            onOpenAnnotationPreview = if (
                onCreateAnnotation != null &&
                !activeVaultDoc.isAccountVault() &&
                activeVaultDoc.orgId.isNotBlank()
            ) {
                {
                    activePreviewVaultDoc = activeVaultDoc
                    activePreviewDoc = TenantPreviewDocument.VaultDoc(activeVaultDoc)
                    activeVaultDocId = null
                }
            } else {
                null
            },
            onDismiss = { activeVaultDocId = null }
        )
    }
}

@Composable
private fun DocumentVaultFilterChipsRow(
    filterState: DocumentVaultFilterState,
    onSelectDatePreset: (VaultDateRangePreset) -> Unit,
    onOpenCustomDatePicker: () -> Unit,
    onToggleVerifiedOnly: () -> Unit,
    onSelectSourceFilter: (VaultSourceFilter) -> Unit,
    onResetFilters: () -> Unit
) {
    val customRangeLabel = remember(filterState.customStartUtcMs, filterState.customEndUtcMs) {
        formatCustomDateRangeLabel(filterState.customStartUtcMs, filterState.customEndUtcMs)
    }

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().testTag("doc_vault_filter_chips_row")
    ) {
        item(key = VaultDateRangePreset.ALL.name) {
            FilterChip(
                selected = filterState.datePreset == VaultDateRangePreset.ALL,
                onClick = { onSelectDatePreset(VaultDateRangePreset.ALL) },
                label = { Text(stringResource(R.string.doc_vault_filter_date_all)) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(VaultDateRangePreset.ALL.testTag)
            )
        }
        item(key = VaultDateRangePreset.LAST_30_DAYS.name) {
            FilterChip(
                selected = filterState.datePreset == VaultDateRangePreset.LAST_30_DAYS,
                onClick = {
                    val next = if (filterState.datePreset == VaultDateRangePreset.LAST_30_DAYS) {
                        VaultDateRangePreset.ALL
                    } else {
                        VaultDateRangePreset.LAST_30_DAYS
                    }
                    onSelectDatePreset(next)
                },
                label = { Text(stringResource(R.string.doc_vault_filter_date_30d)) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(VaultDateRangePreset.LAST_30_DAYS.testTag)
            )
        }
        item(key = VaultDateRangePreset.LAST_3_MONTHS.name) {
            FilterChip(
                selected = filterState.datePreset == VaultDateRangePreset.LAST_3_MONTHS,
                onClick = {
                    val next = if (filterState.datePreset == VaultDateRangePreset.LAST_3_MONTHS) {
                        VaultDateRangePreset.ALL
                    } else {
                        VaultDateRangePreset.LAST_3_MONTHS
                    }
                    onSelectDatePreset(next)
                },
                label = { Text(stringResource(R.string.doc_vault_filter_date_3m)) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(VaultDateRangePreset.LAST_3_MONTHS.testTag)
            )
        }
        item(key = VaultDateRangePreset.THIS_YEAR.name) {
            FilterChip(
                selected = filterState.datePreset == VaultDateRangePreset.THIS_YEAR,
                onClick = {
                    val next = if (filterState.datePreset == VaultDateRangePreset.THIS_YEAR) {
                        VaultDateRangePreset.ALL
                    } else {
                        VaultDateRangePreset.THIS_YEAR
                    }
                    onSelectDatePreset(next)
                },
                label = { Text(stringResource(R.string.doc_vault_filter_date_year)) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(VaultDateRangePreset.THIS_YEAR.testTag)
            )
        }
        item(key = VaultDateRangePreset.CUSTOM.name) {
            val isCustom = filterState.datePreset == VaultDateRangePreset.CUSTOM
            val labelText = if (isCustom && !customRangeLabel.isNullOrBlank()) {
                customRangeLabel
            } else {
                stringResource(R.string.doc_vault_filter_date_custom)
            }
            FilterChip(
                selected = isCustom,
                onClick = onOpenCustomDatePicker,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.DateRange,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text(labelText) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(VaultDateRangePreset.CUSTOM.testTag)
            )
        }
        item(key = "verified_only") {
            FilterChip(
                selected = filterState.verifiedOnly,
                onClick = onToggleVerifiedOnly,
                leadingIcon = if (filterState.verifiedOnly) {
                    {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else {
                    null
                },
                label = { Text(stringResource(R.string.doc_vault_filter_verified)) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("doc_vault_chip_verified_only")
            )
        }
        item(key = VaultSourceFilter.OFFICIAL_RECORDS.name) {
            FilterChip(
                selected = filterState.sourceFilter == VaultSourceFilter.OFFICIAL_RECORDS,
                onClick = { onSelectSourceFilter(VaultSourceFilter.OFFICIAL_RECORDS) },
                label = { Text(stringResource(R.string.doc_vault_filter_source_official)) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(VaultSourceFilter.OFFICIAL_RECORDS.testTag)
            )
        }
        item(key = VaultSourceFilter.SCANNED_UPLOADS.name) {
            FilterChip(
                selected = filterState.sourceFilter == VaultSourceFilter.SCANNED_UPLOADS,
                onClick = { onSelectSourceFilter(VaultSourceFilter.SCANNED_UPLOADS) },
                label = { Text(stringResource(R.string.doc_vault_filter_source_scanned)) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(VaultSourceFilter.SCANNED_UPLOADS.testTag)
            )
        }
        item(key = VaultSourceFilter.ACCOUNT_VAULT.name) {
            FilterChip(
                selected = filterState.sourceFilter == VaultSourceFilter.ACCOUNT_VAULT,
                onClick = { onSelectSourceFilter(VaultSourceFilter.ACCOUNT_VAULT) },
                label = { Text(stringResource(R.string.doc_vault_filter_source_account)) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(VaultSourceFilter.ACCOUNT_VAULT.testTag)
            )
        }
        item(key = VaultSourceFilter.UNIT_VAULT.name) {
            FilterChip(
                selected = filterState.sourceFilter == VaultSourceFilter.UNIT_VAULT,
                onClick = { onSelectSourceFilter(VaultSourceFilter.UNIT_VAULT) },
                label = { Text(stringResource(R.string.doc_vault_filter_source_unit)) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(VaultSourceFilter.UNIT_VAULT.testTag)
            )
        }
        if (filterState.hasActiveFilters) {
            item(key = "reset_filters") {
                FilterChip(
                    selected = false,
                    onClick = onResetFilters,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(stringResource(R.string.doc_vault_reset_filters)) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("doc_vault_chip_reset_filters")
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VaultDateRangePickerModal(
    initialStartUtcMs: Long?,
    initialEndUtcMs: Long?,
    onDismiss: () -> Unit,
    onConfirmRange: (Long, Long) -> Unit
) {
    val dateRangePickerState = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initialStartUtcMs,
        initialSelectedEndDateMillis = initialEndUtcMs
    )
    val startMs = dateRangePickerState.selectedStartDateMillis
    val endMs = dateRangePickerState.selectedEndDateMillis ?: startMs

    DatePickerDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("doc_vault_date_range_picker_dialog"),
        confirmButton = {
            TextButton(
                onClick = {
                    if (startMs != null && endMs != null) {
                        onConfirmRange(startMs, endMs)
                    }
                },
                enabled = startMs != null,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("doc_vault_date_picker_confirm")
            ) {
                Text(stringResource(R.string.doc_vault_date_picker_apply))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("doc_vault_date_picker_cancel")
            ) {
                Text(stringResource(R.string.doc_vault_date_picker_cancel))
            }
        }
    ) {
        DateRangePicker(
            state = dateRangePickerState,
            title = {
                Text(
                    text = stringResource(R.string.doc_vault_date_picker_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                )
            },
            showModeToggle = true,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScannedDocumentCard(
    document: ScannedDocument,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showCategoryBadge: Boolean = false
) {
    val thumb = remember(document.id, document.pageImageRefs.firstOrNull()) {
        document.pageImageRefs.firstOrNull()?.let { DocumentScanProcessor.decodeDataUriToImageBitmap(it) }
    }
    val typeTone = when (document.typeEnum()) {
        DocumentType.LEASE_AGREEMENT -> PillTone.INFO
        DocumentType.PAYMENT_RECEIPT -> PillTone.SUCCESS
        DocumentType.EXPENSE_RECEIPT -> PillTone.WARNING
        DocumentType.TENANT_ID_KYC, DocumentType.OTHER -> PillTone.NEUTRAL
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag("scanned_document_card_${document.id}")
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(width = 64.dp, height = 80.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MidnightInk.copy(alpha = 0.08f))
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb,
                        contentDescription = document.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        Icons.Filled.DocumentScanner,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = document.title.ifBlank { document.typeEnum().label },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    StatusPill("${document.pageImageRefs.size}p", PillTone.NEUTRAL)
                }

                Text(
                    text = buildString {
                        if (document.isAccountVault() || document.propertyName.isBlank()) {
                            append(stringResource(R.string.doc_vault_account_storage_label))
                        } else {
                            append("${document.propertyName} • Unit ${document.unitNumber}")
                            if (!document.tenantName.isNullOrBlank()) append(" • ${document.tenantName}")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (showCategoryBadge) {
                        StatusPill(document.typeEnum().toVaultTab().singularLabel, PillTone.INFO)
                    }
                    StatusPill(document.typeEnum().label, typeTone)
                    if (document.isAccountVault()) {
                        StatusPill("Account Vault", PillTone.INFO)
                    }
                    if (!document.extractedReference.isNullOrBlank()) {
                        StatusPill("Ref ${document.extractedReference}", PillTone.INFO)
                    }
                    if (document.extractedAmountCents != null && document.extractedAmountCents > 0L) {
                        StatusPill(CurrencyUtils.formatKes(document.extractedAmountCents), PillTone.SUCCESS)
                    }
                    when (document.ocrSourceEnum()) {
                        DocumentOcrSource.ML_KIT -> StatusPill("ML Kit OCR", PillTone.INFO)
                        DocumentOcrSource.GEMINI_AI -> StatusPill("AI", PillTone.INFO)
                        DocumentOcrSource.NONE -> if (document.aiExtracted) StatusPill("AI", PillTone.INFO)
                    }
                }

                val uploadedEpoch = document.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (document.isAccountVault() || !document.tenantVisible) {
                            Icons.Filled.VisibilityOff
                        } else {
                            Icons.Filled.Visibility
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (document.isAccountVault()) {
                            "Private to your account • ${CurrencyUtils.formatDate(uploadedEpoch)}"
                        } else {
                            "${if (document.tenantVisible) "Tenant visible" else "Landlord only"} • ${CurrencyUtils.formatDate(uploadedEpoch)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScannedDocumentViewerDialog(
    document: ScannedDocument,
    canDelete: Boolean,
    canToggleTenantVisibility: Boolean,
    isBusy: Boolean,
    onToggleTenantVisibility: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onOpenAnnotationPreview: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    SensitiveScreenScopeEffect()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pageIdx by remember(document.id) { mutableIntStateOf(0) }
    var zoom by remember(document.id, pageIdx) { mutableFloatStateOf(1f) }
    var pan by remember(document.id, pageIdx) { mutableStateOf(Offset.Zero) }
    var confirmDelete by remember { mutableStateOf(false) }
    var exportNotice by remember { mutableStateOf<String?>(null) }

    val safeIdx = pageIdx.coerceIn(0, (document.pageImageRefs.size - 1).coerceAtLeast(0))
    val pageBitmap = remember(document.id, safeIdx, document.pageImageRefs.getOrNull(safeIdx)) {
        document.pageImageRefs.getOrNull(safeIdx)?.let { DocumentScanProcessor.decodeDataUriToImageBitmap(it) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        BackHandler { onDismiss() }
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize().testTag("scanned_document_viewer_dialog")
        ) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(document.title.ifBlank { document.typeEnum().label }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = buildString {
                                        if (document.isAccountVault() || document.propertyName.isBlank()) {
                                            append(stringResource(R.string.doc_vault_account_storage_label))
                                        } else {
                                            append("${document.propertyName} • Unit ${document.unitNumber}")
                                        }
                                        append(" • Page ${safeIdx + 1}/${document.pageImageRefs.size.coerceAtLeast(1)}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close document viewer")
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        DocumentScanProcessor.exportScannedDocumentPdf(context, document).fold(
                                            onSuccess = { file ->
                                                PdfPrintAndShareHelper.sharePdfFile(
                                                    context = context,
                                                    file = file,
                                                    chooserTitle = "Share Document PDF",
                                                    subject = document.title
                                                )
                                            },
                                            onFailure = { exportNotice = it.localizedMessage ?: "PDF export failed." }
                                        )
                                    }
                                },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("doc_viewer_share_pdf_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = "Share PDF")
                            }
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        DocumentScanProcessor.exportScannedDocumentPdf(context, document).fold(
                                            onSuccess = { file ->
                                                PdfPrintAndShareHelper.printPdfFile(
                                                    context = context,
                                                    file = file,
                                                    jobName = "RentFlow_${document.unitNumber}_${document.typeEnum().name}",
                                                    onUnavailableOrError = { exportNotice = it }
                                                )
                                            },
                                            onFailure = { exportNotice = it.localizedMessage ?: "PDF print failed." }
                                        )
                                    }
                                },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("doc_viewer_print_pdf_button")
                            ) {
                                Icon(Icons.Filled.Print, contentDescription = "Print PDF")
                            }
                            if (canDelete) {
                                IconButton(
                                    onClick = { confirmDelete = true },
                                    enabled = !isBusy,
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("doc_viewer_delete_button")
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete document", tint = StatusError)
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                    )
                }
            ) { innerPadding ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    if (!exportNotice.isNullOrBlank()) ErrorBannerCard(exportNotice!!)

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 280.dp, max = 430.dp)
                            .clip(MaterialTheme.shapes.large)
                            .background(MidnightInk)
                            .clipToBounds()
                            .pointerInput(document.id, safeIdx) {
                                detectTransformGestures { _, panChange, zoomChange, _ ->
                                    val newZoom = (zoom * zoomChange).coerceIn(1f, 4f)
                                    zoom = newZoom
                                    pan = if (newZoom <= 1.02f) Offset.Zero else pan + panChange
                                }
                            }
                    ) {
                        if (pageBitmap != null) {
                            Image(
                                bitmap = pageBitmap,
                                contentDescription = "${document.title} page ${safeIdx + 1}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(
                                        scaleX = zoom,
                                        scaleY = zoom,
                                        translationX = pan.x,
                                        translationY = pan.y
                                    )
                            )
                        } else {
                            Text("Unable to decode page image", color = MaterialTheme.colorScheme.onPrimary)
                        }
                    }

                    if (document.pageImageRefs.size > 1) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(document.pageImageRefs) { idx, ref ->
                                val thumb = remember(document.id, idx, ref) {
                                    DocumentScanProcessor.decodeDataUriToImageBitmap(ref)
                                }
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(
                                        width = if (idx == safeIdx) 2.5.dp else 1.dp,
                                        color = if (idx == safeIdx) MutedCobalt else MaterialTheme.colorScheme.outline
                                    ),
                                    modifier = Modifier
                                        .size(width = 56.dp, height = 72.dp)
                                        .clickable { pageIdx = idx }
                                ) {
                                    if (thumb != null) {
                                        Image(bitmap = thumb, contentDescription = "Page ${idx + 1}", contentScale = ContentScale.Crop)
                                    }
                                }
                            }
                        }
                    }

                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                StatusPill(document.typeEnum().label, PillTone.INFO)
                                if (!document.extractedReference.isNullOrBlank()) {
                                    StatusPill("Ref ${document.extractedReference}", PillTone.INFO)
                                }
                                if (document.extractedAmountCents != null && document.extractedAmountCents > 0L) {
                                    StatusPill(CurrencyUtils.formatKes(document.extractedAmountCents, true), PillTone.SUCCESS)
                                }
                                if (!document.extractedDateText.isNullOrBlank()) {
                                    StatusPill(document.extractedDateText, PillTone.NEUTRAL)
                                }
                                when (document.ocrSourceEnum()) {
                                    DocumentOcrSource.ML_KIT -> StatusPill("ML Kit OCR", PillTone.INFO)
                                    DocumentOcrSource.GEMINI_AI -> StatusPill("AI Extracted", PillTone.INFO)
                                    DocumentOcrSource.NONE -> if (document.aiExtracted) StatusPill("AI Extracted", PillTone.INFO)
                                }
                                if (document.isAccountVault()) {
                                    StatusPill("Account Vault", PillTone.INFO)
                                }
                            }
                            if (!document.extractedSummary.isNullOrBlank()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                                    Text(document.extractedSummary, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            if (!document.notes.isNullOrBlank()) {
                                Text("Notes: ${document.notes}", style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                text = "Uploaded by ${document.uploadedByName.ifBlank { "User" }} • ${DocumentScanProcessor.estimatePayloadKb(document.pageImageRefs)} KB",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (canToggleTenantVisibility && !document.isAccountVault()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Visible to Linked Tenant", style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = document.tenantVisible,
                                        onCheckedChange = onToggleTenantVisibility,
                                        enabled = !isBusy
                                    )
                                }
                            }
                            if (onOpenAnnotationPreview != null) {
                                OutlinedButton(
                                    onClick = onOpenAnnotationPreview,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("doc_viewer_annotate_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.BorderColor,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.doc_annot_annotate_preview))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete Scanned Document?") },
            text = { Text("This removes \"${document.title}\" and all ${document.pageImageRefs.size} scanned page(s) from the unit vault.") },
            confirmButton = {
                Button(
                    onClick = { confirmDelete = false; onDelete() },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}
