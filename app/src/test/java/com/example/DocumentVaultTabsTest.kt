package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.domain.model.Announcement
import com.example.domain.model.DigitalSignature
import com.example.domain.model.DocumentType
import com.example.domain.model.Invoice
import com.example.domain.model.Lease
import com.example.domain.model.LeaseStatus
import com.example.domain.model.Payment
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PaymentReceiptPdf
import com.example.domain.model.PaymentReceiptStatus
import com.example.domain.model.PaymentStatus
import com.example.domain.model.ScannedDocument
import com.example.ui.components.DocumentVaultDialog
import com.example.ui.components.DocumentVaultEntry
import com.example.ui.components.DocumentVaultFilterState
import com.example.ui.components.DocumentVaultTab
import com.example.ui.components.TenantDocumentCategory
import com.example.ui.components.VaultDateRangePreset
import com.example.ui.components.VaultSourceFilter
import com.example.ui.components.buildCategorizedVaultState
import com.example.ui.components.formatCustomDateRangeLabel
import com.example.ui.components.resolveVaultDateBounds
import com.example.ui.components.toPreviewDocument
import com.example.ui.theme.RentFlowTheme
import com.google.firebase.Timestamp
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class DocumentVaultTabsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val utcZone: TimeZone = TimeZone.getTimeZone("UTC")

    // Fixed anchor: 2026-11-28 12:00:00 UTC
    private val nowMs: Long = utcMillis(2026, Calendar.NOVEMBER, 28, 12)
    private val tenDaysAgoMs: Long = utcMillis(2026, Calendar.NOVEMBER, 18, 10)
    private val fortyDaysAgoMs: Long = utcMillis(2026, Calendar.OCTOBER, 19, 10)
    private val sixMonthsAgoMs: Long = utcMillis(2026, Calendar.MAY, 15, 9)
    private val lastYearMs: Long = utcMillis(2025, Calendar.DECEMBER, 10, 9)

    private fun utcMillis(year: Int, month: Int, day: Int, hour: Int = 0): Long =
        Calendar.getInstance(utcZone).apply {
            clear()
            set(year, month, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private val lease = Lease(
        id = "lease_1",
        propertyName = "Kilimani Heights",
        unitNumber = "A12",
        tenantName = "Grace Wanjiku",
        rentCents = 4_500_000L,
        depositCents = 4_500_000L,
        startDateEpochMs = sixMonthsAgoMs,
        endDateEpochMs = utcMillis(2027, Calendar.MAY, 14, 23),
        status = LeaseStatus.ACTIVE.name,
        landlordSignature = DigitalSignature(signerName = "Landlord"),
        tenantSignature = DigitalSignature(signerName = "Grace Wanjiku")
    )

    private val invoice = Invoice(
        id = "inv_oct",
        invoiceNumber = "INV-202610-A12",
        leaseId = "lease_1",
        propertyName = "Kilimani Heights",
        unitNumber = "A12",
        billingPeriod = "2026-10",
        totalDueCents = 4_500_000L,
        paidCents = 4_500_000L
    )

    private val storedReceipt = PaymentReceiptPdf(
        id = "rec_oct",
        receiptNumber = "RCP-202610-A12",
        invoiceId = "inv_oct",
        invoiceNumber = "INV-202610-A12",
        leaseId = "lease_1",
        propertyName = "Kilimani Heights",
        unitNumber = "A12",
        tenantName = "Grace Wanjiku",
        billingPeriod = "2026-10",
        paymentId = "pay_backed",
        paymentReferenceCode = "UBK9M12P88",
        totalPaidCents = 4_500_000L,
        totalDueCents = 4_500_000L,
        paidAtEpochMs = fortyDaysAgoMs,
        generatedAtEpochMs = fortyDaysAgoMs + 60_000L,
        status = PaymentReceiptStatus.ISSUED.name
    )

    private val backedPayment = Payment(
        id = "pay_backed",
        leaseId = "lease_1",
        invoiceId = "inv_oct",
        propertyName = "Kilimani Heights",
        unitNumber = "A12",
        tenantName = "Grace Wanjiku",
        amountCents = 4_500_000L,
        method = PaymentMethod.MPESA.name,
        referenceCode = "UBK9M12P88",
        receiptNumber = "RCP-202610-A12",
        status = PaymentStatus.VERIFIED.name,
        paymentDateEpochMs = fortyDaysAgoMs
    )

    private val unbackedVerifiedPayment = Payment(
        id = "pay_unbacked",
        leaseId = "lease_1",
        propertyName = "Kilimani Heights",
        unitNumber = "A12",
        tenantName = "Grace Wanjiku",
        amountCents = 1_500_000L,
        method = PaymentMethod.BANK_TRANSFER.name,
        referenceCode = "EFT77412",
        receiptNumber = "RCP-ADV-001",
        status = PaymentStatus.VERIFIED.name,
        paymentDateEpochMs = tenDaysAgoMs
    )

    private val pendingPayment = Payment(
        id = "pay_pending",
        leaseId = "lease_1",
        propertyName = "Kilimani Heights",
        unitNumber = "A12",
        amountCents = 500_000L,
        referenceCode = "PENDING99",
        status = PaymentStatus.PENDING_VERIFICATION.name,
        paymentDateEpochMs = tenDaysAgoMs
    )

    private val announcement = Announcement(
        id = "ann_1",
        propertyName = "Kilimani Heights",
        title = "Water Tank Servicing",
        body = "Rooftop water tank cleaning will happen on Saturday morning.",
        authorName = "Caretaker",
        createdAt = Timestamp(tenDaysAgoMs / 1000L, 0)
    )

    private val scannedLease = ScannedDocument(
        id = "scan_lease",
        propertyName = "Kilimani Heights",
        unitNumber = "A12",
        documentType = DocumentType.LEASE_AGREEMENT.name,
        title = "Signed Tenancy Contract Scan",
        aiExtracted = false,
        createdAt = Timestamp(lastYearMs / 1000L, 0)
    )

    private val scannedReceipt = ScannedDocument(
        id = "scan_receipt",
        propertyName = "Kilimani Heights",
        unitNumber = "A12",
        documentType = DocumentType.PAYMENT_RECEIPT.name,
        title = "Bank Deposit Slip Scan",
        extractedReference = "SLIP991",
        aiExtracted = true,
        createdAt = Timestamp(tenDaysAgoMs / 1000L, 0)
    )

    private val scannedNoticeDoc = ScannedDocument(
        id = "scan_other",
        propertyName = "Kilimani Heights",
        unitNumber = "A12",
        documentType = DocumentType.OTHER.name,
        title = "Parking Allocation Notice",
        createdAt = Timestamp(fortyDaysAgoMs / 1000L, 0)
    )

    @Test
    fun `categorizer routes files into leases receipts and notices without duplicating backed payments`() {
        val state = buildCategorizedVaultState(
            documents = listOf(scannedLease, scannedReceipt, scannedNoticeDoc),
            leases = listOf(lease),
            paymentReceipts = listOf(storedReceipt),
            payments = listOf(backedPayment, unbackedVerifiedPayment, pendingPayment),
            invoices = listOf(invoice),
            announcements = listOf(announcement)
        )

        assertEquals(2, state.leases.size)
        assertEquals(3, state.receipts.size)
        assertEquals(2, state.notices.size)
        assertEquals(7, state.totalCount)

        assertTrue(state.leases.any { it is DocumentVaultEntry.LeaseEntry && it.lease.id == "lease_1" })
        assertTrue(state.leases.any { it is DocumentVaultEntry.ScannedEntry && it.document.id == "scan_lease" })

        assertTrue(state.receipts.any { it is DocumentVaultEntry.StoredReceiptEntry && it.receipt.id == "rec_oct" })
        assertTrue(state.receipts.any { it is DocumentVaultEntry.PaymentReceiptEntry && it.payment.id == "pay_unbacked" })
        assertTrue(state.receipts.none { it is DocumentVaultEntry.PaymentReceiptEntry && it.payment.id == "pay_backed" })
        assertTrue(state.receipts.none { it is DocumentVaultEntry.PaymentReceiptEntry && it.payment.id == "pay_pending" })
        assertTrue(state.receipts.any { it is DocumentVaultEntry.ScannedEntry && it.document.id == "scan_receipt" })

        assertTrue(state.notices.any { it is DocumentVaultEntry.NoticeEntry && it.announcement.id == "ann_1" })
        assertTrue(state.notices.any { it is DocumentVaultEntry.ScannedEntry && it.document.id == "scan_other" })

        val filtered = buildCategorizedVaultState(
            documents = listOf(scannedLease, scannedReceipt, scannedNoticeDoc),
            leases = listOf(lease),
            paymentReceipts = listOf(storedReceipt),
            payments = listOf(backedPayment, unbackedVerifiedPayment),
            invoices = listOf(invoice),
            announcements = listOf(announcement),
            searchQuery = "Water Tank"
        )
        assertEquals(0, filtered.leases.size)
        assertEquals(0, filtered.receipts.size)
        assertEquals(1, filtered.notices.size)

        assertEquals(
            TenantDocumentCategory.LEASE,
            state.leases.first().toPreviewDocument().category
        )
        assertEquals(
            TenantDocumentCategory.RECEIPT,
            state.receipts.first().toPreviewDocument().category
        )
        assertEquals(
            TenantDocumentCategory.NOTICE,
            state.notices.first().toPreviewDocument().category
        )
    }

    @Test
    fun `date presets custom date picker bounds source and verified filters behave deterministically`() {
        val allDocs = listOf(scannedLease, scannedReceipt, scannedNoticeDoc)

        // Last 30 days (Nov 18 items match; Oct 19, May 15, Dec 2025 excluded)
        val last30 = buildCategorizedVaultState(
            documents = allDocs,
            leases = listOf(lease),
            paymentReceipts = listOf(storedReceipt),
            payments = listOf(backedPayment, unbackedVerifiedPayment),
            invoices = listOf(invoice),
            announcements = listOf(announcement),
            filterState = DocumentVaultFilterState(datePreset = VaultDateRangePreset.LAST_30_DAYS),
            nowEpochMs = nowMs,
            timeZone = utcZone
        )
        assertEquals(0, last30.leases.size)
        assertEquals(2, last30.receipts.size)
        assertEquals(1, last30.notices.size)
        assertEquals(3, last30.unifiedEntries.size)

        // This Year excludes Dec 2025 scannedLease (6 total instead of 7)
        val thisYear = buildCategorizedVaultState(
            documents = allDocs,
            leases = listOf(lease),
            paymentReceipts = listOf(storedReceipt),
            payments = listOf(backedPayment, unbackedVerifiedPayment),
            invoices = listOf(invoice),
            announcements = listOf(announcement),
            filterState = DocumentVaultFilterState(datePreset = VaultDateRangePreset.THIS_YEAR),
            nowEpochMs = nowMs,
            timeZone = utcZone
        )
        assertEquals(6, thisYear.totalCount)
        assertFalse(thisYear.leases.any { it.key == "scan:scan_lease" })

        // Custom range: Oct 15 - Oct 25 captures Oct 19 storedReceipt + scannedNoticeDoc
        val customState = DocumentVaultFilterState(
            datePreset = VaultDateRangePreset.CUSTOM,
            customStartUtcMs = utcMillis(2026, Calendar.OCTOBER, 15),
            customEndUtcMs = utcMillis(2026, Calendar.OCTOBER, 25)
        )
        val customBounds = resolveVaultDateBounds(customState, nowEpochMs = nowMs, timeZone = utcZone)
        assertNotNull(customBounds)
        assertEquals(
            "Oct 15 – Oct 25",
            formatCustomDateRangeLabel(customState.customStartUtcMs, customState.customEndUtcMs)
        )
        val customFiltered = buildCategorizedVaultState(
            documents = allDocs,
            leases = listOf(lease),
            paymentReceipts = listOf(storedReceipt),
            payments = listOf(backedPayment, unbackedVerifiedPayment),
            invoices = listOf(invoice),
            announcements = listOf(announcement),
            filterState = customState,
            nowEpochMs = nowMs,
            timeZone = utcZone
        )
        assertEquals(2, customFiltered.unifiedEntries.size)
        assertTrue(customFiltered.unifiedEntries.any { it.key == "receipt:rec_oct" })
        assertTrue(customFiltered.unifiedEntries.any { it.key == "scan:scan_other" })

        // Source = Scanned Uploads & VerifiedOnly = true -> only scan_receipt (has extractedReference + aiExtracted)
        val scannedVerified = buildCategorizedVaultState(
            documents = allDocs,
            leases = listOf(lease),
            paymentReceipts = listOf(storedReceipt),
            payments = listOf(backedPayment, unbackedVerifiedPayment),
            invoices = listOf(invoice),
            announcements = listOf(announcement),
            filterState = DocumentVaultFilterState(
                sourceFilter = VaultSourceFilter.SCANNED_UPLOADS,
                verifiedOnly = true
            ),
            nowEpochMs = nowMs,
            timeZone = utcZone
        )
        assertEquals(1, scannedVerified.unifiedEntries.size)
        assertEquals("scan:scan_receipt", scannedVerified.unifiedEntries.first().key)
    }

    @Test
    fun `document vault dialog switches between Leases Receipts and Notices tabs and filters search`() {
        composeTestRule.setContent {
            RentFlowTheme {
                DocumentVaultDialog(
                    title = "Unit Document Vault",
                    subtitle = "Kilimani Heights • Unit A12",
                    documents = listOf(scannedLease, scannedReceipt, scannedNoticeDoc),
                    canUpload = true,
                    canDeleteDoc = { false },
                    canToggleTenantVisibility = false,
                    isBusy = false,
                    onScanNewDocument = {},
                    onToggleTenantVisibility = { _, _ -> },
                    onDeleteDocument = {},
                    onDismiss = {},
                    preferPreviewSheet = true,
                    leases = listOf(lease),
                    paymentReceipts = listOf(storedReceipt),
                    payments = listOf(backedPayment, unbackedVerifiedPayment),
                    invoices = listOf(invoice),
                    announcements = listOf(announcement),
                    initialTab = DocumentVaultTab.LEASES,
                    nowEpochMs = nowMs
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_vault_tab_leases").assertIsDisplayed().assertTextContains("Leases (2)")
        composeTestRule.onNodeWithTag("doc_vault_tab_receipts").assertIsDisplayed().assertTextContains("Receipts (3)")
        composeTestRule.onNodeWithTag("doc_vault_tab_notices").assertIsDisplayed().assertTextContains("Notices (2)")

        // Default Leases tab shows structured lease + scanned lease
        composeTestRule.onNodeWithTag("vault_lease_card_lease_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("scanned_document_card_scan_lease").assertIsDisplayed()

        // Switch to Receipts tab
        composeTestRule.onNodeWithTag("doc_vault_tab_receipts").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("vault_receipt_card_rec_oct").assertIsDisplayed()
        composeTestRule.onNodeWithTag("vault_payment_receipt_card_pay_unbacked").assertIsDisplayed()
        composeTestRule.onNodeWithTag("scanned_document_card_scan_receipt").assertIsDisplayed()

        // Switch to Notices tab
        composeTestRule.onNodeWithTag("doc_vault_tab_notices").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("vault_notice_card_ann_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("scanned_document_card_scan_other").assertIsDisplayed()

        // Search inside Vault: non-matching query shows empty state, clear restores Notices tab
        composeTestRule.onNodeWithTag("doc_vault_search_input").performTextInput("zzzz_missing")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_vault_empty_state").assertIsDisplayed()

        composeTestRule.onNodeWithTag("doc_vault_search_clear_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("vault_notice_card_ann_1").assertIsDisplayed()

        // Clicking a notice opens the in-app preview sheet
        composeTestRule.onNodeWithTag("vault_notice_card_ann_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_preview_bottom_sheet").assertIsDisplayed()
    }

    @Test
    fun `global search displays unified results across tabs and filter chips refine and reset`() {
        composeTestRule.setContent {
            RentFlowTheme {
                DocumentVaultDialog(
                    title = "Unit Document Vault",
                    subtitle = "Kilimani Heights • Unit A12",
                    documents = listOf(scannedLease, scannedReceipt, scannedNoticeDoc),
                    canUpload = false,
                    canDeleteDoc = { false },
                    canToggleTenantVisibility = false,
                    isBusy = false,
                    onScanNewDocument = {},
                    onToggleTenantVisibility = { _, _ -> },
                    onDeleteDocument = {},
                    onDismiss = {},
                    preferPreviewSheet = true,
                    leases = listOf(lease),
                    paymentReceipts = listOf(storedReceipt),
                    payments = listOf(backedPayment, unbackedVerifiedPayment),
                    invoices = listOf(invoice),
                    announcements = listOf(announcement),
                    initialTab = DocumentVaultTab.LEASES,
                    nowEpochMs = nowMs
                )
            }
        }

        composeTestRule.waitForIdle()

        // Global search matching items across Leases, Receipts, and Notices enters Unified Results mode
        composeTestRule.onNodeWithTag("doc_vault_search_input").performTextInput("A12")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_vault_unified_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_vault_unified_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_vault_tab_leases").assertTextContains("Leases (2)")
        composeTestRule.onNodeWithTag("doc_vault_tab_receipts").assertTextContains("Receipts (3)")
        composeTestRule.onNodeWithTag("doc_vault_tab_notices").assertTextContains("Notices (1)")

        // Scoped tab selection while filtering, then return to All Categories
        composeTestRule.onNodeWithTag("doc_vault_tab_receipts").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_vault_list_receipts").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_vault_show_all_categories_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_vault_unified_list").assertIsDisplayed()

        // Reset search and apply Scanned Uploads + Verified/Signed chips
        composeTestRule.onNodeWithTag("doc_vault_search_clear_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_vault_filter_chips_row")
            .performScrollToNode(hasTestTag("doc_vault_chip_source_scanned"))
        composeTestRule.onNodeWithTag("doc_vault_chip_source_scanned").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_vault_filter_chips_row")
            .performScrollToNode(hasTestTag("doc_vault_chip_verified_only"))
        composeTestRule.onNodeWithTag("doc_vault_chip_verified_only").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_vault_unified_banner_text")
            .assertTextContains("1 match(es) across all categories")
        composeTestRule.onNodeWithTag("scanned_document_card_scan_receipt").assertIsDisplayed()

        // Reset all filters restores full counts and tabbed list
        composeTestRule.onNodeWithTag("doc_vault_filter_chips_row")
            .performScrollToNode(hasTestTag("doc_vault_chip_reset_filters"))
        composeTestRule.onNodeWithTag("doc_vault_chip_reset_filters").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_vault_tab_leases").assertTextContains("Leases (2)")
        composeTestRule.onNodeWithTag("doc_vault_tab_receipts").assertTextContains("Receipts (3)")
        composeTestRule.onNodeWithTag("doc_vault_tab_notices").assertTextContains("Notices (2)")

        // Tapping Custom Range opens the Material 3 DateRangePickerDialog
        composeTestRule.onNodeWithTag("doc_vault_filter_chips_row")
            .performScrollToNode(hasTestTag("doc_vault_chip_date_custom"))
        composeTestRule.onNodeWithTag("doc_vault_chip_date_custom").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_vault_date_range_picker_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_vault_date_picker_cancel").performClick()
        composeTestRule.waitForIdle()
    }
}
