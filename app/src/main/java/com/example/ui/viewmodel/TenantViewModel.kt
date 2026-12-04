package com.example.ui.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiAssistantRepository
import com.example.data.ai.ScanOcrUiState
import com.example.data.repository.AnnotationPositionUpdate
import com.example.data.repository.DocumentAnnotationRepository
import com.example.data.repository.DocumentScannerRepository
import com.example.data.repository.FinanceRepository
import com.example.data.repository.HandoverRepository
import com.example.data.repository.MoveInChecklistRepository
import com.example.data.repository.OperationsRepository
import com.example.data.repository.PaymentReceiptRepository
import com.example.data.repository.PropertyRepository
import com.example.domain.finance.FinancialEngine
import com.example.domain.finance.TenantAccountSummary
import com.example.domain.finance.TenantPaymentHistorySummary
import com.example.domain.finance.TenantPaymentTrendsSummary
import com.example.domain.location.BuildingLocationResolver
import com.example.domain.location.ResolvedBuildingLocation
import com.example.domain.maintenance.UnitMaintenanceHistoryEngine
import com.example.domain.maintenance.UnitMaintenanceHistoryItem
import com.example.domain.model.Announcement
import com.example.domain.model.AnnotationColor
import com.example.domain.model.AnnotationType
import com.example.domain.model.AnnotationVisibility
import com.example.domain.model.DepositSettlement
import com.example.domain.model.DigitalSignature
import com.example.domain.model.DocumentAnnotation
import com.example.domain.model.DocumentOcrSource
import com.example.domain.model.DocumentStorageScope
import com.example.domain.model.DocumentType
import com.example.domain.model.Invoice
import com.example.domain.model.InvoiceStatus
import com.example.domain.model.Lease
import com.example.domain.model.LeaseStatus
import com.example.domain.model.MaintenanceCategory
import com.example.domain.model.MaintenancePriority
import com.example.domain.model.MaintenanceRequest
import com.example.domain.model.MoveInChecklist
import com.example.domain.model.MoveInConditionChecklist
import com.example.domain.model.Payment
import com.example.domain.model.PaymentChannelType
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PaymentReceiptPdf
import com.example.domain.model.PaymentReceiptStatus
import com.example.domain.model.PaymentVerificationSource
import com.example.domain.model.RentalUnit
import com.example.domain.model.ScanFilterMode
import com.example.domain.model.ScannedDocument
import com.example.domain.model.UnitMaintenanceLog
import com.example.domain.model.UserRole
import com.example.ui.media.MlKitDocumentScannerHelper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TenantViewModel(
    private val propertyRepo: PropertyRepository,
    private val financeRepo: FinanceRepository,
    private val opsRepo: OperationsRepository,
    private val currentUserId: String,
    private val handoverRepo: HandoverRepository? = null,
    private val conditionChecklistRepo: MoveInChecklistRepository? = null,
    private val documentRepo: DocumentScannerRepository? = null,
    private val aiRepo: AiAssistantRepository = AiAssistantRepository(),
    private val paymentReceiptRepo: PaymentReceiptRepository? = null,
    private val annotationRepo: DocumentAnnotationRepository? = null
) : ViewModel() {

    val leases: StateFlow<UiState<List<Lease>>> = propertyRepo.observeMyLeases(currentUserId)
        .asUiState("TenantVM", "Failed to load tenancy")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val invoices: StateFlow<UiState<List<Invoice>>> = financeRepo.observeMyInvoices(currentUserId)
        .map { list -> list.filter { it.statusEnum() != InvoiceStatus.DRAFT } }
        .asUiState("TenantVM", "Failed to load invoices")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val payments: StateFlow<UiState<List<Payment>>> = financeRepo.observeMyPayments(currentUserId)
        .asUiState("TenantVM", "Failed to load payments")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val paymentReceipts: StateFlow<UiState<List<PaymentReceiptPdf>>> =
        (paymentReceiptRepo?.observeMyReceipts(currentUserId) ?: flowOf(emptyList()))
            .asUiState("TenantVM", "Failed to load payment receipts")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val paymentReceiptsByInvoiceId: StateFlow<Map<String, PaymentReceiptPdf>> = paymentReceipts
        .map { state ->
            val list = (state as? UiState.Success)?.data ?: emptyList()
            list.filter { it.statusEnum() == PaymentReceiptStatus.ISSUED }
                .associateBy { it.invoiceId }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val maintenanceRequests: StateFlow<UiState<List<MaintenanceRequest>>> = opsRepo.observeMaintenanceForTenant(currentUserId)
        .asUiState("TenantVM", "Failed to load maintenance requests")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val announcements: StateFlow<UiState<List<Announcement>>> = opsRepo.observeAnnouncementsForTenant(currentUserId)
        .asUiState("TenantVM", "Failed to load announcements")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val moveInChecklists: StateFlow<UiState<List<MoveInChecklist>>> = (handoverRepo?.observeChecklistsForTenant(currentUserId) ?: flowOf(emptyList()))
        .asUiState("TenantVM", "Failed to load move-in checklists")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val conditionChecklists: StateFlow<UiState<List<MoveInConditionChecklist>>> = (conditionChecklistRepo?.observeChecklistsForTenant(currentUserId) ?: flowOf(emptyList()))
        .asUiState("TenantVM", "Failed to load room-by-room checklists")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val depositSettlements: StateFlow<UiState<List<DepositSettlement>>> = (handoverRepo?.observeSettlementsForTenant(currentUserId) ?: flowOf(emptyList()))
        .asUiState("TenantVM", "Failed to load deposit settlements")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val scannedDocuments: StateFlow<UiState<List<ScannedDocument>>> =
        if (documentRepo == null) {
            flowOf(emptyList<ScannedDocument>())
        } else {
            combine(
                documentRepo.observeDocumentsForTenant(currentUserId),
                documentRepo.observeAccountVaultDocuments(currentUserId)
            ) { unitDocs, accountDocs ->
                (accountDocs + unitDocs)
                    .distinctBy { it.id }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        }
            .asUiState("TenantVM", "Failed to load unit & account documents")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _activeAnnotatedDocumentId = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeDocumentAnnotations: StateFlow<UiState<List<DocumentAnnotation>>> =
        _activeAnnotatedDocumentId
            .flatMapLatest { docId ->
                if (docId.isNullOrBlank() || annotationRepo == null) {
                    flowOf(emptyList())
                } else {
                    annotationRepo.observeAnnotationsForDocument(docId, currentUserId)
                }
            }
            .asUiState("TenantVM", "Failed to load lease annotations")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    fun setActiveAnnotatedDocument(documentId: String?) {
        _activeAnnotatedDocumentId.value = documentId?.trim()?.takeIf { it.isNotBlank() }
    }

    val linkedLeases: StateFlow<List<Lease>> = leases
        .map { leaseState ->
            val list = (leaseState as? UiState.Success)?.data ?: emptyList()
            list.sortedBy {
                when (it.statusEnum()) {
                    LeaseStatus.ACTIVE -> 0
                    LeaseStatus.RENEWED -> 1
                    else -> 2
                }
            }.distinctBy { it.unitId }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeLease: StateFlow<Lease?> = leases
        .combine(MutableStateFlow(Unit)) { leaseState, _ ->
            val list = (leaseState as? UiState.Success)?.data ?: emptyList()
            list.firstOrNull { it.statusEnum() == LeaseStatus.ACTIVE } ?: list.firstOrNull()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeUnit: StateFlow<RentalUnit?> = activeLease
        .flatMapLatest { lease ->
            val unitId = lease?.unitId.orEmpty()
            if (unitId.isBlank()) flowOf(null) else propertyRepo.observeUnit(unitId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val linkedUnits: StateFlow<Map<String, RentalUnit>> = linkedLeases
        .flatMapLatest { leasesList ->
            val unitIds = leasesList.map { it.unitId }.filter { it.isNotBlank() }.distinct()
            if (unitIds.isEmpty()) {
                flowOf(emptyMap())
            } else {
                combine(unitIds.map { unitId -> propertyRepo.observeUnit(unitId) }) { units ->
                    units.filterNotNull().associateBy { it.id }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    private val _selectedHistoryUnitId = MutableStateFlow<String?>(null)

    fun setSelectedHistoryUnitId(unitId: String?) {
        _selectedHistoryUnitId.value = unitId?.trim()?.takeIf { it.isNotBlank() }
    }

    val historyTargetUnitId: StateFlow<String?> = combine(
        _selectedHistoryUnitId,
        activeUnit,
        activeLease
    ) { selected, unit, lease ->
        selected?.takeIf { it.isNotBlank() }
            ?: unit?.id?.takeIf { it.isNotBlank() }
            ?: lease?.unitId?.takeIf { it.isNotBlank() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val selectedUnitMaintenanceLogs: StateFlow<UiState<List<UnitMaintenanceLog>>> =
        historyTargetUnitId
            .flatMapLatest { unitId ->
                if (unitId.isNullOrBlank()) {
                    flowOf(emptyList())
                } else {
                    opsRepo.observeUnitMaintenanceLogs(unitId)
                }
            }
            .asUiState("TenantVM", "Failed to load unit repair history")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val unitMaintenanceHistory: StateFlow<UiState<List<UnitMaintenanceHistoryItem>>> = combine(
        historyTargetUnitId,
        maintenanceRequests,
        selectedUnitMaintenanceLogs
    ) { unitId, ownState, logsState ->
        if (unitId.isNullOrBlank()) {
            UiState.Success(emptyList())
        } else if (ownState is UiState.Loading && logsState is UiState.Loading) {
            UiState.Loading
        } else if (ownState is UiState.Error && logsState is UiState.Error) {
            UiState.Error(logsState.message)
        } else {
            val ownReqs = (ownState as? UiState.Success)?.data ?: emptyList()
            val logs = (logsState as? UiState.Success)?.data ?: emptyList()
            if (logsState is UiState.Error && ownReqs.none { it.unitId == unitId }) {
                UiState.Error(logsState.message)
            } else {
                UiState.Success(
                    UnitMaintenanceHistoryEngine.buildTenantUnitHistory(
                        unitId = unitId,
                        currentTenantUid = currentUserId,
                        ownRequests = ownReqs,
                        sanitizedUnitLogs = logs
                    )
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val activeBuildingLocation: StateFlow<ResolvedBuildingLocation?> = combine(activeLease, activeUnit) { lease, unit ->
        when {
            unit != null -> BuildingLocationResolver.resolve(unit)
            lease != null -> BuildingLocationResolver.resolve(
                city = "",
                neighborhood = "",
                addressLine = lease.propertyName,
                latitude = null,
                longitude = null,
                formattedAddress = "${lease.propertyName} • Unit ${lease.unitNumber}",
                locationVerified = false
            )
            else -> null
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val accountSummary: StateFlow<TenantAccountSummary> = combine(activeLease, invoices, payments) { lease, invState, payState ->
        val invs = (invState as? UiState.Success)?.data ?: emptyList()
        val pays = (payState as? UiState.Success)?.data ?: emptyList()
        FinancialEngine.computeTenantAccountSummary(lease, invs, pays)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), TenantAccountSummary())

    val paymentTrends: StateFlow<TenantPaymentTrendsSummary> = combine(invoices, payments) { invState, payState ->
        val invs = (invState as? UiState.Success)?.data ?: emptyList()
        val pays = (payState as? UiState.Success)?.data ?: emptyList()
        FinancialEngine.computeTenantPaymentTrends(invs, pays)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), TenantPaymentTrendsSummary())

    val paymentHistory: StateFlow<UiState<TenantPaymentHistorySummary>> = invoices
        .map { invState ->
            when (invState) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> UiState.Error(invState.message)
                is UiState.Success -> UiState.Success(
                    FinancialEngine.computeTenantPaymentHistory(invState.data)
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    fun clearFeedback() {
        _feedback.value = null
    }

    fun submitPayment(
        lease: Lease,
        invoiceId: String?,
        referenceCode: String,
        amountCents: Long,
        method: PaymentMethod,
        simulatedCheckout: Boolean,
        paymentMethodId: String? = null,
        paymentChannelType: PaymentChannelType? = null,
        paymentShortcode: String? = null,
        verificationSource: PaymentVerificationSource? = null,
        matchedReceiptId: String? = null,
        onPaymentCreated: (String) -> Unit = {},
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = financeRepo.submitPayment(
                lease = lease,
                invoiceId = invoiceId,
                referenceCode = referenceCode,
                amountCents = amountCents,
                method = method,
                simulatedCheckout = simulatedCheckout,
                paymentMethodId = paymentMethodId,
                paymentChannelType = paymentChannelType,
                paymentShortcode = paymentShortcode,
                verificationSource = verificationSource,
                matchedReceiptId = matchedReceiptId
            )
            _busy.value = false
            res.fold(
                onSuccess = { paymentId ->
                    _feedback.value = if (simulatedCheckout) {
                        "Simulated M-Pesa payment submitted for landlord verification"
                    } else {
                        "Payment reference submitted for verification"
                    }
                    onPaymentCreated(paymentId)
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to submit payment"
                }
            )
        }
    }

    fun submitMaintenance(
        lease: Lease,
        title: String,
        description: String,
        category: MaintenanceCategory,
        priority: MaintenancePriority,
        imageRefs: List<String>,
        onSuccess: () -> Unit
    ) {
        submitMaintenanceForUnit(
            unitId = lease.unitId,
            lease = lease,
            title = title,
            description = description,
            category = category,
            priority = priority,
            imageRefs = imageRefs,
            submitterName = lease.tenantName,
            onSuccess = onSuccess
        )
    }

    fun submitMaintenanceForUnit(
        unitId: String,
        lease: Lease?,
        title: String,
        description: String,
        category: MaintenanceCategory,
        priority: MaintenancePriority,
        imageRefs: List<String>,
        submitterName: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = opsRepo.submitMaintenanceRequestForUnit(
                unitId = unitId,
                lease = lease,
                title = title,
                description = description,
                category = category,
                priority = priority,
                imageRefs = imageRefs,
                submitterName = submitterName
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Maintenance request submitted & linked to unit"
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to submit ticket"
                }
            )
        }
    }

    fun appendMaintenanceFollowUp(
        request: MaintenanceRequest,
        appendedNote: String,
        updatedImageRefs: List<String>,
        actorName: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = opsRepo.appendTenantMaintenanceUpdate(
                request = request,
                appendedNote = appendedNote,
                updatedImageRefs = updatedImageRefs,
                actorName = actorName
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Follow-up details added to ticket"
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to update ticket"
                }
            )
        }
    }

    fun respondToMoveInChecklist(
        checklist: MoveInChecklist,
        acknowledge: Boolean,
        responseNote: String?,
        actorName: String,
        onSuccess: () -> Unit
    ) {
        val repo = handoverRepo ?: run {
            _feedback.value = "Checklist repository unavailable"
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val res = repo.respondToMoveInChecklist(
                checklist = checklist,
                acknowledge = acknowledge,
                responseNote = responseNote,
                actorName = actorName
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = if (acknowledge) {
                        "Move-in checklist signed off & locked"
                    } else {
                        "Discrepancy notes sent to your landlord"
                    }
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to submit checklist response"
                }
            )
        }
    }

    fun submitConditionChecklistReview(
        checklist: MoveInConditionChecklist,
        acknowledge: Boolean,
        tenantRemarksByItemId: Map<String, String>,
        tenantSummary: String?,
        tenantSignature: DigitalSignature? = null,
        actorName: String,
        onSuccess: () -> Unit
    ) {
        val repo = conditionChecklistRepo ?: run {
            _feedback.value = "Room-by-room checklist repository unavailable"
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val res = repo.submitTenantReview(
                checklist = checklist,
                acknowledge = acknowledge,
                tenantRemarksByItemId = tenantRemarksByItemId,
                tenantSummary = tenantSummary,
                tenantSignature = tenantSignature,
                actorName = actorName
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = if (acknowledge) {
                        "Room-by-room checklist signed off & locked"
                    } else {
                        "Discrepancy remarks sent to your landlord"
                    }
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to submit checklist review"
                }
            )
        }
    }

    fun respondToDepositSettlement(
        settlement: DepositSettlement,
        approve: Boolean,
        responseNote: String?,
        actorName: String,
        onSuccess: () -> Unit
    ) {
        val repo = handoverRepo ?: run {
            _feedback.value = "Deposit settlement repository unavailable"
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val res = repo.respondToDepositSettlement(
                settlement = settlement,
                approve = approve,
                responseNote = responseNote,
                actorName = actorName
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = if (approve) {
                        "Deposit settlement statement approved"
                    } else {
                        "Deposit review request sent to your landlord"
                    }
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to submit deposit response"
                }
            )
        }
    }

    fun respondToRenewalOffer(
        lease: Lease,
        accept: Boolean,
        responseNote: String?,
        actorName: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = propertyRepo.respondToRenewalOffer(
                lease = lease,
                accept = accept,
                responseNote = responseNote,
                actorName = actorName
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = if (accept) {
                        "Lease renewal offer accepted — updated rent and term are now active"
                    } else {
                        "Renewal offer declined — your landlord has been notified"
                    }
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to submit renewal response"
                }
            )
        }
    }

    fun submitMoveOutNotice(
        lease: Lease,
        requestedMoveOutEpochMs: Long,
        reason: String?,
        actorName: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = propertyRepo.submitMoveOutNotice(
                lease = lease,
                requestedMoveOutEpochMs = requestedMoveOutEpochMs,
                reason = reason,
                actorName = actorName
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Move-out notice submitted to your landlord"
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to submit move-out notice"
                }
            )
        }
    }

    fun withdrawMoveOutNotice(
        lease: Lease,
        actorName: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = propertyRepo.withdrawMoveOutNotice(
                lease = lease,
                actorName = actorName
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Move-out notice withdrawn"
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to withdraw move-out notice"
                }
            )
        }
    }

    private val _scanOcrState = MutableStateFlow<ScanOcrUiState>(ScanOcrUiState.Idle)
    val scanOcrState: StateFlow<ScanOcrUiState> = _scanOcrState.asStateFlow()
    private var ocrJob: Job? = null

    fun extractDocumentWithAi(bitmap: Bitmap, hintType: DocumentType? = DocumentType.PAYMENT_RECEIPT) {
        ocrJob?.cancel()
        ocrJob = viewModelScope.launch {
            _scanOcrState.value = ScanOcrUiState.Loading
            val res = aiRepo.extractDocumentFields(bitmap, hintType)
            _scanOcrState.value = res.fold(
                onSuccess = { ScanOcrUiState.Success(it.copy(source = DocumentOcrSource.GEMINI_AI)) },
                onFailure = { ScanOcrUiState.Error(it.localizedMessage ?: "Smart extraction failed.") }
            )
        }
    }

    fun extractDocumentWithMlKit(bitmaps: List<Bitmap>, hintType: DocumentType? = DocumentType.PAYMENT_RECEIPT) {
        ocrJob?.cancel()
        ocrJob = viewModelScope.launch {
            _scanOcrState.value = ScanOcrUiState.Loading
            val res = MlKitDocumentScannerHelper.recognizeTextFromBitmaps(bitmaps, hintType)
            _scanOcrState.value = res.fold(
                onSuccess = { ScanOcrUiState.Success(it.copy(source = DocumentOcrSource.ML_KIT)) },
                onFailure = { ScanOcrUiState.Error(it.localizedMessage ?: "On-device OCR failed.") }
            )
        }
    }

    fun clearDocumentOcr() {
        ocrJob?.cancel()
        _scanOcrState.value = ScanOcrUiState.Idle
    }

    fun uploadScannedDocument(
        unit: RentalUnit?,
        lease: Lease?,
        documentType: DocumentType,
        title: String,
        notes: String?,
        filterMode: ScanFilterMode,
        pageImageRefs: List<String>,
        extractedReference: String? = null,
        extractedAmountCents: Long? = null,
        extractedDateText: String? = null,
        extractedSummary: String? = null,
        aiExtracted: Boolean = false,
        ocrSource: DocumentOcrSource = if (aiExtracted) DocumentOcrSource.ML_KIT else DocumentOcrSource.NONE,
        storageScope: DocumentStorageScope = if (unit != null && lease != null && documentType in listOf(DocumentType.PAYMENT_RECEIPT, DocumentType.OTHER)) {
            DocumentStorageScope.UNIT_VAULT
        } else {
            DocumentStorageScope.ACCOUNT_VAULT
        },
        paymentId: String? = null,
        uploaderName: String,
        onSuccess: (String) -> Unit = {}
    ) {
        val repo = documentRepo ?: run {
            _feedback.value = "Document scanner repository unavailable"
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val effectiveAccountScope = storageScope == DocumentStorageScope.ACCOUNT_VAULT ||
                unit == null ||
                lease == null ||
                (documentType != DocumentType.PAYMENT_RECEIPT && documentType != DocumentType.OTHER)
            val res = if (effectiveAccountScope) {
                repo.uploadAccountScannedDocument(
                    documentType = documentType,
                    title = title,
                    notes = notes,
                    filterMode = filterMode,
                    pageImageRefs = pageImageRefs,
                    extractedReference = extractedReference,
                    extractedAmountCents = extractedAmountCents,
                    extractedDateText = extractedDateText,
                    extractedSummary = extractedSummary,
                    aiExtracted = aiExtracted,
                    ocrSource = ocrSource,
                    uploaderName = uploaderName,
                    uploaderRole = UserRole.TENANT
                )
            } else {
                repo.uploadScannedDocument(
                    unit = unit!!,
                    lease = lease,
                    documentType = documentType,
                    title = title,
                    notes = notes,
                    filterMode = filterMode,
                    pageImageRefs = pageImageRefs,
                    extractedReference = extractedReference,
                    extractedAmountCents = extractedAmountCents,
                    extractedDateText = extractedDateText,
                    extractedSummary = extractedSummary,
                    aiExtracted = aiExtracted,
                    ocrSource = ocrSource,
                    tenantVisible = true,
                    paymentId = paymentId,
                    expenseId = null,
                    uploaderName = uploaderName,
                    uploaderRole = UserRole.TENANT
                )
            }
            _busy.value = false
            res.fold(
                onSuccess = { docId ->
                    _feedback.value = if (effectiveAccountScope) {
                        "Saved to your RentFlow Account Vault"
                    } else {
                        "Receipt / document uploaded to unit vault"
                    }
                    onSuccess(docId)
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to upload scanned document"
                }
            )
        }
    }

    fun deleteScannedDocument(documentId: String, onSuccess: () -> Unit = {}) {
        val repo = documentRepo ?: return
        viewModelScope.launch {
            _busy.value = true
            val res = repo.deleteDocument(documentId)
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Scanned document removed"
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to delete document"
                }
            )
        }
    }

    fun createDocumentAnnotation(
        annotation: DocumentAnnotation,
        onSuccess: (String) -> Unit = {}
    ) {
        val repo = annotationRepo ?: run {
            _feedback.value = "Annotation storage unavailable"
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val res = repo.createAnnotation(annotation)
            _busy.value = false
            res.fold(
                onSuccess = { id ->
                    _feedback.value = if (annotation.typeEnum() == AnnotationType.HIGHLIGHT) {
                        "Highlight saved to lease"
                    } else {
                        "Sticky note pinned to lease"
                    }
                    onSuccess(id)
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to save annotation"
                }
            )
        }
    }

    fun updateDocumentAnnotation(
        existing: DocumentAnnotation,
        noteText: String,
        color: AnnotationColor,
        highlightedText: String? = existing.highlightedText,
        visibility: AnnotationVisibility? = null,
        sharedParticipantUids: List<String> = emptyList(),
        onSuccess: () -> Unit = {}
    ) {
        val repo = annotationRepo ?: return
        viewModelScope.launch {
            _busy.value = true
            val res = repo.updateAnnotation(
                existing = existing,
                noteText = noteText,
                color = color,
                highlightedText = highlightedText,
                visibility = visibility,
                sharedParticipantUids = sharedParticipantUids
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Annotation updated"
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to update annotation"
                }
            )
        }
    }

    fun deleteDocumentAnnotation(
        annotationId: String,
        onSuccess: () -> Unit = {}
    ) {
        val repo = annotationRepo ?: return
        viewModelScope.launch {
            _busy.value = true
            val res = repo.deleteAnnotation(annotationId)
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Annotation removed"
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to delete annotation"
                }
            )
        }
    }

    fun batchMoveDocumentAnnotations(
        moves: List<AnnotationPositionUpdate>,
        onSuccess: () -> Unit = {}
    ) {
        val repo = annotationRepo ?: return
        if (moves.isEmpty()) return
        viewModelScope.launch {
            _busy.value = true
            val res = repo.batchMoveAnnotations(moves)
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Moved ${moves.size} annotation(s)"
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to move selected annotations"
                }
            )
        }
    }

    fun batchRecolorDocumentAnnotations(
        annotations: List<DocumentAnnotation>,
        color: AnnotationColor,
        onSuccess: () -> Unit = {}
    ) {
        val repo = annotationRepo ?: return
        if (annotations.isEmpty()) return
        viewModelScope.launch {
            _busy.value = true
            val res = repo.batchUpdateAnnotationColor(annotations, color)
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Updated color for ${annotations.size} annotation(s)"
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to update annotation colors"
                }
            )
        }
    }

    fun batchUpdateDocumentAnnotationVisibility(
        annotations: List<DocumentAnnotation>,
        visibility: AnnotationVisibility,
        sharedParticipantUids: List<String>,
        onSuccess: () -> Unit = {}
    ) {
        val repo = annotationRepo ?: return
        if (annotations.isEmpty()) return
        viewModelScope.launch {
            _busy.value = true
            val res = repo.batchUpdateAnnotationVisibility(annotations, visibility, sharedParticipantUids)
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = if (visibility == AnnotationVisibility.SHARED) {
                        "Shared ${annotations.size} annotation(s)"
                    } else {
                        "Made ${annotations.size} annotation(s) private"
                    }
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to update annotation sharing"
                }
            )
        }
    }

    fun batchDeleteDocumentAnnotations(
        annotationIds: List<String>,
        onSuccess: () -> Unit = {}
    ) {
        val repo = annotationRepo ?: return
        if (annotationIds.isEmpty()) return
        viewModelScope.launch {
            _busy.value = true
            val res = repo.batchDeleteAnnotations(annotationIds)
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Removed ${annotationIds.size} annotation(s)"
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to delete selected annotations"
                }
            )
        }
    }
}
