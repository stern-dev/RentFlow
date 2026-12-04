package com.example

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.example.data.ai.ScanOcrUiState
import com.example.domain.finance.MlKitDocumentOcrParser
import com.example.domain.model.DocumentOcrSource
import com.example.domain.model.DocumentStorageScope
import com.example.domain.model.DocumentType
import com.example.domain.model.ScannedDocument
import com.example.domain.model.UserRole
import com.example.ui.components.DocumentScannerModal
import com.example.ui.components.DocumentVaultDialog
import com.example.ui.components.DocumentVaultTab
import com.example.ui.components.VaultSourceFilter
import com.example.ui.components.buildCategorizedVaultState
import com.example.ui.theme.RentFlowTheme
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class MlKitDocumentScannerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `MlKitDocumentOcrParser extracts Kenyan M-Pesa receipt fields cleanly`() {
        val sample = """
            M-PESA Confirmed.
            UBK8812XYZ Confirmed.
            KES 45,000.00 paid to KILIMANI RENTALS PAYBILL.
            Account Unit B12 on 2026-11-05 at 09:42 AM.
        """.trimIndent()

        val parsed = MlKitDocumentOcrParser.parse(sample)
        assertEquals(DocumentOcrSource.ML_KIT, parsed.source)
        assertEquals(DocumentType.PAYMENT_RECEIPT, parsed.documentType)
        assertEquals("UBK8812XYZ", parsed.referenceCode)
        assertEquals(4_500_000L, parsed.amountCents)
        assertEquals("2026-11-05", parsed.documentDate)
        assertTrue(parsed.title.contains("UBK8812XYZ"))
        assertTrue(parsed.summary.contains("45,000"))
    }

    @Test
    fun `MlKitDocumentOcrParser classifies lease agreement and extracts ref amount and date`() {
        val sample = """
            RESIDENTIAL TENANCY AGREEMENT
            Reference: LSE-2026-A01
            Landlord: Wanjiku Kamau
            Lessee: Grace Njeri
            Monthly Rent: KES 38,500
            Security Deposit: KES 38,500
            Commencement Date: 2026-12-01
        """.trimIndent()

        val parsed = MlKitDocumentOcrParser.parse(sample)
        assertEquals(DocumentOcrSource.ML_KIT, parsed.source)
        assertEquals(DocumentType.LEASE_AGREEMENT, parsed.documentType)
        assertEquals("LSE-2026-A01", parsed.referenceCode)
        assertEquals(3_850_000L, parsed.amountCents)
        assertEquals("2026-12-01", parsed.documentDate)
        assertTrue(parsed.title.contains("Lease Agreement"))
    }

    @Test
    fun `MlKitDocumentOcrParser classifies hardware expense receipt and National ID KYC`() {
        val expenseText = """
            NAIROBI HARDWARE & PLUMBING SUPPLIERS
            Tax Invoice #: EXP-2026-991
            Plumbing repair valve replacement
            Subtotal KES 4,200.00
            VAT KES 672.00
            Total KES 4,872.00
            Date 18/11/2026
        """.trimIndent()

        val expense = MlKitDocumentOcrParser.parse(expenseText)
        assertEquals(DocumentType.EXPENSE_RECEIPT, expense.documentType)
        assertEquals("EXP-2026-991", expense.referenceCode)
        assertEquals(487_200L, expense.amountCents)
        assertEquals("18/11/2026", expense.documentDate)

        val kycText = """
            REPUBLIC OF KENYA
            NATIONAL IDENTITY CARD
            ID NUMBER: 31245678
            DATE OF BIRTH: 12 May 1994
        """.trimIndent()

        val kyc = MlKitDocumentOcrParser.parse(kycText)
        assertEquals(DocumentType.TENANT_ID_KYC, kyc.documentType)
        assertEquals("Resident ID Document", kyc.title)
    }

    @Test
    fun `MlKitDocumentOcrParser returns safe fallback for blank text`() {
        val parsed = MlKitDocumentOcrParser.parse("   \n  ", hintType = DocumentType.LEASE_AGREEMENT)
        assertEquals(DocumentOcrSource.ML_KIT, parsed.source)
        assertEquals(DocumentType.LEASE_AGREEMENT, parsed.documentType)
        assertEquals(DocumentType.LEASE_AGREEMENT.label, parsed.title)
        assertNull(parsed.referenceCode)
        assertNull(parsed.amountCents)
        assertNull(parsed.documentDate)
    }

    @Test
    fun `ScannedDocument account vault serialization persists ACCOUNT_VAULT scope and ML_KIT ocrSource`() {
        val doc = ScannedDocument(
            id = "ignored_id",
            ownerUid = "user_99",
            authorizedUids = listOf("user_99"),
            storageScope = DocumentStorageScope.ACCOUNT_VAULT.name,
            ocrSource = DocumentOcrSource.ML_KIT.name,
            documentType = DocumentType.PAYMENT_RECEIPT.name,
            title = "Personal Water Bill Receipt",
            pageImageRefs = listOf("data:image/jpeg;base64,test123"),
            extractedReference = "UBK9911AAA",
            extractedAmountCents = 125_000L,
            extractedDateText = "2026-11-28",
            aiExtracted = true,
            tenantVisible = false,
            uploadedByUid = "user_99",
            uploadedByName = "Daniel Otieno",
            uploadedByRole = UserRole.TENANT.name
        )

        assertTrue(doc.isAccountVault())
        assertEquals(DocumentStorageScope.ACCOUNT_VAULT, doc.storageScopeEnum())
        assertEquals(DocumentOcrSource.ML_KIT, doc.ocrSourceEnum())

        val payload = doc.toCreateMap()
        assertEquals("ACCOUNT_VAULT", payload["storageScope"])
        assertEquals("ML_KIT", payload["ocrSource"])
        assertEquals("", payload["orgId"])
        assertEquals("", payload["propertyId"])
        assertEquals("", payload["unitId"])
        assertEquals(listOf("user_99"), payload["authorizedUids"])
        assertFalse(payload.containsKey("leaseId"))
        assertFalse(payload.containsKey("tenantUid"))
    }

    @Test
    fun `DocumentVaultCategorizer filters ACCOUNT_VAULT vs UNIT_VAULT cleanly`() {
        val accountDoc = ScannedDocument(
            id = "doc_acct_1",
            ownerUid = "uid_1",
            storageScope = DocumentStorageScope.ACCOUNT_VAULT.name,
            ocrSource = DocumentOcrSource.ML_KIT.name,
            documentType = DocumentType.LEASE_AGREEMENT.name,
            title = "Signed 2026 Lease Copy",
            createdAt = Timestamp(1_764_300_000L, 0)
        )
        val unitDoc = ScannedDocument(
            id = "doc_unit_1",
            orgId = "org_1",
            propertyId = "prop_1",
            propertyName = "Kilimani Heights",
            unitId = "unit_1",
            unitNumber = "A1",
            ownerUid = "uid_2",
            storageScope = DocumentStorageScope.UNIT_VAULT.name,
            ocrSource = DocumentOcrSource.ML_KIT.name,
            documentType = DocumentType.LEASE_AGREEMENT.name,
            title = "Unit A1 Property Lease",
            createdAt = Timestamp(1_764_300_100L, 0)
        )

        val accountOnly = buildCategorizedVaultState(
            documents = listOf(accountDoc, unitDoc),
            filterState = com.example.ui.components.DocumentVaultFilterState(
                sourceFilter = VaultSourceFilter.ACCOUNT_VAULT
            )
        )
        assertEquals(1, accountOnly.leases.size)
        assertEquals("scan:doc_acct_1", accountOnly.leases.first().key)

        val unitOnly = buildCategorizedVaultState(
            documents = listOf(accountDoc, unitDoc),
            filterState = com.example.ui.components.DocumentVaultFilterState(
                sourceFilter = VaultSourceFilter.UNIT_VAULT
            )
        )
        assertEquals(1, unitOnly.leases.size)
        assertEquals("scan:doc_unit_1", unitOnly.leases.first().key)

        val searchPersonal = buildCategorizedVaultState(
            documents = listOf(accountDoc, unitDoc),
            searchQuery = "Personal Storage"
        )
        assertEquals(1, searchPersonal.leases.size)
        assertEquals("scan:doc_acct_1", searchPersonal.leases.first().key)
    }

    @Test
    fun `DocumentScannerModal displays ML Kit Smart Scan action in standalone account mode`() {
        composeTestRule.setContent {
            RentFlowTheme {
                DocumentScannerModal(
                    unitLabel = null,
                    scanOcrState = ScanOcrUiState.Idle,
                    onExtractWithAi = { _, _ -> },
                    onClearOcr = {},
                    onDismiss = {},
                    onConfirmScan = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("document_scanner_modal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_scanner_mlkit_scan_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithText("Smart Scan (ML Kit)", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Personal Account Storage", substring = true).assertIsDisplayed()
    }

    @Test
    fun `DocumentVaultDialog renders Account Vault docs and supports source filter chips without active lease`() {
        var scanClicked = false
        val accountReceipt = ScannedDocument(
            id = "acct_rcp_1",
            ownerUid = "user_1",
            storageScope = DocumentStorageScope.ACCOUNT_VAULT.name,
            ocrSource = DocumentOcrSource.ML_KIT.name,
            documentType = DocumentType.PAYMENT_RECEIPT.name,
            title = "M-Pesa Deposit Receipt",
            extractedReference = "UBK5512DEF",
            extractedAmountCents = 2_500_000L,
            pageImageRefs = listOf("data:image/jpeg;base64,abc"),
            aiExtracted = true,
            tenantVisible = false,
            createdAt = Timestamp(1_764_300_000L, 0)
        )
        val unitLease = ScannedDocument(
            id = "unit_lse_1",
            orgId = "org_1",
            propertyId = "prop_1",
            propertyName = "Westlands Court",
            unitId = "u_1",
            unitNumber = "C3",
            ownerUid = "owner_1",
            storageScope = DocumentStorageScope.UNIT_VAULT.name,
            ocrSource = DocumentOcrSource.NONE.name,
            documentType = DocumentType.LEASE_AGREEMENT.name,
            title = "Westlands Lease Addendum",
            pageImageRefs = listOf("data:image/jpeg;base64,xyz"),
            tenantVisible = true,
            createdAt = Timestamp(1_764_300_000L, 0)
        )

        composeTestRule.setContent {
            RentFlowTheme {
                DocumentVaultDialog(
                    title = "My Document Vault",
                    subtitle = "Personal Account Storage",
                    documents = listOf(accountReceipt, unitLease),
                    canUpload = true,
                    canDeleteDoc = { true },
                    canToggleTenantVisibility = false,
                    isBusy = false,
                    initialTab = DocumentVaultTab.RECEIPTS,
                    onScanNewDocument = { scanClicked = true },
                    onToggleTenantVisibility = { _, _ -> },
                    onDeleteDocument = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("document_vault_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("scanned_document_card_acct_rcp_1").assertIsDisplayed()
        assertEquals(
            2,
            composeTestRule.onAllNodes(androidx.compose.ui.test.hasText("Personal Account Storage", substring = true))
                .fetchSemanticsNodes().size
        )
        composeTestRule.onNodeWithText("ML Kit OCR").assertIsDisplayed()

        composeTestRule.onNodeWithTag("doc_vault_filter_chips_row")
            .performScrollToNode(hasTestTag(VaultSourceFilter.ACCOUNT_VAULT.testTag))
        composeTestRule.onNodeWithTag(VaultSourceFilter.ACCOUNT_VAULT.testTag).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("scanned_document_card_acct_rcp_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("scanned_document_card_unit_lse_1").assertDoesNotExist()

        composeTestRule.onNodeWithTag("doc_vault_scan_button").performClick()
        assertTrue(scanClicked)
    }
}
