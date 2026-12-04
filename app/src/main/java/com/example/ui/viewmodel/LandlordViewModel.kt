package com.example.ui.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiAssistantRepository
import com.example.data.ai.AiTaskState
import com.example.data.ai.MaintenanceTriageSuggestion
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
import com.example.domain.model.AnnotationColor
import com.example.domain.model.AnnotationVisibility
import com.example.domain.model.ChecklistItem
import com.example.domain.model.ChecklistOverviewBucket
import com.example.domain.model.ChecklistOverviewEngine
import com.example.domain.model.ChecklistOverviewSummary
import com.example.domain.model.DepositDeductionItem
import com.example.domain.model.DepositSettlement
import com.example.domain.model.DepositSettlementStatus
import com.example.domain.model.DigitalSignature
import com.example.domain.model.DocumentAnnotation
import com.example.domain.model.DocumentOcrSource
import com.example.domain.model.DocumentStorageScope
import com.example.domain.model.DocumentType
import com.example.domain.model.InspectionRoom
import com.example.domain.model.MoveInChecklist
import com.example.domain.model.MoveInConditionChecklist
import com.example.domain.model.RefundMethod
import com.example.domain.model.ScanFilterMode
import com.example.domain.model.ScannedDocument
import com.example.domain.model.UserRole
import com.example.ui.media.MlKitDocumentScannerHelper
import com.example.domain.finance.CurrencyUtils
import com.example.domain.finance.FinancialEngine
import com.example.domain.finance.LeaseAutomationEngine
import com.example.domain.finance.MonthlyCashFlowPoint
import com.example.domain.finance.PortfolioSummary
import com.example.domain.maintenance.UnitMaintenanceHistoryEngine
import com.example.domain.maintenance.UnitMaintenanceHistoryItem
import com.example.domain.maintenance.UnitMaintenanceHistorySummary
import com.example.domain.model.Announcement
import com.example.domain.model.ApplicationStatus
import com.example.domain.model.EscalationType
import com.example.domain.model.Expense
import com.example.domain.model.ExpenseCategory
import com.example.domain.model.Invoice
import com.example.domain.model.InvoiceStatus
import com.example.domain.model.Lease
import com.example.domain.model.MaintenanceRequest
import com.example.domain.model.MaintenanceStatus
import com.example.domain.model.Payment
import com.example.domain.model.PaymentChannelType
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PaymentReceiptPdf
import com.example.domain.model.PaymentReceiptStatus
import com.example.domain.model.PaymentStatus
import com.example.domain.model.Property
import com.example.domain.model.PropertyCategory
import com.example.domain.model.RecurringInvoiceSchedule
import com.example.domain.model.RecurringIssueMode
import com.example.domain.model.RecurringScheduleStatus
import com.example.domain.model.RenewalMode
import com.example.domain.model.RentalApplication
import com.example.domain.model.RentalUnit
import com.example.domain.model.UnitMaintenanceLog
import com.example.domain.model.UnitStatus
import com.example.domain.model.UnitType
import kotlinx.coroutines.CancellationException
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UnitMatrixFilterState(
    val status: UnitStatus? = null,
    val propertyId: String? = null,
    val searchQuery: String = ""
)

data class ChecklistOverviewFilterState(
    val bucket: ChecklistOverviewBucket? = null,
    val propertyId: String? = null,
    val searchQuery: String = ""
)

sealed interface AiTriageUiState {
    data object Idle : AiTriageUiState
    data object Loading : AiTriageUiState
    data class Success(val suggestion: MaintenanceTriageSuggestion) : AiTriageUiState
    data class Error(val message: String) : AiTriageUiState
}

class LandlordViewModel(
    private val propertyRepo: PropertyRepository,
    private val financeRepo: FinanceRepository,
    private val opsRepo: OperationsRepository,
    private val currentUserId: String,
    private val aiRepo: AiAssistantRepository = AiAssistantRepository(),
    private val handoverRepo: HandoverRepository? = null,
    private val conditionChecklistRepo: MoveInChecklistRepository? = null,
    private val documentRepo: DocumentScannerRepository? = null,
    private val paymentReceiptRepo: PaymentReceiptRepository? = null,
    private val annotationRepo: DocumentAnnotationRepository? = null
) : ViewModel() {

    private val _activeOrgId = MutableStateFlow<String?>(null)
    val activeOrgId: StateFlow<String?> = _activeOrgId.asStateFlow()

    fun setActiveOrgId(orgId: String?) {
        val clean = orgId?.trim()?.takeIf { it.isNotBlank() }
        if (_activeOrgId.value != clean) {
            _activeOrgId.value = clean
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val properties: StateFlow<UiState<List<Property>>> = _activeOrgId
        .flatMapLatest { orgId ->
            if (orgId.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                propertyRepo.observePropertiesForOrganization(orgId, currentUserId)
            }
        }
        .asUiState("LandlordVM", "Failed to load properties")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val units: StateFlow<UiState<List<RentalUnit>>> = _activeOrgId
        .flatMapLatest { orgId ->
            if (orgId.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                propertyRepo.observeUnitsForOrganization(orgId, currentUserId)
            }
        }
        .asUiState("LandlordVM", "Failed to load units")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _unitFilterState = MutableStateFlow(UnitMatrixFilterState())
    val unitFilterState: StateFlow<UnitMatrixFilterState> = _unitFilterState.asStateFlow()

    val filteredUnits: StateFlow<UiState<List<RentalUnit>>> = combine(units, _unitFilterState) { unitState, filter ->
        when (unitState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> unitState
            is UiState.Success -> {
                val query = filter.searchQuery.trim().lowercase()
                val filtered = unitState.data.filter { unit ->
                    val statusMatches = filter.status == null || unit.statusEnum() == filter.status
                    val propMatches = filter.propertyId.isNullOrBlank() || unit.propertyId == filter.propertyId
                    val queryMatches = query.isBlank() ||
                        unit.unitNumber.lowercase().contains(query) ||
                        unit.propertyName.lowercase().contains(query) ||
                        unit.unitTypeEnum().label.lowercase().contains(query)
                    statusMatches && propMatches && queryMatches
                }
                UiState.Success(filtered)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun setUnitStatusFilter(status: UnitStatus?) {
        _unitFilterState.update { it.copy(status = if (it.status == status) null else status) }
    }

    fun setUnitPropertyFilter(propertyId: String?) {
        _unitFilterState.update { it.copy(propertyId = if (it.propertyId == propertyId) null else propertyId) }
    }

    fun focusUnitsForProperty(propertyId: String) {
        _unitFilterState.value = UnitMatrixFilterState(propertyId = propertyId)
    }

    fun setUnitSearchQuery(query: String) {
        _unitFilterState.update { it.copy(searchQuery = query) }
    }

    fun clearUnitFilters() {
        _unitFilterState.value = UnitMatrixFilterState()
    }

    val applications: StateFlow<UiState<List<RentalApplication>>> = propertyRepo.observeApplicationsForLandlord(currentUserId)
        .asUiState("LandlordVM", "Failed to load applications")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val leases: StateFlow<UiState<List<Lease>>> = propertyRepo.observeLeasesForLandlord(currentUserId)
        .asUiState("LandlordVM", "Failed to load leases")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val invoices: StateFlow<UiState<List<Invoice>>> = financeRepo.observeInvoicesForLandlord(currentUserId)
        .asUiState("LandlordVM", "Failed to load invoices")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val recurringSchedules: StateFlow<UiState<List<RecurringInvoiceSchedule>>> =
        financeRepo.observeRecurringSchedulesForLandlord(currentUserId)
            .asUiState("LandlordVM", "Failed to load recurring schedules")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val payments: StateFlow<UiState<List<Payment>>> = financeRepo.observePaymentsForLandlord(currentUserId)
        .asUiState("LandlordVM", "Failed to load payments")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val paymentReceipts: StateFlow<UiState<List<PaymentReceiptPdf>>> =
        (paymentReceiptRepo?.observeReceiptsForLandlord(currentUserId) ?: flowOf(emptyList()))
            .asUiState("LandlordVM", "Failed to load PDF payment receipts")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val paymentReceiptsByInvoiceId: StateFlow<Map<String, PaymentReceiptPdf>> = paymentReceipts
        .map { state ->
            val list = (state as? UiState.Success)?.data ?: emptyList()
            list.filter { it.statusEnum() == PaymentReceiptStatus.ISSUED }
                .associateBy { it.invoiceId }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val expenses: StateFlow<UiState<List<Expense>>> = financeRepo.observeExpensesForLandlord(currentUserId)
        .asUiState("LandlordVM", "Failed to load expenses")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val maintenanceRequests: StateFlow<UiState<List<MaintenanceRequest>>> = opsRepo.observeMaintenanceForLandlord(currentUserId)
        .asUiState("LandlordVM", "Failed to load maintenance requests")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val unitMaintenanceSummariesByUnitId: StateFlow<Map<String, UnitMaintenanceHistorySummary>> =
        maintenanceRequests
            .map { state ->
                val list = (state as? UiState.Success)?.data ?: emptyList()
                list.filter { it.unitId.isNotBlank() }
                    .groupBy { it.unitId }
                    .mapValues { (unitId, unitReqs) ->
                        UnitMaintenanceHistoryEngine.summarize(
                            UnitMaintenanceHistoryEngine.buildLandlordUnitHistory(
                                unitId = unitId,
                                allRequests = unitReqs
                            )
                        )
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    private val _selectedHistoryUnitId = MutableStateFlow<String?>(null)
    val selectedHistoryUnitId: StateFlow<String?> = _selectedHistoryUnitId.asStateFlow()

    private val attemptedUnitLogSyncIds = mutableSetOf<String>()

    fun setSelectedHistoryUnitId(unitId: String?) {
        val clean = unitId?.trim()?.takeIf { it.isNotBlank() }
        _selectedHistoryUnitId.value = clean
        if (clean != null) {
            syncUnitMaintenanceLogsIfNeeded(clean)
        }
    }

    fun syncUnitMaintenanceLogsIfNeeded(unitId: String) {
        val clean = unitId.trim()
        if (clean.isBlank() || clean in attemptedUnitLogSyncIds) return
        val reqs = (maintenanceRequests.value as? UiState.Success)?.data
            ?.filter { it.unitId == clean }
            ?: emptyList()
        if (reqs.isEmpty()) return
        attemptedUnitLogSyncIds.add(clean)
        viewModelScope.launch {
            opsRepo.syncMissingUnitMaintenanceLogs(clean, reqs)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val selectedUnitMaintenanceLogs: StateFlow<UiState<List<UnitMaintenanceLog>>> =
        _selectedHistoryUnitId
            .flatMapLatest { unitId ->
                if (unitId.isNullOrBlank()) {
                    flowOf(emptyList())
                } else {
                    opsRepo.observeUnitMaintenanceLogs(unitId)
                }
            }
            .asUiState("LandlordVM", "Failed to load unit maintenance history")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val selectedUnitMaintenanceHistory: StateFlow<UiState<List<UnitMaintenanceHistoryItem>>> = combine(
        _selectedHistoryUnitId,
        maintenanceRequests,
        selectedUnitMaintenanceLogs
    ) { unitId, reqState, logsState ->
        if (unitId.isNullOrBlank()) {
            UiState.Success(emptyList())
        } else if (reqState is UiState.Loading && logsState is UiState.Loading) {
            UiState.Loading
        } else if (reqState is UiState.Error && logsState is UiState.Error) {
            UiState.Error(reqState.message)
        } else {
            val reqs = (reqState as? UiState.Success)?.data ?: emptyList()
            val logs = (logsState as? UiState.Success)?.data ?: emptyList()
            UiState.Success(
                UnitMaintenanceHistoryEngine.buildLandlordUnitHistory(
                    unitId = unitId,
                    allRequests = reqs,
                    unitLogs = logs
                )
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val announcements: StateFlow<UiState<List<Announcement>>> = opsRepo.observeAnnouncementsForLandlord(currentUserId)
        .asUiState("LandlordVM", "Failed to load announcements")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val moveInChecklists: StateFlow<UiState<List<MoveInChecklist>>> = (handoverRepo?.observeChecklistsForLandlord(currentUserId) ?: flowOf(emptyList()))
        .asUiState("LandlordVM", "Failed to load move-in checklists")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val conditionChecklists: StateFlow<UiState<List<MoveInConditionChecklist>>> = (conditionChecklistRepo?.observeChecklistsForLandlord(currentUserId) ?: flowOf(emptyList()))
        .asUiState("LandlordVM", "Failed to load room-by-room move-in checklists")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val depositSettlements: StateFlow<UiState<List<DepositSettlement>>> = (handoverRepo?.observeSettlementsForLandlord(currentUserId) ?: flowOf(emptyList()))
        .asUiState("LandlordVM", "Failed to load deposit settlements")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val scannedDocuments: StateFlow<UiState<List<ScannedDocument>>> =
        if (documentRepo == null) {
            flowOf(emptyList<ScannedDocument>())
        } else {
            combine(
                _activeOrgId.flatMapLatest { orgId ->
                    if (orgId.isNullOrBlank()) flowOf(emptyList())
                    else documentRepo.observeDocumentsForOrganization(orgId, currentUserId)
                },
                documentRepo.observeAccountVaultDocuments(currentUserId)
            ) { orgDocs, accountDocs ->
                (accountDocs + orgDocs)
                    .distinctBy { it.id }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        }
            .asUiState("LandlordVM", "Failed to load scanned documents")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _checklistOverviewFilter = MutableStateFlow(ChecklistOverviewFilterState())
    val checklistOverviewFilter: StateFlow<ChecklistOverviewFilterState> = _checklistOverviewFilter.asStateFlow()

    val checklistOverviewState: StateFlow<UiState<ChecklistOverviewSummary>> = combine(
        leases,
        conditionChecklists
    ) { leasesUi, checklistsUi ->
        when {
            leasesUi is UiState.Loading || checklistsUi is UiState.Loading -> UiState.Loading
            leasesUi is UiState.Error -> UiState.Error(leasesUi.message)
            checklistsUi is UiState.Error -> UiState.Error(checklistsUi.message)
            leasesUi is UiState.Success && checklistsUi is UiState.Success -> {
                UiState.Success(
                    ChecklistOverviewEngine.buildSummary(
                        leases = leasesUi.data,
                        checklists = checklistsUi.data
                    )
                )
            }
            else -> UiState.Loading
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun setChecklistBucketFilter(bucket: ChecklistOverviewBucket?) {
        _checklistOverviewFilter.update { current ->
            current.copy(bucket = if (current.bucket == bucket) null else bucket)
        }
    }

    fun setChecklistPropertyFilter(propertyId: String?) {
        _checklistOverviewFilter.update { current ->
            current.copy(propertyId = if (current.propertyId == propertyId) null else propertyId)
        }
    }

    fun setChecklistSearchQuery(query: String) {
        _checklistOverviewFilter.update { it.copy(searchQuery = query) }
    }

    fun clearChecklistFilters() {
        _checklistOverviewFilter.value = ChecklistOverviewFilterState()
    }

    val portfolioSummary: StateFlow<PortfolioSummary> = combine(
        listOf(properties, units, leases, invoices, payments, expenses, maintenanceRequests)
    ) { states ->
        @Suppress("UNCHECKED_CAST")
        val props = (states[0] as? UiState.Success<List<Property>>)?.data ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val unitList = (states[1] as? UiState.Success<List<RentalUnit>>)?.data ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val leaseList = (states[2] as? UiState.Success<List<Lease>>)?.data ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val invList = (states[3] as? UiState.Success<List<Invoice>>)?.data ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val payList = (states[4] as? UiState.Success<List<Payment>>)?.data ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val expList = (states[5] as? UiState.Success<List<Expense>>)?.data ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val maintList = (states[6] as? UiState.Success<List<MaintenanceRequest>>)?.data ?: emptyList()
        FinancialEngine.computePortfolioSummary(props, unitList, leaseList, invList, payList, expList, maintList)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PortfolioSummary())

    val cashFlowPoints: StateFlow<List<MonthlyCashFlowPoint>> = combine(payments, expenses) { payState, expState ->
        val pays = (payState as? UiState.Success)?.data ?: emptyList()
        val exps = (expState as? UiState.Success)?.data ?: emptyList()
        FinancialEngine.computeMonthlyCashFlow(pays, exps)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    fun clearFeedback() {
        _feedback.value = null
    }

    fun createProperty(
        orgId: String = _activeOrgId.value.orEmpty(),
        name: String,
        category: PropertyCategory,
        city: String,
        county: String = "",
        neighborhood: String = "",
        addressLine: String = "",
        description: String = "",
        waterMeterNumber: String? = null,
        electricityMeterNumber: String? = null,
        notes: String? = null,
        imageRefs: List<String> = emptyList(),
        mpesaPaybill: String? = null,
        mpesaTill: String? = null,
        mpesaAccountPrefix: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        formattedAddress: String? = null,
        placeId: String? = null,
        locationVerified: Boolean = false,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val targetOrgId = orgId.trim().ifBlank { _activeOrgId.value.orEmpty() }
            if (targetOrgId.isBlank()) {
                _feedback.value = "Create or select an organization before adding a property"
                return@launch
            }
            _busy.value = true
            val res = propertyRepo.createProperty(
                orgId = targetOrgId,
                name = name,
                category = category,
                city = city,
                county = county,
                neighborhood = neighborhood,
                addressLine = addressLine,
                description = description,
                waterMeterNumber = waterMeterNumber,
                electricityMeterNumber = electricityMeterNumber,
                notes = notes,
                imageRefs = imageRefs,
                mpesaPaybill = mpesaPaybill,
                mpesaTill = mpesaTill,
                mpesaAccountPrefix = mpesaAccountPrefix,
                latitude = latitude,
                longitude = longitude,
                formattedAddress = formattedAddress,
                placeId = placeId,
                locationVerified = locationVerified
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Property '${name.trim()}' registered"
                    onSuccess()
                },
                onFailure = { _feedback.value = it.localizedMessage ?: "Failed to create property" }
            )
        }
    }

    fun updateProperty(
        property: Property,
        name: String,
        category: PropertyCategory,
        city: String,
        county: String,
        neighborhood: String,
        addressLine: String,
        description: String,
        waterMeterNumber: String?,
        electricityMeterNumber: String?,
        notes: String?,
        imageRefs: List<String>,
        mpesaPaybill: String? = property.mpesaPaybill,
        mpesaTill: String? = property.mpesaTill,
        mpesaAccountPrefix: String? = property.mpesaAccountPrefix,
        latitude: Double? = property.latitude,
        longitude: Double? = property.longitude,
        formattedAddress: String? = property.formattedAddress,
        placeId: String? = property.placeId,
        locationVerified: Boolean = property.locationVerified,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = propertyRepo.updateProperty(
                propertyId = property.id,
                name = name,
                category = category,
                city = city,
                county = county,
                neighborhood = neighborhood,
                addressLine = addressLine,
                description = description,
                waterMeterNumber = waterMeterNumber,
                electricityMeterNumber = electricityMeterNumber,
                notes = notes,
                imageRefs = imageRefs,
                archived = property.archived,
                mpesaPaybill = mpesaPaybill,
                mpesaTill = mpesaTill,
                mpesaAccountPrefix = mpesaAccountPrefix,
                latitude = latitude,
                longitude = longitude,
                formattedAddress = formattedAddress,
                placeId = placeId,
                locationVerified = locationVerified
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Property '${name.trim()}' updated"
                    onSuccess()
                },
                onFailure = { _feedback.value = it.localizedMessage ?: "Failed to update property" }
            )
        }
    }

    fun toggleArchiveProperty(property: Property) {
        viewModelScope.launch {
            _busy.value = true
            val res = propertyRepo.updateProperty(
                propertyId = property.id,
                name = property.name,
                category = property.categoryEnum(),
                city = property.city,
                county = property.county,
                neighborhood = property.neighborhood,
                addressLine = property.addressLine,
                description = property.description,
                waterMeterNumber = property.waterMeterNumber,
                electricityMeterNumber = property.electricityMeterNumber,
                notes = property.notes,
                imageRefs = property.imageRefs,
                archived = !property.archived,
                mpesaPaybill = property.mpesaPaybill,
                mpesaTill = property.mpesaTill,
                mpesaAccountPrefix = property.mpesaAccountPrefix,
                latitude = property.latitude,
                longitude = property.longitude,
                formattedAddress = property.formattedAddress,
                placeId = property.placeId,
                locationVerified = property.locationVerified
            )
            _busy.value = false
            _feedback.value = res.fold(
                onSuccess = { if (!property.archived) "Property archived" else "Property restored" },
                onFailure = { it.localizedMessage ?: "Update failed" }
            )
        }
    }

    fun deleteProperty(propertyId: String) {
        viewModelScope.launch {
            _busy.value = true
            val res = propertyRepo.deleteProperty(propertyId)
            _busy.value = false
            _feedback.value = res.fold(
                onSuccess = { "Property deleted" },
                onFailure = { it.localizedMessage ?: "Failed to delete property" }
            )
        }
    }

    fun assignManager(property: Property, managerUid: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            val res = propertyRepo.assignManagerToProperty(property, managerUid)
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Property manager assigned"
                    onSuccess()
                },
                onFailure = { _feedback.value = it.localizedMessage ?: "Failed to assign manager" }
            )
        }
    }

    fun createUnit(
        property: Property,
        unitNumber: String,
        unitType: UnitType,
        rentCents: Long,
        depositCents: Long,
        status: UnitStatus,
        amenities: List<String>,
        description: String,
        imageRefs: List<String>,
        published: Boolean,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = propertyRepo.createUnit(
                property, unitNumber, unitType, rentCents, depositCents, status, amenities, description, imageRefs, published
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Unit $unitNumber added"
                    onSuccess()
                },
                onFailure = { _feedback.value = it.localizedMessage ?: "Failed to add unit" }
            )
        }
    }

    fun updateUnitStatus(unit: RentalUnit, status: UnitStatus, published: Boolean) {
        viewModelScope.launch {
            _busy.value = true
            val res = propertyRepo.updateUnitStatusAndPublish(unit, status, published)
            _busy.value = false
            _feedback.value = res.fold(
                onSuccess = { "Unit ${unit.unitNumber} updated" },
                onFailure = { it.localizedMessage ?: "Unit update failed" }
            )
        }
    }

    fun updateUnit(
        unit: RentalUnit,
        unitNumber: String,
        unitType: UnitType,
        rentCents: Long,
        depositCents: Long,
        status: UnitStatus,
        amenities: List<String>,
        description: String,
        imageRefs: List<String>,
        published: Boolean,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = propertyRepo.updateUnit(
                unit = unit,
                unitNumber = unitNumber,
                unitType = unitType,
                rentCents = rentCents,
                depositCents = depositCents,
                status = status,
                amenities = amenities,
                description = description,
                imageRefs = imageRefs,
                published = published
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Unit ${unitNumber.trim()} saved"
                    onSuccess()
                },
                onFailure = { _feedback.value = it.localizedMessage ?: "Failed to update unit" }
            )
        }
    }

    fun deleteUnit(unit: RentalUnit) {
        viewModelScope.launch {
            _busy.value = true
            val res = propertyRepo.deleteUnit(unit)
            _busy.value = false
            _feedback.value = res.fold(
                onSuccess = { "Unit ${unit.unitNumber} deleted" },
                onFailure = { it.localizedMessage ?: "Failed to delete unit" }
            )
        }
    }

    fun reviewApplication(application: RentalApplication, newStatus: ApplicationStatus, notes: String?) {
        viewModelScope.launch {
            _busy.value = true
            val res = propertyRepo.reviewApplication(application, newStatus, notes)
            _busy.value = false
            _feedback.value = res.fold(
                onSuccess = { "Application marked ${newStatus.label}" },
                onFailure = { it.localizedMessage ?: "Failed to review application" }
            )
        }
    }

    fun createLease(
        unit: RentalUnit,
        tenantUid: String,
        tenantName: String,
        tenantPhone: String,
        rentCents: Long,
        depositCents: Long,
        startDateEpochMs: Long,
        endDateEpochMs: Long,
        dueDayOfMonth: Long,
        termsSummary: String,
        actorName: String,
        renewalMode: RenewalMode = RenewalMode.OFFER,
        renewalLeadDays: Long = 30L,
        renewalDurationMonths: Long = 12L,
        escalationType: EscalationType = EscalationType.NONE,
        escalationPercent: Double = 0.0,
        escalationFixedCents: Long = 0L,
        gracePeriodDays: Long = 5L,
        lateFeePercent: Double = 5.0,
        lateFeeEnabled: Boolean = true,
        noticePeriodDays: Long = 30L,
        autoBillingEnabled: Boolean = true,
        billingLeadDays: Long = 5L,
        tenantIdVerified: Boolean = false,
        landlordIdVerified: Boolean = false,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = propertyRepo.createLease(
                unit = unit,
                tenantUid = tenantUid,
                tenantName = tenantName,
                tenantPhone = tenantPhone,
                rentCents = rentCents,
                depositCents = depositCents,
                startDateEpochMs = startDateEpochMs,
                endDateEpochMs = endDateEpochMs,
                dueDayOfMonth = dueDayOfMonth,
                termsSummary = termsSummary,
                actorName = actorName,
                renewalMode = renewalMode,
                renewalLeadDays = renewalLeadDays,
                renewalDurationMonths = renewalDurationMonths,
                escalationType = escalationType,
                escalationPercent = escalationPercent,
                escalationFixedCents = escalationFixedCents,
                gracePeriodDays = gracePeriodDays,
                lateFeePercent = lateFeePercent,
                lateFeeEnabled = lateFeeEnabled,
                noticePeriodDays = noticePeriodDays,
                autoBillingEnabled = autoBillingEnabled,
                billingLeadDays = billingLeadDays,
                tenantIdVerified = tenantIdVerified,
                landlordIdVerified = landlordIdVerified
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Lease created for $tenantName"
                    onSuccess()
                },
                onFailure = { _feedback.value = it.localizedMessage ?: "Failed to create lease" }
            )
        }
    }

    fun renewLease(lease: Lease, newEndEpochMs: Long, newRentCents: Long, actorName: String) {
        viewModelScope.launch {
            _busy.value = true
            val res = propertyRepo.renewLease(lease, newEndEpochMs, newRentCents, actorName)
            _busy.value = false
            _feedback.value = res.fold(
                onSuccess = { "Lease renewed" },
                onFailure = { it.localizedMessage ?: "Renewal failed" }
            )
        }
    }

    fun updateLeaseAutomationPolicy(
        lease: Lease,
        renewalMode: RenewalMode,
        renewalLeadDays: Long,
        renewalDurationMonths: Long,
        escalationType: EscalationType,
        escalationPercent: Double,
        escalationFixedCents: Long,
        gracePeriodDays: Long,
        lateFeePercent: Double,
        lateFeeEnabled: Boolean,
        noticePeriodDays: Long = lease.noticePeriodDays,
        autoBillingEnabled: Boolean = lease.autoBillingEnabled,
        billingLeadDays: Long = lease.billingLeadDays,
        actorName: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = propertyRepo.updateLeaseAutomationPolicy(
                lease = lease,
                renewalMode = renewalMode,
                renewalLeadDays = renewalLeadDays,
                renewalDurationMonths = renewalDurationMonths,
                escalationType = escalationType,
                escalationPercent = escalationPercent,
                escalationFixedCents = escalationFixedCents,
                gracePeriodDays = gracePeriodDays,
                lateFeePercent = lateFeePercent,
                lateFeeEnabled = lateFeeEnabled,
                noticePeriodDays = noticePeriodDays,
                autoBillingEnabled = autoBillingEnabled,
                billingLeadDays = billingLeadDays,
                actorName = actorName
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Automation policy saved for Unit ${lease.unitNumber}"
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to update automation policy"
                }
            )
        }
    }

    fun reviewMoveOutNotice(
        lease: Lease,
        acknowledge: Boolean,
        responseNote: String?,
        actorName: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = propertyRepo.reviewMoveOutNotice(
                lease = lease,
                acknowledge = acknowledge,
                responseNote = responseNote,
                actorName = actorName
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = if (acknowledge) {
                        "Move-out notice acknowledged for Unit ${lease.unitNumber}"
                    } else {
                        "Revision note sent to ${lease.tenantName}"
                    }
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to review move-out notice"
                }
            )
        }
    }

    fun runLeaseRenewalSweep(
        actorName: String,
        onComplete: (PropertyRepository.LeaseRenewalSweepSummary) -> Unit = {}
    ) {
        viewModelScope.launch {
            val leaseList = (leases.value as? UiState.Success)?.data ?: emptyList()
            _busy.value = true
            val res = propertyRepo.runLeaseRenewalSweep(leaseList, actorName)
            _busy.value = false
            res.fold(
                onSuccess = { summary ->
                    _feedback.value = when {
                        summary.totalProcessedCount == 0 && summary.skippedOwnerOnlyCount > 0 ->
                            "Skipped ${summary.skippedOwnerOnlyCount} lease(s) with rent increases (requires Owner)"
                        summary.totalProcessedCount == 0 ->
                            "No leases are due for renewal or offer dispatch right now"
                        else -> {
                            val parts = buildList {
                                if (summary.autoRenewedCount > 0) add("${summary.autoRenewedCount} auto-renewed")
                                if (summary.offersSentCount > 0) add("${summary.offersSentCount} offer(s) sent")
                                if (summary.skippedOwnerOnlyCount > 0) add("${summary.skippedOwnerOnlyCount} owner-only skipped")
                            }
                            "Renewal sweep complete: ${parts.joinToString(", ")}"
                        }
                    }
                    onComplete(summary)
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Renewal sweep failed"
                }
            )
        }
    }

    fun terminateLease(lease: Lease, reason: String, actorName: String) {
        viewModelScope.launch {
            _busy.value = true
            val res = propertyRepo.terminateLease(lease, reason, actorName)
            _busy.value = false
            _feedback.value = res.fold(
                onSuccess = { "Lease terminated & unit released" },
                onFailure = { it.localizedMessage ?: "Termination failed" }
            )
        }
    }

    fun saveMoveInChecklist(
        lease: Lease,
        existingChecklist: MoveInChecklist?,
        inspectionDateEpochMs: Long,
        waterMeterReading: String?,
        electricityMeterReading: String?,
        keysHandedOverCount: Long,
        items: List<ChecklistItem>,
        imageRefs: List<String>,
        landlordNotes: String?,
        submitForTenantSignOff: Boolean,
        actorName: String,
        onSuccess: () -> Unit
    ) {
        val repo = handoverRepo ?: run {
            _feedback.value = "Checklist repository unavailable"
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val res = repo.saveMoveInChecklist(
                lease = lease,
                existingChecklist = existingChecklist,
                inspectionDateEpochMs = inspectionDateEpochMs,
                waterMeterReading = waterMeterReading,
                electricityMeterReading = electricityMeterReading,
                keysHandedOverCount = keysHandedOverCount,
                items = items,
                imageRefs = imageRefs,
                landlordNotes = landlordNotes,
                submitForTenantSignOff = submitForTenantSignOff,
                actorName = actorName
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = if (submitForTenantSignOff) {
                        "Move-in checklist sent to ${lease.tenantName} for sign-off"
                    } else {
                        "Move-in checklist draft saved"
                    }
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to save move-in checklist"
                }
            )
        }
    }

    fun saveMoveInConditionChecklist(
        lease: Lease,
        existingChecklist: MoveInConditionChecklist?,
        inspectionDateEpochMs: Long,
        waterMeterReading: String?,
        electricityMeterReading: String?,
        keysHandedOverCount: Long,
        rooms: List<InspectionRoom>,
        landlordSummary: String?,
        landlordSignature: DigitalSignature? = null,
        submitForTenantSignOff: Boolean,
        actorName: String,
        onSuccess: () -> Unit
    ) {
        val repo = conditionChecklistRepo ?: run {
            _feedback.value = "Room-by-room checklist repository unavailable"
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val res = repo.saveChecklist(
                lease = lease,
                existingChecklist = existingChecklist,
                inspectionDateEpochMs = inspectionDateEpochMs,
                waterMeterReading = waterMeterReading,
                electricityMeterReading = electricityMeterReading,
                keysHandedOverCount = keysHandedOverCount,
                rooms = rooms,
                landlordSummary = landlordSummary,
                landlordSignature = landlordSignature,
                submitForTenantSignOff = submitForTenantSignOff,
                actorName = actorName
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = if (submitForTenantSignOff) {
                        "Room-by-room checklist sent to ${lease.tenantName} for sign-off"
                    } else {
                        "Room-by-room checklist draft saved"
                    }
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to save room-by-room checklist"
                }
            )
        }
    }

    fun deleteDraftMoveInConditionChecklist(
        checklist: MoveInConditionChecklist,
        actorName: String,
        onSuccess: () -> Unit
    ) {
        val repo = conditionChecklistRepo ?: run {
            _feedback.value = "Room-by-room checklist repository unavailable"
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val res = repo.deleteDraftChecklist(checklist, actorName)
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Draft move-in checklist deleted"
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to delete draft checklist"
                }
            )
        }
    }

    fun saveDepositSettlement(
        lease: Lease,
        existingSettlement: DepositSettlement?,
        depositHeldCents: Long,
        arrearsIncludedCents: Long,
        creditAppliedCents: Long,
        deductions: List<DepositDeductionItem>,
        moveOutDateEpochMs: Long,
        waterMeterFinal: String?,
        electricityMeterFinal: String?,
        keysReturnedCount: Long,
        imageRefs: List<String>,
        landlordNotes: String?,
        targetStatus: DepositSettlementStatus,
        refundMethod: RefundMethod,
        refundReferenceCode: String?,
        actorName: String,
        onSuccess: () -> Unit
    ) {
        val repo = handoverRepo ?: run {
            _feedback.value = "Deposit settlement repository unavailable"
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val res = repo.saveDepositSettlement(
                lease = lease,
                existingSettlement = existingSettlement,
                depositHeldCents = depositHeldCents,
                arrearsIncludedCents = arrearsIncludedCents,
                creditAppliedCents = creditAppliedCents,
                deductions = deductions,
                moveOutDateEpochMs = moveOutDateEpochMs,
                waterMeterFinal = waterMeterFinal,
                electricityMeterFinal = electricityMeterFinal,
                keysReturnedCount = keysReturnedCount,
                imageRefs = imageRefs,
                landlordNotes = landlordNotes,
                targetStatus = targetStatus,
                refundMethod = refundMethod,
                refundReferenceCode = refundReferenceCode,
                actorName = actorName
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = when (targetStatus) {
                        DepositSettlementStatus.DRAFT -> "Deposit settlement draft saved"
                        DepositSettlementStatus.ISSUED -> "Deposit settlement issued to ${lease.tenantName}"
                        DepositSettlementStatus.SETTLED -> "Deposit settlement finalized"
                        else -> "Deposit settlement updated"
                    }
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to save deposit settlement"
                }
            )
        }
    }

    fun generateMonthlyInvoices(
        billingPeriod: String,
        extraChargesCents: Long,
        extraChargesNote: String?,
        actorName: String,
        issueAsDraft: Boolean = false
    ) {
        viewModelScope.launch {
            val leaseList = (leases.value as? UiState.Success)?.data ?: emptyList()
            val invList = (invoices.value as? UiState.Success)?.data ?: emptyList()
            val scheduleList = (recurringSchedules.value as? UiState.Success)?.data ?: emptyList()
            _busy.value = true
            val res = financeRepo.generateMonthlyInvoices(
                leases = leaseList,
                existingInvoices = invList,
                billingPeriod = billingPeriod,
                extraChargesCents = extraChargesCents,
                extraChargesNote = extraChargesNote,
                actorName = actorName,
                schedules = scheduleList,
                issueAsDraft = issueAsDraft
            )
            _busy.value = false
            _feedback.value = res.fold(
                onSuccess = { count ->
                    when {
                        count == 0 -> "All active leases already invoiced for $billingPeriod"
                        issueAsDraft -> "Staged $count draft invoice(s) for $billingPeriod"
                        else -> "Generated $count invoice(s) for $billingPeriod"
                    }
                },
                onFailure = { it.localizedMessage ?: "Failed to generate invoices" }
            )
        }
    }

    fun runAutoBillingSweep(
        actorName: String,
        onComplete: (FinanceRepository.AutoBillingSweepSummary) -> Unit = {}
    ) {
        viewModelScope.launch {
            val leaseList = (leases.value as? UiState.Success)?.data ?: emptyList()
            val invList = (invoices.value as? UiState.Success)?.data ?: emptyList()
            val scheduleList = (recurringSchedules.value as? UiState.Success)?.data ?: emptyList()
            _busy.value = true
            val res = financeRepo.runAutoBillingSweep(
                leases = leaseList,
                existingInvoices = invList,
                actorName = actorName,
                schedules = scheduleList
            )
            _busy.value = false
            res.fold(
                onSuccess = { summary ->
                    _feedback.value = if (summary.generatedCount == 0) {
                        "No leases are inside their automated billing window right now"
                    } else {
                        val proratedNote = if (summary.proratedCount > 0) " (${summary.proratedCount} prorated)" else ""
                        val draftNote = if (summary.draftCount > 0) " • ${summary.draftCount} staged as draft" else ""
                        "Auto-billed ${summary.generatedCount} invoice(s)$proratedNote$draftNote totaling ${CurrencyUtils.formatKes(summary.totalBilledCents, true)}"
                    }
                    onComplete(summary)
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Auto-billing sweep failed"
                }
            )
        }
    }

    fun saveRecurringSchedule(
        lease: Lease,
        existingSchedule: RecurringInvoiceSchedule?,
        amountCents: Long,
        recurringExtraCents: Long,
        recurringExtraNote: String?,
        billingDayOfMonth: Long,
        leadDays: Long,
        scheduleStatus: RecurringScheduleStatus,
        issueMode: RecurringIssueMode,
        actorName: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = financeRepo.upsertRecurringSchedule(
                lease = lease,
                existingSchedule = existingSchedule,
                amountCents = amountCents,
                recurringExtraCents = recurringExtraCents,
                recurringExtraNote = recurringExtraNote,
                billingDayOfMonth = billingDayOfMonth,
                leadDays = leadDays,
                scheduleStatus = scheduleStatus,
                issueMode = issueMode,
                actorName = actorName
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Recurring schedule updated for Unit ${lease.unitNumber}"
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to save recurring schedule"
                }
            )
        }
    }

    fun issueDraftInvoice(
        invoice: Invoice,
        lease: Lease,
        extraChargesCents: Long,
        extraChargesNote: String?,
        actorName: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = financeRepo.issueDraftInvoice(
                invoice = invoice,
                lease = lease,
                extraChargesCents = extraChargesCents,
                extraChargesNote = extraChargesNote,
                actorName = actorName
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Issued ${invoice.invoiceNumber} to ${invoice.tenantName}"
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to issue draft invoice"
                }
            )
        }
    }

    fun cancelDraftInvoice(
        invoice: Invoice,
        reason: String?,
        actorName: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = financeRepo.cancelDraftInvoice(
                invoice = invoice,
                reason = reason,
                actorName = actorName
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Cancelled draft ${invoice.invoiceNumber}"
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to cancel draft invoice"
                }
            )
        }
    }

    fun sendBatchRentReminders(actorName: String) {
        viewModelScope.launch {
            val invList = (invoices.value as? UiState.Success)?.data ?: emptyList()
            _busy.value = true
            val res = financeRepo.sendRentDueAndOverdueReminders(
                invoices = invList,
                actorName = actorName,
                respectCooldown = true
            )
            _busy.value = false
            _feedback.value = res.fold(
                onSuccess = { count ->
                    if (count == 0) "No new due or overdue reminders eligible right now"
                    else "Dispatched $count rent due/overdue reminder(s) to tenants"
                },
                onFailure = { it.localizedMessage ?: "Failed to dispatch reminders" }
            )
        }
    }

    fun runLateFeeAssessmentSweep(
        actorName: String,
        onComplete: (FinanceRepository.LateFeeSweepSummary) -> Unit = {}
    ) {
        viewModelScope.launch {
            val invList = (invoices.value as? UiState.Success)?.data ?: emptyList()
            val leaseList = (leases.value as? UiState.Success)?.data ?: emptyList()
            _busy.value = true
            val res = financeRepo.runLateFeeAssessmentSweep(
                invoices = invList,
                leases = leaseList,
                actorName = actorName
            )
            _busy.value = false
            res.fold(
                onSuccess = { summary ->
                    _feedback.value = if (summary.assessedCount == 0) {
                        "No overdue invoices past grace period require late fees right now"
                    } else {
                        "Assessed late fees on ${summary.assessedCount} invoice(s) totaling ${CurrencyUtils.formatKes(summary.totalFeeCents, true)}"
                    }
                    onComplete(summary)
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Late fee assessment failed"
                }
            )
        }
    }

    fun waiveInvoiceLateFee(
        invoice: Invoice,
        reason: String,
        actorName: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = financeRepo.waiveInvoiceLateFee(
                invoice = invoice,
                reason = reason,
                actorName = actorName
            )
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Late fee waived on ${invoice.invoiceNumber}"
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to waive late fee"
                }
            )
        }
    }

    private val attemptedReceiptBackfillIds = mutableSetOf<String>()

    fun backfillMissingPaidReceipts(actorName: String) {
        val repo = paymentReceiptRepo ?: return
        val invList = (invoices.value as? UiState.Success)?.data ?: return
        val payList = (payments.value as? UiState.Success)?.data ?: emptyList()
        val receiptsState = paymentReceipts.value
        if (receiptsState !is UiState.Success) return
        val issuedByInvoice = receiptsState.data
            .filter { it.statusEnum() == PaymentReceiptStatus.ISSUED }
            .associateBy { it.invoiceId }
        val missingPaid = invList.filter { inv ->
            inv.statusEnum() == InvoiceStatus.PAID &&
                inv.id.isNotBlank() &&
                inv.id !in issuedByInvoice &&
                inv.id !in attemptedReceiptBackfillIds &&
                currentUserId in inv.authorizedUids
        }
        if (missingPaid.isEmpty()) return
        missingPaid.forEach { attemptedReceiptBackfillIds.add(it.id) }
        viewModelScope.launch {
            for (inv in missingPaid.take(10)) {
                val matchedPayment = findPaymentForInvoice(inv, payList)
                repo.generateAndStoreReceiptForPaidInvoice(
                    invoice = inv,
                    payment = matchedPayment,
                    receiptNumberOverride = matchedPayment?.receiptNumber,
                    actorName = actorName,
                    nowMs = inv.paidAtEpochMs ?: System.currentTimeMillis()
                )
            }
        }
    }

    fun ensurePdfReceiptForPaidInvoice(
        invoice: Invoice,
        actorName: String,
        onReady: (PaymentReceiptPdf) -> Unit = {}
    ) {
        val repo = paymentReceiptRepo ?: run {
            _feedback.value = "PDF receipt service unavailable"
            return
        }
        val existing = paymentReceiptsByInvoiceId.value[invoice.id]
        if (existing != null) {
            onReady(existing)
            return
        }
        val payList = (payments.value as? UiState.Success)?.data ?: emptyList()
        val matchedPayment = findPaymentForInvoice(invoice, payList)
        viewModelScope.launch {
            _busy.value = true
            val res = repo.generateAndStoreReceiptForPaidInvoice(
                invoice = invoice,
                payment = matchedPayment,
                receiptNumberOverride = matchedPayment?.receiptNumber,
                actorName = actorName,
                nowMs = invoice.paidAtEpochMs ?: System.currentTimeMillis()
            )
            _busy.value = false
            res.fold(
                onSuccess = { receipt ->
                    _feedback.value = "PDF receipt ${receipt.receiptNumber} saved to Firestore"
                    onReady(receipt)
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to generate PDF receipt"
                }
            )
        }
    }

    private fun findPaymentForInvoice(invoice: Invoice, payList: List<Payment>): Payment? {
        return payList.firstOrNull { pay ->
            pay.statusEnum() == PaymentStatus.VERIFIED &&
                (pay.invoiceId == invoice.id ||
                    (pay.leaseId == invoice.leaseId &&
                        pay.allocationsSummary?.contains(invoice.invoiceNumber, ignoreCase = true) == true))
        } ?: payList.firstOrNull { pay ->
            pay.statusEnum() == PaymentStatus.VERIFIED && pay.leaseId == invoice.leaseId
        }
    }

    fun recordLandlordPayment(
        lease: Lease,
        referenceCode: String,
        amountCents: Long,
        method: PaymentMethod,
        verifyImmediately: Boolean,
        actorName: String,
        paymentMethodId: String? = null,
        paymentChannelType: PaymentChannelType? = null,
        paymentShortcode: String? = null,
        onPaymentCreated: (String) -> Unit = {},
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _busy.value = true
            val subRes = financeRepo.submitPayment(
                lease = lease,
                invoiceId = null,
                referenceCode = referenceCode,
                amountCents = amountCents,
                method = method,
                simulatedCheckout = false,
                paymentMethodId = paymentMethodId,
                paymentChannelType = paymentChannelType,
                paymentShortcode = paymentShortcode
            )
            if (subRes.isSuccess && verifyImmediately) {
                val payId = subRes.getOrThrow()
                val invList = ((invoices.value as? UiState.Success)?.data ?: emptyList()).filter { it.leaseId == lease.id }
                val tempPay = Payment(
                    id = payId,
                    referenceCode = referenceCode.trim().uppercase(),
                    leaseId = lease.id,
                    orgId = lease.orgId,
                    propertyId = lease.propertyId,
                    propertyName = lease.propertyName,
                    unitId = lease.unitId,
                    unitNumber = lease.unitNumber,
                    ownerUid = lease.ownerUid,
                    managerUids = lease.managerUids,
                    authorizedUids = lease.authorizedUids,
                    tenantUid = lease.tenantUid,
                    tenantName = lease.tenantName,
                    amountCents = amountCents,
                    method = method.name,
                    paymentMethodId = paymentMethodId,
                    paymentChannelType = paymentChannelType?.name,
                    paymentShortcode = paymentShortcode,
                    simulatedCheckout = false,
                    paymentDateEpochMs = System.currentTimeMillis(),
                    status = com.example.domain.model.PaymentStatus.PENDING_VERIFICATION.name,
                    recordedByUid = currentUserId
                )
                val verRes = financeRepo.verifyAndAllocatePayment(tempPay, lease, invList, "Recorded by management", actorName)
                _busy.value = false
                verRes.fold(
                    onSuccess = { receipt ->
                        _feedback.value = "Payment recorded & verified ($receipt)"
                        onPaymentCreated(payId)
                        onSuccess()
                    },
                    onFailure = { _feedback.value = it.localizedMessage ?: "Recorded, pending verification" }
                )
            } else {
                _busy.value = false
                subRes.fold(
                    onSuccess = { payId ->
                        _feedback.value = "Payment recorded"
                        onPaymentCreated(payId)
                        onSuccess()
                    },
                    onFailure = { _feedback.value = it.localizedMessage ?: "Failed to record payment" }
                )
            }
        }
    }

    fun verifyPayment(payment: Payment, notes: String, actorName: String) {
        viewModelScope.launch {
            val leaseList = (leases.value as? UiState.Success)?.data ?: emptyList()
            val invList = (invoices.value as? UiState.Success)?.data ?: emptyList()
            val lease = leaseList.firstOrNull { it.id == payment.leaseId }
            if (lease == null) {
                _feedback.value = "Matching lease not found"
                return@launch
            }
            _busy.value = true
            val res = financeRepo.verifyAndAllocatePayment(
                payment, lease, invList.filter { it.leaseId == lease.id }, notes, actorName
            )
            _busy.value = false
            _feedback.value = res.fold(
                onSuccess = { rcp -> "Verified • Receipt $rcp issued" },
                onFailure = { it.localizedMessage ?: "Verification failed" }
            )
        }
    }

    fun rejectPayment(payment: Payment, reason: String, actorName: String) {
        viewModelScope.launch {
            _busy.value = true
            val res = financeRepo.rejectPayment(payment, reason, actorName)
            _busy.value = false
            _feedback.value = res.fold(
                onSuccess = { "Payment marked rejected" },
                onFailure = { it.localizedMessage ?: "Rejection failed" }
            )
        }
    }

    fun reversePayment(payment: Payment, reason: String, actorName: String) {
        viewModelScope.launch {
            val leaseList = (leases.value as? UiState.Success)?.data ?: emptyList()
            val invList = (invoices.value as? UiState.Success)?.data ?: emptyList()
            val lease = leaseList.firstOrNull { it.id == payment.leaseId }
            if (lease == null) {
                _feedback.value = "Matching lease not found"
                return@launch
            }
            _busy.value = true
            val res = financeRepo.reverseVerifiedPayment(
                payment, lease, invList.filter { it.leaseId == lease.id }, reason, actorName
            )
            _busy.value = false
            _feedback.value = res.fold(
                onSuccess = { "Payment reversed & ledger restored" },
                onFailure = { it.localizedMessage ?: "Reversal failed" }
            )
        }
    }

    fun recordExpense(
        property: Property,
        category: ExpenseCategory,
        title: String,
        description: String,
        amountCents: Long,
        documentRef: String?,
        actorName: String,
        onExpenseCreated: (String) -> Unit = {},
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = financeRepo.recordExpense(
                property, category, title, description, amountCents, System.currentTimeMillis(), documentRef, actorName
            )
            _busy.value = false
            res.fold(
                onSuccess = { expenseId ->
                    _feedback.value = "Expense logged"
                    onExpenseCreated(expenseId)
                    onSuccess()
                },
                onFailure = { _feedback.value = it.localizedMessage ?: "Failed to record expense" }
            )
        }
    }

    fun submitMaintenanceForUnit(
        unitId: String,
        lease: Lease?,
        title: String,
        description: String,
        category: com.example.domain.model.MaintenanceCategory,
        priority: com.example.domain.model.MaintenancePriority,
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
                    _feedback.value = "Maintenance request logged for unit"
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to submit maintenance ticket"
                }
            )
        }
    }

    fun updateMaintenance(
        request: MaintenanceRequest,
        newStatus: MaintenanceStatus,
        repairCostCents: Long,
        note: String,
        assignedStaffUid: String?,
        assignedStaffName: String?,
        recordAsExpense: Boolean
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = opsRepo.updateMaintenanceProgress(
                request, newStatus, repairCostCents, note, assignedStaffUid, assignedStaffName, recordAsExpense
            )
            _busy.value = false
            _feedback.value = res.fold(
                onSuccess = { "Maintenance ticket updated" },
                onFailure = { it.localizedMessage ?: "Update failed" }
            )
        }
    }

    fun publishAnnouncement(property: Property, title: String, body: String, authorName: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val leaseList = (leases.value as? UiState.Success)?.data ?: emptyList()
            val targetTenants = leaseList.filter { it.propertyId == property.id }.map { it.tenantUid }
            _busy.value = true
            val res = opsRepo.publishAnnouncement(property, targetTenants, title, body, authorName)
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Announcement sent to ${targetTenants.size} tenant(s)"
                    onSuccess()
                },
                onFailure = { _feedback.value = it.localizedMessage ?: "Failed to publish announcement" }
            )
        }
    }

    // --- Firebase AI Logic Smart Portfolio Insights & Assisted Drafting ---

    private val _aiInsightsState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val aiInsightsState: StateFlow<AiTaskState> = _aiInsightsState.asStateFlow()
    private var insightsJob: Job? = null

    private val _aiUnitDraftState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val aiUnitDraftState: StateFlow<AiTaskState> = _aiUnitDraftState.asStateFlow()
    private var unitDraftJob: Job? = null

    private val _aiAnnouncementDraftState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val aiAnnouncementDraftState: StateFlow<AiTaskState> = _aiAnnouncementDraftState.asStateFlow()
    private var announcementDraftJob: Job? = null

    private val _aiTriageState = MutableStateFlow<AiTriageUiState>(AiTriageUiState.Idle)
    val aiTriageState: StateFlow<AiTriageUiState> = _aiTriageState.asStateFlow()
    private var triageJob: Job? = null

    fun generatePortfolioInsights() {
        insightsJob?.cancel()
        insightsJob = viewModelScope.launch {
            val sum = portfolioSummary.value
            val props = (properties.value as? UiState.Success)?.data ?: emptyList()
            val unitList = (units.value as? UiState.Success)?.data ?: emptyList()
            aiRepo.streamPortfolioInsights(sum, props, unitList, sum.overdueInvoices).collect { state ->
                _aiInsightsState.value = state
            }
        }
    }

    fun clearAiInsights() {
        insightsJob?.cancel()
        _aiInsightsState.value = AiTaskState.Idle
    }

    fun draftUnitDescriptionWithAi(
        propertyName: String,
        city: String,
        neighborhood: String,
        unitNumber: String,
        unitTypeLabel: String,
        rentCents: Long,
        depositCents: Long,
        amenities: List<String>
    ) {
        unitDraftJob?.cancel()
        unitDraftJob = viewModelScope.launch {
            aiRepo.streamUnitListingDraft(
                propertyName = propertyName,
                city = city,
                neighborhood = neighborhood,
                unitNumber = unitNumber,
                unitTypeLabel = unitTypeLabel,
                rentCents = rentCents,
                depositCents = depositCents,
                amenities = amenities
            ).collect { state ->
                _aiUnitDraftState.value = state
            }
        }
    }

    fun clearUnitDraft() {
        unitDraftJob?.cancel()
        _aiUnitDraftState.value = AiTaskState.Idle
    }

    fun draftAnnouncementWithAi(
        propertyName: String,
        topic: String,
        extraContext: String
    ) {
        announcementDraftJob?.cancel()
        announcementDraftJob = viewModelScope.launch {
            aiRepo.streamAnnouncementDraft(
                propertyName = propertyName,
                topic = topic,
                extraContext = extraContext
            ).collect { state ->
                _aiAnnouncementDraftState.value = state
            }
        }
    }

    fun clearAnnouncementDraft() {
        announcementDraftJob?.cancel()
        _aiAnnouncementDraftState.value = AiTaskState.Idle
    }

    fun triageMaintenanceWithAi(request: MaintenanceRequest) {
        triageJob?.cancel()
        triageJob = viewModelScope.launch {
            _aiTriageState.value = AiTriageUiState.Loading
            try {
                val res = aiRepo.triageMaintenanceRequest(
                    propertyName = request.propertyName,
                    unitNumber = request.unitNumber,
                    title = request.title,
                    description = request.description,
                    currentCategory = request.categoryEnum(),
                    currentPriority = request.priorityEnum()
                )
                _aiTriageState.value = res.fold(
                    onSuccess = { AiTriageUiState.Success(it) },
                    onFailure = { AiTriageUiState.Error(it.localizedMessage ?: "AI triage failed.") }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiTriageState.value = AiTriageUiState.Error(e.localizedMessage ?: "AI triage failed.")
            }
        }
    }

    fun clearAiTriage() {
        triageJob?.cancel()
        _aiTriageState.value = AiTriageUiState.Idle
    }

    // --- Integrated Document Scanner & OCR ---

    private val _scanOcrState = MutableStateFlow<ScanOcrUiState>(ScanOcrUiState.Idle)
    val scanOcrState: StateFlow<ScanOcrUiState> = _scanOcrState.asStateFlow()
    private var ocrJob: Job? = null

    fun extractDocumentWithAi(bitmap: Bitmap, hintType: DocumentType? = null) {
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

    fun extractDocumentWithMlKit(bitmaps: List<Bitmap>, hintType: DocumentType? = null) {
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
        lease: Lease? = null,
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
        ocrSource: DocumentOcrSource = if (aiExtracted) DocumentOcrSource.GEMINI_AI else DocumentOcrSource.NONE,
        storageScope: DocumentStorageScope = if (unit != null) DocumentStorageScope.UNIT_VAULT else DocumentStorageScope.ACCOUNT_VAULT,
        tenantVisible: Boolean = true,
        paymentId: String? = null,
        expenseId: String? = null,
        uploaderName: String,
        uploaderRole: UserRole,
        onSuccess: (String) -> Unit = {}
    ) {
        val repo = documentRepo ?: run {
            _feedback.value = "Document scanner repository unavailable"
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val effectiveAccountScope = storageScope == DocumentStorageScope.ACCOUNT_VAULT || unit == null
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
                    uploaderRole = uploaderRole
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
                    tenantVisible = tenantVisible,
                    paymentId = paymentId,
                    expenseId = expenseId,
                    uploaderName = uploaderName,
                    uploaderRole = uploaderRole
                )
            }
            _busy.value = false
            res.fold(
                onSuccess = { docId ->
                    _feedback.value = if (effectiveAccountScope) {
                        "Document saved to your Account Vault"
                    } else {
                        "Document uploaded to unit vault"
                    }
                    onSuccess(docId)
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to upload scanned document"
                }
            )
        }
    }

    fun updateScannedDocumentMetadata(
        document: ScannedDocument,
        title: String,
        notes: String?,
        tenantVisible: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        val repo = documentRepo ?: return
        viewModelScope.launch {
            _busy.value = true
            val res = repo.updateDocumentMetadata(document, title, notes, tenantVisible)
            _busy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = "Document details updated"
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to update document"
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

    // --- Shared & Private Document Annotations ---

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
            .asUiState("LandlordVM", "Failed to load document annotations")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    fun setActiveAnnotatedDocument(documentId: String?) {
        _activeAnnotatedDocumentId.value = documentId?.trim()?.takeIf { it.isNotBlank() }
    }

    fun createDocumentAnnotation(
        annotation: DocumentAnnotation,
        onSuccess: (String) -> Unit = {}
    ) {
        val repo = annotationRepo ?: run {
            _feedback.value = "Annotations service unavailable"
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val res = repo.createAnnotation(annotation)
            _busy.value = false
            res.fold(
                onSuccess = { id ->
                    _feedback.value = if (annotation.isShared()) {
                        "Shared annotation saved"
                    } else {
                        "Private annotation saved"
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
