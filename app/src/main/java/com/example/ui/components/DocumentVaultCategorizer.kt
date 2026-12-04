package com.example.ui.components

import com.example.domain.finance.CurrencyUtils
import com.example.domain.model.Announcement
import com.example.domain.model.DigitalSignature
import com.example.domain.model.DocumentType
import com.example.domain.model.Invoice
import com.example.domain.model.Lease
import com.example.domain.model.LeaseStatus
import com.example.domain.model.Payment
import com.example.domain.model.PaymentReceiptPdf
import com.example.domain.model.PaymentReceiptStatus
import com.example.domain.model.PaymentStatus
import com.example.domain.model.ScannedDocument
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class DocumentVaultTab(val label: String, val singularLabel: String, val testTag: String) {
    LEASES("Leases", "Lease", "doc_vault_tab_leases"),
    RECEIPTS("Receipts", "Receipt", "doc_vault_tab_receipts"),
    NOTICES("Notices", "Notice", "doc_vault_tab_notices")
}

enum class VaultDateRangePreset(val label: String, val testTag: String) {
    ALL("All Dates", "doc_vault_chip_date_all"),
    LAST_30_DAYS("Last 30 Days", "doc_vault_chip_date_30d"),
    LAST_3_MONTHS("Last 3 Months", "doc_vault_chip_date_3m"),
    THIS_YEAR("This Year", "doc_vault_chip_date_year"),
    CUSTOM("Custom Range", "doc_vault_chip_date_custom")
}

enum class VaultSourceFilter(val label: String, val testTag: String) {
    ALL("All Sources", "doc_vault_chip_source_all"),
    OFFICIAL_RECORDS("Official Records", "doc_vault_chip_source_official"),
    SCANNED_UPLOADS("Scanned Uploads", "doc_vault_chip_source_scanned"),
    ACCOUNT_VAULT("Account Storage", "doc_vault_chip_source_account"),
    UNIT_VAULT("Unit Shared", "doc_vault_chip_source_unit")
}

data class DocumentVaultFilterState(
    val searchQuery: String = "",
    val datePreset: VaultDateRangePreset = VaultDateRangePreset.ALL,
    val customStartUtcMs: Long? = null,
    val customEndUtcMs: Long? = null,
    val sourceFilter: VaultSourceFilter = VaultSourceFilter.ALL,
    val verifiedOnly: Boolean = false
) {
    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() ||
            datePreset != VaultDateRangePreset.ALL ||
            sourceFilter != VaultSourceFilter.ALL ||
            verifiedOnly
}

data class VaultDateBounds(
    val startInclusiveMs: Long,
    val endInclusiveMs: Long
)

fun DocumentType.toVaultTab(): DocumentVaultTab = when (this) {
    DocumentType.LEASE_AGREEMENT -> DocumentVaultTab.LEASES
    DocumentType.PAYMENT_RECEIPT, DocumentType.EXPENSE_RECEIPT -> DocumentVaultTab.RECEIPTS
    DocumentType.TENANT_ID_KYC, DocumentType.OTHER -> DocumentVaultTab.NOTICES
}

sealed interface DocumentVaultEntry {
    val key: String
    val tab: DocumentVaultTab

    data class LeaseEntry(
        val lease: Lease,
        val landlordFallbackSignature: DigitalSignature? = null,
        val tenantFallbackSignature: DigitalSignature? = null
    ) : DocumentVaultEntry {
        override val key: String get() = "lease:${lease.id}"
        override val tab: DocumentVaultTab get() = DocumentVaultTab.LEASES
    }

    data class StoredReceiptEntry(
        val receipt: PaymentReceiptPdf,
        val matchedPayment: Payment? = null,
        val matchedInvoice: Invoice? = null
    ) : DocumentVaultEntry {
        override val key: String get() = "receipt:${receipt.id}"
        override val tab: DocumentVaultTab get() = DocumentVaultTab.RECEIPTS
    }

    data class PaymentReceiptEntry(
        val payment: Payment,
        val matchedInvoice: Invoice? = null
    ) : DocumentVaultEntry {
        override val key: String get() = "payment:${payment.id}"
        override val tab: DocumentVaultTab get() = DocumentVaultTab.RECEIPTS
    }

    data class NoticeEntry(
        val announcement: Announcement
    ) : DocumentVaultEntry {
        override val key: String get() = "notice:${announcement.id}"
        override val tab: DocumentVaultTab get() = DocumentVaultTab.NOTICES
    }

    data class ScannedEntry(
        val document: ScannedDocument,
        override val tab: DocumentVaultTab
    ) : DocumentVaultEntry {
        override val key: String get() = "scan:${document.id}"
    }
}

fun DocumentVaultEntry.effectiveTimestampMs(): Long = when (this) {
    is DocumentVaultEntry.LeaseEntry ->
        lease.startDateEpochMs.takeIf { it > 0L }
            ?: lease.createdAt?.toDate()?.time
            ?: lease.updatedAt?.toDate()?.time
            ?: 0L

    is DocumentVaultEntry.StoredReceiptEntry ->
        maxOf(receipt.paidAtEpochMs, receipt.generatedAtEpochMs).takeIf { it > 0L }
            ?: receipt.createdAt?.toDate()?.time
            ?: receipt.updatedAt?.toDate()?.time
            ?: 0L

    is DocumentVaultEntry.PaymentReceiptEntry ->
        payment.paymentDateEpochMs.takeIf { it > 0L }
            ?: payment.createdAt?.toDate()?.time
            ?: payment.updatedAt?.toDate()?.time
            ?: 0L

    is DocumentVaultEntry.NoticeEntry ->
        announcement.createdAt?.toDate()?.time
            ?: announcement.updatedAt?.toDate()?.time
            ?: 0L

    is DocumentVaultEntry.ScannedEntry ->
        document.createdAt?.toDate()?.time
            ?: document.updatedAt?.toDate()?.time
            ?: 0L
}

fun DocumentVaultEntry.isOfficialRecord(): Boolean = when (this) {
    is DocumentVaultEntry.ScannedEntry -> false
    is DocumentVaultEntry.LeaseEntry,
    is DocumentVaultEntry.StoredReceiptEntry,
    is DocumentVaultEntry.PaymentReceiptEntry,
    is DocumentVaultEntry.NoticeEntry -> true
}

fun DocumentVaultEntry.isVerifiedOrSigned(): Boolean = when (this) {
    is DocumentVaultEntry.LeaseEntry ->
        (lease.landlordSignature ?: landlordFallbackSignature) != null &&
            (lease.tenantSignature ?: tenantFallbackSignature) != null

    is DocumentVaultEntry.StoredReceiptEntry ->
        receipt.statusEnum() == PaymentReceiptStatus.ISSUED

    is DocumentVaultEntry.PaymentReceiptEntry ->
        payment.statusEnum() == PaymentStatus.VERIFIED

    is DocumentVaultEntry.NoticeEntry -> true

    is DocumentVaultEntry.ScannedEntry ->
        document.aiExtracted || !document.extractedReference.isNullOrBlank()
}

data class CategorizedVaultState(
    val leases: List<DocumentVaultEntry>,
    val receipts: List<DocumentVaultEntry>,
    val notices: List<DocumentVaultEntry>
) {
    val totalCount: Int get() = leases.size + receipts.size + notices.size

    val unifiedEntries: List<DocumentVaultEntry>
        get() = (leases + receipts + notices).sortedByDescending { it.effectiveTimestampMs() }

    fun itemsFor(tab: DocumentVaultTab): List<DocumentVaultEntry> = when (tab) {
        DocumentVaultTab.LEASES -> leases
        DocumentVaultTab.RECEIPTS -> receipts
        DocumentVaultTab.NOTICES -> notices
    }

    fun countFor(tab: DocumentVaultTab): Int = itemsFor(tab).size
}

fun DocumentVaultEntry.toPreviewDocument(): TenantPreviewDocument = when (this) {
    is DocumentVaultEntry.LeaseEntry -> TenantPreviewDocument.TenancyLease(
        lease = lease,
        landlordFallbackSignature = landlordFallbackSignature,
        tenantFallbackSignature = tenantFallbackSignature
    )
    is DocumentVaultEntry.StoredReceiptEntry -> TenantPreviewDocument.PaymentReceipt(
        receipt = receipt,
        payment = matchedPayment,
        invoice = matchedInvoice
    )
    is DocumentVaultEntry.PaymentReceiptEntry -> TenantPreviewDocument.PaymentReceipt(
        payment = payment,
        invoice = matchedInvoice
    )
    is DocumentVaultEntry.NoticeEntry -> TenantPreviewDocument.PropertyNotice(announcement)
    is DocumentVaultEntry.ScannedEntry -> TenantPreviewDocument.VaultDoc(document)
}

fun resolveVaultDateBounds(
    filterState: DocumentVaultFilterState,
    nowEpochMs: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault()
): VaultDateBounds? = when (filterState.datePreset) {
    VaultDateRangePreset.ALL -> null

    VaultDateRangePreset.LAST_30_DAYS -> {
        val endCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowEpochMs
            setToEndOfDay()
        }
        val startCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowEpochMs
            add(Calendar.DAY_OF_YEAR, -29)
            setToStartOfDay()
        }
        VaultDateBounds(startCal.timeInMillis, endCal.timeInMillis)
    }

    VaultDateRangePreset.LAST_3_MONTHS -> {
        val endCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowEpochMs
            setToEndOfDay()
        }
        val startCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowEpochMs
            add(Calendar.MONTH, -3)
            setToStartOfDay()
        }
        VaultDateBounds(startCal.timeInMillis, endCal.timeInMillis)
    }

    VaultDateRangePreset.THIS_YEAR -> {
        val nowCal = Calendar.getInstance(timeZone).apply { timeInMillis = nowEpochMs }
        val year = nowCal.get(Calendar.YEAR)
        val startCal = Calendar.getInstance(timeZone).apply {
            clear()
            set(year, Calendar.JANUARY, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance(timeZone).apply {
            clear()
            set(year, Calendar.DECEMBER, 31, 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }
        VaultDateBounds(startCal.timeInMillis, endCal.timeInMillis)
    }

    VaultDateRangePreset.CUSTOM -> {
        val startUtc = filterState.customStartUtcMs
        val endUtc = filterState.customEndUtcMs ?: startUtc
        if (startUtc == null || endUtc == null) {
            null
        } else {
            val orderedStart = minOf(startUtc, endUtc)
            val orderedEnd = maxOf(startUtc, endUtc)
            val utcZone = TimeZone.getTimeZone("UTC")
            val utcStartCal = Calendar.getInstance(utcZone).apply { timeInMillis = orderedStart }
            val utcEndCal = Calendar.getInstance(utcZone).apply { timeInMillis = orderedEnd }

            val localStart = Calendar.getInstance(timeZone).apply {
                clear()
                set(
                    utcStartCal.get(Calendar.YEAR),
                    utcStartCal.get(Calendar.MONTH),
                    utcStartCal.get(Calendar.DAY_OF_MONTH),
                    0,
                    0,
                    0
                )
                set(Calendar.MILLISECOND, 0)
            }
            val localEnd = Calendar.getInstance(timeZone).apply {
                clear()
                set(
                    utcEndCal.get(Calendar.YEAR),
                    utcEndCal.get(Calendar.MONTH),
                    utcEndCal.get(Calendar.DAY_OF_MONTH),
                    23,
                    59,
                    59
                )
                set(Calendar.MILLISECOND, 999)
            }
            VaultDateBounds(localStart.timeInMillis, localEnd.timeInMillis)
        }
    }
}

fun formatCustomDateRangeLabel(
    startUtcMs: Long?,
    endUtcMs: Long?
): String? {
    if (startUtcMs == null) return null
    val resolvedEnd = endUtcMs ?: startUtcMs
    val orderedStart = minOf(startUtcMs, resolvedEnd)
    val orderedEnd = maxOf(startUtcMs, resolvedEnd)

    val utcZone = TimeZone.getTimeZone("UTC")
    val startCal = Calendar.getInstance(utcZone).apply { timeInMillis = orderedStart }
    val endCal = Calendar.getInstance(utcZone).apply { timeInMillis = orderedEnd }
    val sameYear = startCal.get(Calendar.YEAR) == endCal.get(Calendar.YEAR)
    val sameDay = sameYear && startCal.get(Calendar.DAY_OF_YEAR) == endCal.get(Calendar.DAY_OF_YEAR)

    val pattern = if (sameYear) "MMM d" else "MMM d, yy"
    val formatter = SimpleDateFormat(pattern, Locale.getDefault()).apply {
        timeZone = utcZone
    }
    return if (sameDay) {
        SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).apply { timeZone = utcZone }
            .format(startCal.time)
    } else {
        "${formatter.format(startCal.time)} – ${formatter.format(endCal.time)}"
    }
}

fun buildCategorizedVaultState(
    documents: List<ScannedDocument>,
    leases: List<Lease> = emptyList(),
    paymentReceipts: List<PaymentReceiptPdf> = emptyList(),
    payments: List<Payment> = emptyList(),
    invoices: List<Invoice> = emptyList(),
    announcements: List<Announcement> = emptyList(),
    landlordFallbackSignature: DigitalSignature? = null,
    tenantFallbackSignature: DigitalSignature? = null,
    fallbackSignaturesByLeaseId: Map<String, Pair<DigitalSignature?, DigitalSignature?>> = emptyMap(),
    searchQuery: String = "",
    filterState: DocumentVaultFilterState = DocumentVaultFilterState(searchQuery = searchQuery),
    nowEpochMs: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault()
): CategorizedVaultState {
    val effectiveQuery = (if (filterState.searchQuery.isNotBlank()) filterState.searchQuery else searchQuery)
        .trim()
        .lowercase()
    val effectiveFilter = filterState.copy(searchQuery = effectiveQuery)
    val dateBounds = resolveVaultDateBounds(effectiveFilter, nowEpochMs = nowEpochMs, timeZone = timeZone)

    val leaseEntries = leases
        .sortedWith(
            compareBy<Lease> { if (it.statusEnum() == LeaseStatus.ACTIVE) 0 else 1 }
                .thenByDescending { it.startDateEpochMs }
        )
        .map { lease ->
            val fallbackPair = fallbackSignaturesByLeaseId[lease.id]
            val fallbackLandlord = fallbackPair?.first ?: if (leases.size == 1) landlordFallbackSignature else null
            val fallbackTenant = fallbackPair?.second ?: if (leases.size == 1) tenantFallbackSignature else null
            DocumentVaultEntry.LeaseEntry(
                lease = lease,
                landlordFallbackSignature = fallbackLandlord,
                tenantFallbackSignature = fallbackTenant
            )
        } + documents
        .filter { it.typeEnum().toVaultTab() == DocumentVaultTab.LEASES }
        .map { DocumentVaultEntry.ScannedEntry(it, DocumentVaultTab.LEASES) }

    val sortedReceipts = paymentReceipts.sortedByDescending { maxOf(it.generatedAtEpochMs, it.paidAtEpochMs) }
    val matchedPaymentIds = mutableSetOf<String>()
    val storedReceiptEntries = sortedReceipts.map { receipt ->
        val matchedPayment = payments.firstOrNull { pay ->
            pay.id == receipt.paymentId ||
                (!pay.receiptNumber.isNullOrBlank() && pay.receiptNumber.equals(receipt.receiptNumber, ignoreCase = true)) ||
                (!receipt.paymentReferenceCode.isNullOrBlank() && receipt.paymentReferenceCode.equals(pay.referenceCode, ignoreCase = true)) ||
                (receipt.paymentId.isNullOrBlank() && receipt.paymentReferenceCode.isNullOrBlank() &&
                    !pay.invoiceId.isNullOrBlank() && pay.invoiceId == receipt.invoiceId)
        }
        if (matchedPayment != null) {
            matchedPaymentIds.add(matchedPayment.id)
        }
        val matchedInvoice = invoices.firstOrNull { it.id == receipt.invoiceId }
            ?: matchedPayment?.invoiceId?.let { invId -> invoices.firstOrNull { it.id == invId } }
        DocumentVaultEntry.StoredReceiptEntry(
            receipt = receipt,
            matchedPayment = matchedPayment,
            matchedInvoice = matchedInvoice
        )
    }

    val verifiedPaymentEntries = payments
        .filter { it.statusEnum() == PaymentStatus.VERIFIED && it.id !in matchedPaymentIds }
        .sortedByDescending { it.paymentDateEpochMs }
        .map { pay ->
            DocumentVaultEntry.PaymentReceiptEntry(
                payment = pay,
                matchedInvoice = pay.invoiceId?.let { invId -> invoices.firstOrNull { it.id == invId } }
            )
        }

    val receiptScannedEntries = documents
        .filter { it.typeEnum().toVaultTab() == DocumentVaultTab.RECEIPTS }
        .map { DocumentVaultEntry.ScannedEntry(it, DocumentVaultTab.RECEIPTS) }

    val receiptEntries: List<DocumentVaultEntry> =
        storedReceiptEntries + verifiedPaymentEntries + receiptScannedEntries

    val noticeEntries: List<DocumentVaultEntry> = announcements
        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        .map { DocumentVaultEntry.NoticeEntry(it) } + documents
        .filter { it.typeEnum().toVaultTab() == DocumentVaultTab.NOTICES }
        .map { DocumentVaultEntry.ScannedEntry(it, DocumentVaultTab.NOTICES) }

    fun List<DocumentVaultEntry>.applyFilters(): List<DocumentVaultEntry> = filter { entry ->
        entry.matchesSearch(effectiveQuery) &&
            entry.matchesDateBounds(dateBounds) &&
            entry.matchesSource(effectiveFilter.sourceFilter) &&
            (!effectiveFilter.verifiedOnly || entry.isVerifiedOrSigned())
    }

    return CategorizedVaultState(
        leases = leaseEntries.applyFilters(),
        receipts = receiptEntries.applyFilters(),
        notices = noticeEntries.applyFilters()
    )
}

private fun DocumentVaultEntry.matchesDateBounds(bounds: VaultDateBounds?): Boolean {
    if (bounds == null) return true
    val ts = effectiveTimestampMs()
    if (ts <= 0L) return false
    return ts in bounds.startInclusiveMs..bounds.endInclusiveMs
}

private fun DocumentVaultEntry.matchesSource(sourceFilter: VaultSourceFilter): Boolean = when (sourceFilter) {
    VaultSourceFilter.ALL -> true
    VaultSourceFilter.OFFICIAL_RECORDS -> isOfficialRecord()
    VaultSourceFilter.SCANNED_UPLOADS -> !isOfficialRecord()
    VaultSourceFilter.ACCOUNT_VAULT ->
        this is DocumentVaultEntry.ScannedEntry && document.isAccountVault()
    VaultSourceFilter.UNIT_VAULT ->
        isOfficialRecord() || (this is DocumentVaultEntry.ScannedEntry && !document.isAccountVault())
}

private fun Calendar.setToStartOfDay() {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}

private fun Calendar.setToEndOfDay() {
    set(Calendar.HOUR_OF_DAY, 23)
    set(Calendar.MINUTE, 59)
    set(Calendar.SECOND, 59)
    set(Calendar.MILLISECOND, 999)
}

private fun DocumentVaultEntry.matchesSearch(query: String): Boolean {
    if (query.isBlank()) return true
    val dateLabel = effectiveTimestampMs().takeIf { it > 0L }?.let { CurrencyUtils.formatDate(it) }
    return when (this) {
        is DocumentVaultEntry.LeaseEntry -> listOfNotNull(
            lease.propertyName,
            lease.unitNumber,
            lease.tenantName,
            lease.termsSummary,
            lease.statusEnum().label,
            dateLabel,
            lease.endDateEpochMs.takeIf { it > 0L }?.let { CurrencyUtils.formatDate(it) },
            "lease tenancy agreement"
        ).any { it.lowercase().contains(query) }

        is DocumentVaultEntry.StoredReceiptEntry -> listOfNotNull(
            receipt.receiptNumber,
            receipt.invoiceNumber,
            receipt.propertyName,
            receipt.unitNumber,
            receipt.tenantName,
            CurrencyUtils.billingPeriodLabel(receipt.billingPeriod),
            receipt.billingPeriod,
            receipt.paymentReferenceCode,
            receipt.paymentMethod,
            dateLabel,
            "official receipt pdf"
        ).any { it.lowercase().contains(query) }

        is DocumentVaultEntry.PaymentReceiptEntry -> listOfNotNull(
            payment.receiptNumber,
            payment.referenceCode,
            payment.propertyName,
            payment.unitNumber,
            payment.tenantName,
            payment.methodEnum().label,
            dateLabel,
            "payment receipt"
        ).any { it.lowercase().contains(query) }

        is DocumentVaultEntry.NoticeEntry -> listOfNotNull(
            announcement.title,
            announcement.body,
            announcement.propertyName,
            announcement.authorName,
            dateLabel,
            "property notice announcement"
        ).any { it.lowercase().contains(query) }

        is DocumentVaultEntry.ScannedEntry -> listOfNotNull(
            document.title,
            document.unitNumber,
            document.propertyName,
            if (document.isAccountVault()) "account vault personal storage" else null,
            document.tenantName,
            document.extractedReference,
            document.notes,
            document.extractedSummary,
            document.extractedDateText,
            dateLabel,
            document.typeEnum().label
        ).any { it.lowercase().contains(query) }
    }
}
