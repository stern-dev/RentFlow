package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.Announcement
import com.example.domain.model.AnnotationColor
import com.example.domain.model.AnnotationType
import com.example.domain.model.DocumentAnnotation
import com.example.domain.model.DocumentType
import com.example.domain.model.Lease
import com.example.domain.model.Payment
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PaymentStatus
import com.example.domain.model.ScannedDocument
import com.example.ui.components.DocumentPreviewRenderState
import com.example.ui.components.NormalizedRect
import com.example.ui.components.TenantDocumentPreviewSheet
import com.example.ui.components.TenantPreviewDocument
import com.example.ui.components.annotationTarget
import com.example.ui.components.buildBatchMoveUpdates
import com.example.ui.components.computeClampedGroupMove
import com.example.ui.components.normalizedBounds
import com.example.ui.components.supportsAnnotations
import com.example.ui.theme.RentFlowTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class LeaseAnnotationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleLease = Lease(
        id = "lease_ann_ui_1",
        orgId = "org_ui_1",
        propertyId = "prop_ui_1",
        propertyName = "Kilimani Heights",
        unitId = "unit_ui_1",
        unitNumber = "A12",
        tenantUid = "tenant_uid_1",
        tenantName = "Grace Wanjiku",
        tenantPhone = "+254712345678",
        rentCents = 4_500_000L,
        depositCents = 4_500_000L,
        dueDayOfMonth = 5L,
        startDateEpochMs = 1_750_000_000_000L,
        endDateEpochMs = 1_781_536_000_000L,
        termsSummary = "Rent is due by the 5th of every month."
    )

    private val sampleScannedLease = ScannedDocument(
        id = "scan_lease_ui_1",
        orgId = "org_ui_1",
        propertyId = "prop_ui_1",
        propertyName = "Kilimani Heights",
        unitId = "unit_ui_1",
        unitNumber = "A12",
        leaseId = "lease_ann_ui_1",
        documentType = DocumentType.LEASE_AGREEMENT.name,
        title = "Signed Tenancy Contract",
        pageImageRefs = listOf("data:image/jpeg;base64,abc")
    )

    private val sampleScannedReceipt = ScannedDocument(
        id = "scan_receipt_ui_1",
        orgId = "org_ui_1",
        propertyId = "prop_ui_1",
        unitId = "unit_ui_1",
        documentType = DocumentType.PAYMENT_RECEIPT.name,
        title = "M-Pesa Receipt",
        pageImageRefs = listOf("data:image/jpeg;base64,abc")
    )

    private val sampleNotice = Announcement(
        id = "ann_ui_1",
        orgId = "org_ui_1",
        propertyId = "prop_ui_1",
        propertyName = "Kilimani Heights",
        title = "Water Tank Servicing",
        body = "Saturday 9am to 2pm."
    )

    private val samplePayment = Payment(
        id = "pay_ui_1",
        orgId = "org_ui_1",
        propertyId = "prop_ui_1",
        unitId = "unit_ui_1",
        leaseId = "lease_ann_ui_1",
        propertyName = "Kilimani Heights",
        unitNumber = "A12",
        amountCents = 4_500_000L,
        method = PaymentMethod.MPESA.name,
        referenceCode = "UBK9M12P88",
        status = PaymentStatus.VERIFIED.name
    )

    @Test
    fun `annotation target resolves for all vault document types and clamps coordinates`() {
        val leaseDoc = TenantPreviewDocument.TenancyLease(sampleLease)
        val scannedLeaseDoc = TenantPreviewDocument.VaultDoc(sampleScannedLease)
        val scannedReceiptDoc = TenantPreviewDocument.VaultDoc(sampleScannedReceipt)
        val receiptDoc = TenantPreviewDocument.PaymentReceipt(payment = samplePayment)
        val noticeDoc = TenantPreviewDocument.PropertyNotice(sampleNotice)

        assertTrue(leaseDoc.supportsAnnotations)
        assertEquals("lease_ann_ui_1", leaseDoc.annotationTarget?.documentId)
        assertEquals(DocumentAnnotation.SOURCE_LEASE, leaseDoc.annotationTarget?.documentSource)

        assertTrue(scannedLeaseDoc.supportsAnnotations)
        assertEquals("scan_lease_ui_1", scannedLeaseDoc.annotationTarget?.documentId)
        assertEquals(DocumentAnnotation.SOURCE_SCANNED_DOCUMENT, scannedLeaseDoc.annotationTarget?.documentSource)
        assertEquals("lease_ann_ui_1", scannedLeaseDoc.annotationTarget?.leaseId)

        assertTrue(scannedReceiptDoc.supportsAnnotations)
        assertEquals("scan_receipt_ui_1", scannedReceiptDoc.annotationTarget?.documentId)
        assertEquals(DocumentAnnotation.SOURCE_SCANNED_DOCUMENT, scannedReceiptDoc.annotationTarget?.documentSource)

        assertTrue(receiptDoc.supportsAnnotations)
        assertEquals("pay_ui_1", receiptDoc.annotationTarget?.documentId)
        assertEquals(DocumentAnnotation.SOURCE_PAYMENT, receiptDoc.annotationTarget?.documentSource)
        assertEquals("unit_ui_1", receiptDoc.annotationTarget?.unitId)

        assertTrue(noticeDoc.supportsAnnotations)
        assertEquals("ann_ui_1", noticeDoc.annotationTarget?.documentId)
        assertEquals(DocumentAnnotation.SOURCE_ANNOUNCEMENT, noticeDoc.annotationTarget?.documentSource)
        assertEquals("", noticeDoc.annotationTarget?.unitId)
        assertEquals("", noticeDoc.annotationTarget?.leaseId)

        val emptyNoticeDoc = TenantPreviewDocument.PropertyNotice(Announcement(id = ""))
        assertFalse(emptyNoticeDoc.supportsAnnotations)
        assertNull(emptyNoticeDoc.annotationTarget)

        val clampedMap = DocumentAnnotation(
            documentId = "lease_ann_ui_1",
            documentSource = DocumentAnnotation.SOURCE_LEASE,
            leaseId = "lease_ann_ui_1",
            orgId = "org_ui_1",
            propertyId = "prop_ui_1",
            unitId = "unit_ui_1",
            authorUid = "tenant_uid_1",
            authorName = "   ",
            type = AnnotationType.HIGHLIGHT.name,
            color = AnnotationColor.COBALT.name,
            pageIndex = -3,
            normalizedX = -0.4,
            normalizedY = 1.7,
            normalizedWidth = 0.0001,
            normalizedHeight = 2.0,
            noteText = "  Due day reminder  ",
            highlightedText = "   "
        ).toCreateMap()

        assertEquals(0, clampedMap["pageIndex"])
        assertEquals(0.0, clampedMap["normalizedX"])
        assertEquals(1.0, clampedMap["normalizedY"])
        assertEquals(DocumentAnnotation.MIN_BOX_SIZE, clampedMap["normalizedWidth"])
        assertEquals(1.0, clampedMap["normalizedHeight"])
        assertEquals("Tenant", clampedMap["authorName"])
        assertEquals("Due day reminder", clampedMap["noteText"])
        assertFalse(clampedMap.containsKey("highlightedText"))
        assertNotNull(clampedMap["createdAt"])
        assertNotNull(clampedMap["updatedAt"])
    }

    @Test
    fun `batch group move clamping preserves relative spacing and lasso rect intersects bounds`() {
        val highlight = DocumentAnnotation(
            id = "h1",
            type = AnnotationType.HIGHLIGHT.name,
            normalizedX = 0.20,
            normalizedY = 0.30,
            normalizedWidth = 0.40,
            normalizedHeight = 0.05
        )
        val sticky = DocumentAnnotation(
            id = "s1",
            type = AnnotationType.STICKY_NOTE.name,
            normalizedX = 0.80,
            normalizedY = 0.50,
            normalizedWidth = DocumentAnnotation.DEFAULT_STICKY_SIZE,
            normalizedHeight = DocumentAnnotation.DEFAULT_STICKY_SIZE
        )

        // Sticky note is at 0.80 (max center 0.95 -> max dx 0.15); highlight max dx is 0.40.
        // Group move by +0.30 X must clamp both by +0.15 so relative spacing stays identical.
        val (dx, dy) = computeClampedGroupMove(listOf(highlight, sticky), rawDeltaX = 0.30, rawDeltaY = 0.10)
        assertEquals(0.15, dx, 1e-4)
        assertEquals(0.10, dy, 1e-4)

        val updates = buildBatchMoveUpdates(listOf(highlight, sticky), rawDeltaX = 0.30, rawDeltaY = 0.10)
        assertEquals(2, updates.size)
        assertEquals(0.35, updates[0].normalizedX, 1e-4)
        assertEquals(0.40, updates[0].normalizedY, 1e-4)
        assertEquals(0.95, updates[1].normalizedX, 1e-4)
        assertEquals(0.60, updates[1].normalizedY, 1e-4)

        val lasso = NormalizedRect(left = 0.15, top = 0.28, right = 0.82, bottom = 0.52)
        assertTrue(highlight.normalizedBounds().intersects(lasso))
        assertTrue(sticky.normalizedBounds().intersects(lasso))
        assertFalse(
            highlight.normalizedBounds().intersects(
                NormalizedRect(left = 0.70, top = 0.70, right = 0.90, bottom = 0.90)
            )
        )
    }

    @Test
    fun `notice preview exposes floating bottom annotation toolbar and supports highlights`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempFile = File(context.cacheDir, "notice_annot.pdf").apply { writeText("%PDF-1.4") }
        val fakePage = Bitmap.createBitmap(240, 340, Bitmap.Config.ARGB_8888).asImageBitmap()
        val annotations = mutableStateListOf<DocumentAnnotation>()

        composeTestRule.setContent {
            RentFlowTheme {
                TenantDocumentPreviewSheet(
                    document = TenantPreviewDocument.PropertyNotice(sampleNotice),
                    annotations = annotations,
                    authorUid = "tenant_uid_1",
                    authorName = "Grace Wanjiku",
                    onDismiss = {},
                    onCreateAnnotation = { created ->
                        annotations.add(created.copy(id = "notice_ann_${annotations.size + 1}"))
                    },
                    customPdfPreparer = {
                        Result.success(DocumentPreviewRenderState.Ready(pdfFile = tempFile, pageCount = 1))
                    },
                    customPageRenderer = { _, _ -> fakePage }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_preview_page_card_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_preview_annotation_toolbar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_preview_toggle_annotations_visibility").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_preview_annotation_overlay").assertIsDisplayed()

        composeTestRule.onNodeWithTag("doc_preview_tool_highlight").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_preview_color_rose").performClick()
        composeTestRule.onNodeWithTag("doc_preview_annotation_overlay").performTouchInput {
            swipe(
                start = Offset(width * 0.2f, height * 0.3f),
                end = Offset(width * 0.7f, height * 0.35f)
            )
        }
        composeTestRule.waitForIdle()

        assertEquals(1, annotations.size)
        assertEquals(sampleNotice.id, annotations.first().documentId)
        assertEquals(DocumentAnnotation.SOURCE_ANNOUNCEMENT, annotations.first().documentSource)
        assertEquals(AnnotationColor.ROSE, annotations.first().colorEnum())
        composeTestRule.onNodeWithTag("doc_preview_highlight_${annotations.first().id}").assertIsDisplayed()
    }

    @Test
    fun `lease preview supports floating bottom toolbar, highlights, sticky notes, show-hide toggle, and fullscreen`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempFile = File(context.cacheDir, "lease_annot_test.pdf").apply { writeText("%PDF-1.4") }
        val fakePage = Bitmap.createBitmap(240, 340, Bitmap.Config.ARGB_8888).asImageBitmap()

        val annotations = mutableStateListOf(
            DocumentAnnotation(
                id = "existing_page2_note",
                documentId = sampleLease.id,
                documentSource = DocumentAnnotation.SOURCE_LEASE,
                leaseId = sampleLease.id,
                orgId = sampleLease.orgId,
                propertyId = sampleLease.propertyId,
                unitId = sampleLease.unitId,
                authorUid = sampleLease.tenantUid,
                authorName = sampleLease.tenantName,
                type = AnnotationType.STICKY_NOTE.name,
                color = AnnotationColor.EMERALD.name,
                pageIndex = 1,
                normalizedX = 0.5,
                normalizedY = 0.4,
                normalizedWidth = DocumentAnnotation.DEFAULT_STICKY_SIZE,
                normalizedHeight = DocumentAnnotation.DEFAULT_STICKY_SIZE,
                noteText = "Check signature witness on page 2"
            )
        )
        var nextId = 1

        composeTestRule.setContent {
            RentFlowTheme {
                TenantDocumentPreviewSheet(
                    document = TenantPreviewDocument.TenancyLease(sampleLease),
                    annotations = annotations,
                    authorUid = sampleLease.tenantUid,
                    authorName = sampleLease.tenantName,
                    onCreateAnnotation = { created ->
                        annotations.add(created.copy(id = "ann_${nextId++}"))
                    },
                    onUpdateAnnotation = { existing, noteText, color, excerpt, visibility, _ ->
                        val idx = annotations.indexOfFirst { it.id == existing.id }
                        if (idx >= 0) {
                            annotations[idx] = existing.copy(
                                noteText = noteText,
                                color = color.name,
                                highlightedText = excerpt,
                                visibility = visibility.name
                            )
                        }
                    },
                    onDeleteAnnotation = { target ->
                        annotations.removeAll { it.id == target.id }
                    },
                    onDismiss = {},
                    customPdfPreparer = {
                        Result.success(DocumentPreviewRenderState.Ready(pdfFile = tempFile, pageCount = 2))
                    },
                    customPageRenderer = { _, _ -> fakePage }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_preview_annotation_toolbar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_preview_toggle_annotations_visibility").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_preview_annotations_list_button").assertTextContains("Notes (1)")

        // 1. Activate Highlight tool and drag across page 1 to create a highlight associated with lease ID
        composeTestRule.onNodeWithTag("doc_preview_tool_highlight").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_preview_annot_mode_hint").assertIsDisplayed()

        composeTestRule.onNodeWithTag("doc_preview_annotation_overlay").performTouchInput {
            swipe(
                start = Offset(width * 0.15f, height * 0.25f),
                end = Offset(width * 0.65f, height * 0.30f)
            )
        }
        composeTestRule.waitForIdle()

        val createdHighlight = annotations.firstOrNull { it.typeEnum() == AnnotationType.HIGHLIGHT }
        assertNotNull(createdHighlight)
        assertEquals(sampleLease.id, createdHighlight?.documentId)
        assertEquals(DocumentAnnotation.SOURCE_LEASE, createdHighlight?.documentSource)
        assertEquals(0, createdHighlight?.pageIndex)
        composeTestRule.onNodeWithTag("doc_preview_highlight_${createdHighlight!!.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_preview_annotations_list_button").assertTextContains("Notes (2)")

        // 2. Switch to Sticky Note tool, select Cobalt color, tap page to place sticky note
        composeTestRule.onNodeWithTag("doc_preview_color_cobalt").performClick()
        composeTestRule.onNodeWithTag("doc_preview_tool_sticky_note").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("doc_preview_annotation_overlay").performTouchInput {
            click(Offset(width * 0.65f, height * 0.55f))
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("doc_preview_annotation_editor_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_preview_annotation_note_input")
            .performTextInput("Confirm water meter deposit receipt")
        composeTestRule.onNodeWithTag("doc_preview_save_annotation_button").performClick()
        composeTestRule.waitForIdle()

        val createdSticky = annotations.firstOrNull {
            it.typeEnum() == AnnotationType.STICKY_NOTE && it.pageIndex == 0
        }
        assertNotNull(createdSticky)
        assertEquals(AnnotationColor.COBALT, createdSticky?.colorEnum())
        assertEquals("Confirm water meter deposit receipt", createdSticky?.noteText)
        assertEquals(sampleLease.id, createdSticky?.documentId)
        composeTestRule.onNodeWithTag("doc_preview_sticky_${createdSticky!!.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_preview_annotations_list_button").assertTextContains("Notes (3)")

        // 3. Toggle annotations visibility off -> overlays hide while toolbar stays visible, then toggle back on
        composeTestRule.onNodeWithTag("doc_preview_toggle_annotations_visibility").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_preview_annotation_toolbar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_preview_annotations_hidden_pill").assertIsDisplayed()
        composeTestRule.onAllNodesWithTag("doc_preview_highlight_${createdHighlight.id}").assertCountEquals(0)
        composeTestRule.onAllNodesWithTag("doc_preview_sticky_${createdSticky.id}").assertCountEquals(0)

        composeTestRule.onNodeWithTag("doc_preview_toggle_annotations_visibility").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithTag("doc_preview_annotations_hidden_pill").assertCountEquals(0)
        composeTestRule.onNodeWithTag("doc_preview_highlight_${createdHighlight.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_preview_sticky_${createdSticky.id}").assertIsDisplayed()

        // 4. Tap sticky note pin to edit text, then save
        composeTestRule.onNodeWithTag("doc_preview_sticky_${createdSticky.id}").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_preview_annotation_note_input")
            .performTextReplacement("Confirmed meter deposit with caretaker")
        composeTestRule.onNodeWithTag("doc_preview_save_annotation_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(
            "Confirmed meter deposit with caretaker",
            annotations.first { it.id == createdSticky.id }.noteText
        )

        // 5. Open annotations list, jump to page 2 by tapping existing page-2 note row
        composeTestRule.onNodeWithTag("doc_preview_annotations_list_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_preview_annotations_list_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_preview_annotation_row_existing_page2_note").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_preview_page_indicator").assertTextContains("2 / 2")
        composeTestRule.onNodeWithTag("doc_preview_sticky_existing_page2_note").assertIsDisplayed()

        // 6. Switch to fullscreen mode and delete the page-2 sticky note via editor dialog
        composeTestRule.onNodeWithTag("doc_preview_fullscreen_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_preview_fullscreen_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_preview_annotation_toolbar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_preview_sticky_existing_page2_note").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_preview_delete_annotation_button").performClick()
        composeTestRule.waitForIdle()

        assertFalse(annotations.any { it.id == "existing_page2_note" })
        composeTestRule.onNodeWithTag("doc_preview_annotations_list_button").assertTextContains("Notes (2)")
    }

    @Test
    fun `select tool supports lasso selection, group drag move, batch recolor, and batch delete on canvas`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempFile = File(context.cacheDir, "lease_batch_canvas.pdf").apply { writeText("%PDF-1.4") }
        val fakePage = Bitmap.createBitmap(240, 340, Bitmap.Config.ARGB_8888).asImageBitmap()

        val annotations = mutableStateListOf(
            DocumentAnnotation(
                id = "batch_hl_1",
                documentId = sampleLease.id,
                documentSource = DocumentAnnotation.SOURCE_LEASE,
                leaseId = sampleLease.id,
                orgId = sampleLease.orgId,
                propertyId = sampleLease.propertyId,
                unitId = sampleLease.unitId,
                authorUid = sampleLease.tenantUid,
                authorName = sampleLease.tenantName,
                type = AnnotationType.HIGHLIGHT.name,
                color = AnnotationColor.AMBER.name,
                pageIndex = 0,
                normalizedX = 0.20,
                normalizedY = 0.25,
                normalizedWidth = 0.35,
                normalizedHeight = 0.06,
                noteText = "Clause 1"
            ),
            DocumentAnnotation(
                id = "batch_note_1",
                documentId = sampleLease.id,
                documentSource = DocumentAnnotation.SOURCE_LEASE,
                leaseId = sampleLease.id,
                orgId = sampleLease.orgId,
                propertyId = sampleLease.propertyId,
                unitId = sampleLease.unitId,
                authorUid = sampleLease.tenantUid,
                authorName = sampleLease.tenantName,
                type = AnnotationType.STICKY_NOTE.name,
                color = AnnotationColor.COBALT.name,
                pageIndex = 0,
                normalizedX = 0.45,
                normalizedY = 0.45,
                normalizedWidth = DocumentAnnotation.DEFAULT_STICKY_SIZE,
                normalizedHeight = DocumentAnnotation.DEFAULT_STICKY_SIZE,
                noteText = "Check breaker box"
            ),
            DocumentAnnotation(
                id = "batch_page2_note",
                documentId = sampleLease.id,
                documentSource = DocumentAnnotation.SOURCE_LEASE,
                leaseId = sampleLease.id,
                orgId = sampleLease.orgId,
                propertyId = sampleLease.propertyId,
                unitId = sampleLease.unitId,
                authorUid = sampleLease.tenantUid,
                authorName = sampleLease.tenantName,
                type = AnnotationType.STICKY_NOTE.name,
                color = AnnotationColor.AMBER.name,
                pageIndex = 1,
                normalizedX = 0.30,
                normalizedY = 0.30,
                normalizedWidth = DocumentAnnotation.DEFAULT_STICKY_SIZE,
                normalizedHeight = DocumentAnnotation.DEFAULT_STICKY_SIZE,
                noteText = "Page 2 stays untouched"
            )
        )

        composeTestRule.setContent {
            RentFlowTheme {
                TenantDocumentPreviewSheet(
                    document = TenantPreviewDocument.TenancyLease(sampleLease),
                    annotations = annotations,
                    authorUid = sampleLease.tenantUid,
                    authorName = sampleLease.tenantName,
                    onCreateAnnotation = {},
                    onBatchMoveAnnotations = { moves ->
                        moves.forEach { move ->
                            val idx = annotations.indexOfFirst { it.id == move.annotation.id }
                            if (idx >= 0) {
                                annotations[idx] = annotations[idx].copy(
                                    normalizedX = move.normalizedX,
                                    normalizedY = move.normalizedY
                                )
                            }
                        }
                    },
                    onBatchRecolorAnnotations = { targets, color ->
                        val targetIds = targets.map { it.id }.toSet()
                        for (i in annotations.indices) {
                            if (annotations[i].id in targetIds) {
                                annotations[i] = annotations[i].copy(color = color.name)
                            }
                        }
                    },
                    onBatchDeleteAnnotations = { targets ->
                        val targetIds = targets.map { it.id }.toSet()
                        annotations.removeAll { it.id in targetIds }
                    },
                    onDismiss = {},
                    customPdfPreparer = {
                        Result.success(DocumentPreviewRenderState.Ready(pdfFile = tempFile, pageCount = 2))
                    },
                    customPageRenderer = { _, _ -> fakePage }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_preview_tool_select").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_preview_annot_mode_hint").assertIsDisplayed()

        // 1. Drag lasso from empty top-left (0.08, 0.15) across both page-1 annotations to (0.65, 0.55)
        composeTestRule.onNodeWithTag("doc_preview_annotation_overlay").performTouchInput {
            swipe(
                start = Offset(width * 0.08f, height * 0.15f),
                end = Offset(width * 0.65f, height * 0.55f)
            )
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("doc_preview_batch_action_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_preview_batch_count").assertTextContains("2 selected")
        composeTestRule.onNodeWithTag("doc_preview_selected_badge_batch_hl_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_preview_selected_badge_batch_note_1").assertIsDisplayed()

        // 2. Drag selected sticky note at (0.45, 0.45) to (0.60, 0.60) -> moves both selected items together
        val origHlX = annotations.first { it.id == "batch_hl_1" }.normalizedX
        val origHlY = annotations.first { it.id == "batch_hl_1" }.normalizedY
        val origNoteX = annotations.first { it.id == "batch_note_1" }.normalizedX
        val origNoteY = annotations.first { it.id == "batch_note_1" }.normalizedY

        composeTestRule.onNodeWithTag("doc_preview_annotation_overlay").performTouchInput {
            swipe(
                start = Offset(width * 0.45f, height * 0.45f),
                end = Offset(width * 0.60f, height * 0.60f)
            )
        }
        composeTestRule.waitForIdle()

        val movedHl = annotations.first { it.id == "batch_hl_1" }
        val movedNote = annotations.first { it.id == "batch_note_1" }
        assertTrue(movedHl.normalizedX > origHlX + 0.05)
        assertTrue(movedHl.normalizedY > origHlY + 0.05)
        assertTrue(movedNote.normalizedX > origNoteX + 0.05)
        assertTrue(movedNote.normalizedY > origNoteY + 0.05)
        // Relative delta between both moved items stays equal
        assertEquals(movedHl.normalizedX - origHlX, movedNote.normalizedX - origNoteX, 1e-4)
        assertEquals(movedHl.normalizedY - origHlY, movedNote.normalizedY - origNoteY, 1e-4)

        // 3. Batch recolor selected annotations to Rose
        composeTestRule.onNodeWithTag("doc_preview_batch_color_rose").performClick()
        composeTestRule.waitForIdle()
        assertEquals(AnnotationColor.ROSE, annotations.first { it.id == "batch_hl_1" }.colorEnum())
        assertEquals(AnnotationColor.ROSE, annotations.first { it.id == "batch_note_1" }.colorEnum())
        // Page 2 item was not selected and remains Amber
        assertEquals(AnnotationColor.AMBER, annotations.first { it.id == "batch_page2_note" }.colorEnum())

        // 4. Batch delete selected annotations via confirmation dialog
        composeTestRule.onNodeWithTag("doc_preview_batch_delete_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_preview_batch_delete_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_preview_confirm_batch_delete_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, annotations.size)
        assertEquals("batch_page2_note", annotations.single().id)
        composeTestRule.onNodeWithTag("doc_preview_annotations_list_button").assertTextContains("Notes (1)")
    }

    @Test
    fun `notes list modal supports cross-page batch selection, recolor, and delete`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempFile = File(context.cacheDir, "lease_batch_list.pdf").apply { writeText("%PDF-1.4") }
        val fakePage = Bitmap.createBitmap(240, 340, Bitmap.Config.ARGB_8888).asImageBitmap()

        val annotations = mutableStateListOf(
            DocumentAnnotation(
                id = "p1_hl",
                documentId = sampleLease.id,
                documentSource = DocumentAnnotation.SOURCE_LEASE,
                leaseId = sampleLease.id,
                orgId = sampleLease.orgId,
                propertyId = sampleLease.propertyId,
                unitId = sampleLease.unitId,
                authorUid = sampleLease.tenantUid,
                authorName = sampleLease.tenantName,
                type = AnnotationType.HIGHLIGHT.name,
                color = AnnotationColor.AMBER.name,
                pageIndex = 0,
                normalizedX = 0.2,
                normalizedY = 0.2,
                normalizedWidth = 0.3,
                normalizedHeight = 0.05,
                noteText = "Page 1 clause"
            ),
            DocumentAnnotation(
                id = "p2_note",
                documentId = sampleLease.id,
                documentSource = DocumentAnnotation.SOURCE_LEASE,
                leaseId = sampleLease.id,
                orgId = sampleLease.orgId,
                propertyId = sampleLease.propertyId,
                unitId = sampleLease.unitId,
                authorUid = sampleLease.tenantUid,
                authorName = sampleLease.tenantName,
                type = AnnotationType.STICKY_NOTE.name,
                color = AnnotationColor.COBALT.name,
                pageIndex = 1,
                normalizedX = 0.5,
                normalizedY = 0.4,
                normalizedWidth = DocumentAnnotation.DEFAULT_STICKY_SIZE,
                normalizedHeight = DocumentAnnotation.DEFAULT_STICKY_SIZE,
                noteText = "Page 2 signature note"
            )
        )

        composeTestRule.setContent {
            RentFlowTheme {
                TenantDocumentPreviewSheet(
                    document = TenantPreviewDocument.TenancyLease(sampleLease),
                    annotations = annotations,
                    authorUid = sampleLease.tenantUid,
                    authorName = sampleLease.tenantName,
                    onCreateAnnotation = {},
                    onBatchRecolorAnnotations = { targets, color ->
                        val targetIds = targets.map { it.id }.toSet()
                        for (i in annotations.indices) {
                            if (annotations[i].id in targetIds) {
                                annotations[i] = annotations[i].copy(color = color.name)
                            }
                        }
                    },
                    onBatchDeleteAnnotations = { targets ->
                        val targetIds = targets.map { it.id }.toSet()
                        annotations.removeAll { it.id in targetIds }
                    },
                    onDismiss = {},
                    customPdfPreparer = {
                        Result.success(DocumentPreviewRenderState.Ready(pdfFile = tempFile, pageCount = 2))
                    },
                    customPageRenderer = { _, _ -> fakePage }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_preview_annotations_list_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_preview_annotations_list_dialog").assertIsDisplayed()

        // Enter list select mode and select all across pages
        composeTestRule.onNodeWithTag("doc_preview_list_select_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_preview_list_select_all").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("doc_preview_list_batch_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_preview_list_batch_count").assertTextContains("2 selected")

        // Recolor all selected annotations across page 1 & page 2 to Emerald
        composeTestRule.onNodeWithTag("doc_preview_list_batch_color_emerald").performClick()
        composeTestRule.waitForIdle()
        assertTrue(annotations.all { it.colorEnum() == AnnotationColor.EMERALD })

        // Delete all selected annotations across pages via confirmation dialog
        composeTestRule.onNodeWithTag("doc_preview_list_batch_delete").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_preview_confirm_batch_delete_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue(annotations.isEmpty())
        composeTestRule.onNodeWithTag("doc_preview_annotations_empty_state").assertIsDisplayed()
    }
}
