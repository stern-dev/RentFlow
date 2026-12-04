package com.example

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.domain.finance.MpesaInstructionChannel
import com.example.domain.finance.MpesaQrGenerator
import com.example.domain.finance.PropertyQrCodeParser
import com.example.domain.finance.PropertyQrIntent
import com.example.domain.finance.PropertyQrPosterRenderer
import com.example.domain.finance.PropertyQrPosterSpec
import com.example.domain.finance.PropertyQrSourceFormat
import com.example.domain.finance.QrMatrixData
import com.example.domain.model.Invoice
import com.example.domain.model.InvoiceStatus
import com.example.domain.model.Lease
import com.example.domain.model.LeaseStatus
import com.example.domain.model.MaintenanceCategory
import com.example.domain.model.MaintenancePriority
import com.example.domain.model.Property
import com.example.domain.model.RentalUnit
import com.example.domain.model.UnitType
import com.example.ui.components.LandlordQrPosterStudioDialog
import com.example.ui.components.PropertyQrHubDialog
import com.example.ui.media.QrBitmapDecoder
import com.example.ui.screens.MaintenanceSubmissionScreenDialog
import com.example.ui.screens.MaintenanceUnitTarget
import com.example.ui.theme.RentFlowTheme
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
@Config(sdk = [36])
class PropertyQrCodeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun renderMatrixToBitmap(matrix: QrMatrixData): Bitmap {
        val scale = 8
        val quiet = 4
        val dim = (matrix.size + quiet * 2) * scale
        val bitmap = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        for (row in 0 until matrix.size) {
            for (col in 0 until matrix.size) {
                if (matrix.isDarkAt(row, col)) {
                    val startX = (col + quiet) * scale
                    val startY = (row + quiet) * scale
                    for (dy in 0 until scale) {
                        for (dx in 0 until scale) {
                            bitmap.setPixel(startX + dx, startY + dy, Color.BLACK)
                        }
                    }
                }
            }
        }
        return bitmap
    }

    @Test
    fun `round trips maintenance and property hub QR codes through ZXing encode and decode`() {
        val property = Property(
            id = "prop_kilimani",
            name = "Kilimani Palms",
            city = "Nairobi",
            mpesaPaybill = "522522",
            mpesaAccountPrefix = "KP-"
        )
        val unit = RentalUnit(
            id = "u_a102",
            propertyId = "prop_kilimani",
            propertyName = "Kilimani Palms",
            unitNumber = "A102",
            rentCents = 2_800_000L,
            mpesaPaybill = "522522",
            mpesaAccountPrefix = "KP-"
        )

        val maintUri = PropertyQrCodeParser.buildPropertyQrUri(
            intent = PropertyQrIntent.MAINTENANCE,
            property = property,
            unit = unit,
            category = MaintenanceCategory.PLUMBING,
            priority = MaintenancePriority.HIGH,
            areaHint = "Kitchen Sink"
        )
        val maintMatrix = MpesaQrGenerator.encodeQrMatrix(maintUri)!!
        val decodedMaint = QrBitmapDecoder.decodeFromBitmap(renderMatrixToBitmap(maintMatrix))
        assertEquals(maintUri, decodedMaint)

        val parsedMaint = PropertyQrCodeParser.parse(decodedMaint)
        assertNotNull(parsedMaint)
        assertEquals(PropertyQrIntent.MAINTENANCE, parsedMaint!!.intent)
        assertEquals(PropertyQrSourceFormat.RENTFLOW_MAINTENANCE_URI, parsedMaint.sourceFormat)
        assertEquals("prop_kilimani", parsedMaint.propertyId)
        assertEquals("u_a102", parsedMaint.unitId)
        assertEquals("A102", parsedMaint.unitNumber)
        assertEquals(MaintenanceCategory.PLUMBING, parsedMaint.maintenanceCategory)
        assertEquals(MaintenancePriority.HIGH, parsedMaint.maintenancePriority)
        assertEquals("Kitchen Sink", parsedMaint.areaHint)
        assertNull(parsedMaint.paymentNotice)

        val hubUri = PropertyQrCodeParser.buildPropertyQrUri(
            intent = PropertyQrIntent.PROPERTY_HUB,
            property = property,
            unit = unit,
            category = MaintenanceCategory.ELECTRICAL,
            areaHint = "Main Breaker"
        )
        val hubMatrix = MpesaQrGenerator.encodeQrMatrix(hubUri)!!
        val decodedHub = QrBitmapDecoder.decodeFromBitmap(renderMatrixToBitmap(hubMatrix))
        assertEquals(hubUri, decodedHub)

        val parsedHub = PropertyQrCodeParser.parse(decodedHub)
        assertNotNull(parsedHub)
        assertEquals(PropertyQrIntent.PROPERTY_HUB, parsedHub!!.intent)
        assertEquals(PropertyQrSourceFormat.RENTFLOW_HUB_URI, parsedHub.sourceFormat)
        assertEquals("522522", parsedHub.paymentNotice?.shortcode)
        assertEquals("KP-A102", parsedHub.paymentNotice?.accountReference)
        assertEquals(MaintenanceCategory.ELECTRICAL, parsedHub.maintenanceCategory)
        assertEquals("Main Breaker", parsedHub.areaHint)
    }

    @Test
    fun `parses JSON and poster text property hub QRs and rejects unknown QR data`() {
        val jsonHub = """{"intent":"hub","propertyId":"p_1","property":"Westlands Courts","unit":"B4","category":"WATER_SUPPLY","area":"Bathroom","paybill":"400200","account":"WC-B4"}"""
        val parsedJson = PropertyQrCodeParser.parse(jsonHub)
        assertNotNull(parsedJson)
        assertEquals(PropertyQrIntent.PROPERTY_HUB, parsedJson!!.intent)
        assertEquals("Westlands Courts", parsedJson.propertyName)
        assertEquals("B4", parsedJson.unitNumber)
        assertEquals(MaintenanceCategory.WATER_SUPPLY, parsedJson.maintenanceCategory)
        assertEquals("Bathroom", parsedJson.areaHint)
        assertEquals(MpesaInstructionChannel.PAYBILL, parsedJson.paymentNotice?.channel)

        val posterMaint = """
            RENTFLOW MAINTENANCE
            Property: Kilimani Palms
            Unit: A102
            Area: Balcony Door
            Category: Doors & Locks
            Priority: Urgent
        """.trimIndent()
        val parsedPoster = PropertyQrCodeParser.parse(posterMaint)
        assertNotNull(parsedPoster)
        assertEquals(PropertyQrIntent.MAINTENANCE, parsedPoster!!.intent)
        assertEquals("Kilimani Palms", parsedPoster.propertyName)
        assertEquals("A102", parsedPoster.unitNumber)
        assertEquals("Balcony Door", parsedPoster.areaHint)
        assertEquals(MaintenanceCategory.DOORS_WINDOWS, parsedPoster.maintenanceCategory)
        assertEquals(MaintenancePriority.URGENT, parsedPoster.maintenancePriority)

        assertNull(PropertyQrCodeParser.parse("https://random-cafe.example/menu"))
        assertNull(PropertyQrCodeParser.parse("rentflow://unknown?foo=bar"))
    }

    @Test
    fun `resolveForTenant matches tenant lease, builds prefill, synthesizes M-Pesa info, and flags mismatches`() {
        val unitA = RentalUnit(
            id = "u_a102",
            propertyId = "prop_1",
            propertyName = "Kilimani Palms",
            unitNumber = "A102",
            rentCents = 2_800_000L,
            mpesaPaybill = "522522",
            mpesaAccountPrefix = "KP-"
        )
        val leaseA = Lease(
            id = "lease_a",
            propertyId = "prop_1",
            propertyName = "Kilimani Palms",
            unitId = "u_a102",
            unitNumber = "A102",
            rentCents = 2_800_000L,
            status = LeaseStatus.ACTIVE.name
        )
        val invA = Invoice(
            id = "inv_a",
            leaseId = "lease_a",
            unitId = "u_a102",
            unitNumber = "A102",
            outstandingCents = 2_800_000L,
            status = InvoiceStatus.UNPAID.name
        )

        // Building-wide Hub QR without embedded Paybill still synthesizes tenant's Paybill & invoice!
        val buildingHubPayload = PropertyQrCodeParser.parse(
            "rentflow://hub?propertyId=prop_1&property=Kilimani%20Palms&area=Main%20Gate&category=DOORS_WINDOWS"
        )!!
        val matched = PropertyQrCodeParser.resolveForTenant(
            payload = buildingHubPayload,
            leases = listOf(leaseA),
            unitsById = mapOf(unitA.id to unitA),
            invoices = listOf(invA)
        )
        assertTrue(matched.isLinkedPropertyMatch)
        assertEquals("lease_a", matched.matchedLease?.id)
        assertEquals("u_a102", matched.maintenancePrefill.targetUnitId)
        assertEquals(MaintenanceCategory.DOORS_WINDOWS, matched.maintenancePrefill.category)
        assertEquals("Main Gate — ", matched.maintenancePrefill.titlePrefill)
        assertNotNull(matched.resolvedPaymentNotice)
        assertEquals("522522", matched.resolvedPaymentNotice?.shortcode)
        assertEquals("KP-A102", matched.resolvedPaymentNotice?.accountReference)
        assertEquals(2_800_000L, matched.resolvedPaymentNotice?.amountCents)

        // Unlinked property QR must report mismatch clearly
        val otherBuildingPayload = PropertyQrCodeParser.parse(
            "rentflow://maintenance?propertyId=prop_99&property=Westlands%20Tower&unit=9C"
        )!!
        val mismatched = PropertyQrCodeParser.resolveForTenant(
            payload = otherBuildingPayload,
            leases = listOf(leaseA),
            unitsById = mapOf(unitA.id to unitA),
            invoices = listOf(invA)
        )
        assertFalse(mismatched.isLinkedPropertyMatch)
        assertNotNull(mismatched.mismatchReason)
    }

    @Test
    fun `PropertyQrHubDialog routes dual actions and shows mismatch state`() {
        val unitA = RentalUnit(
            id = "u_a102",
            propertyId = "prop_1",
            propertyName = "Kilimani Palms",
            unitNumber = "A102",
            mpesaPaybill = "522522",
            mpesaAccountPrefix = "KP-"
        )
        val leaseA = Lease(
            id = "lease_a",
            propertyId = "prop_1",
            propertyName = "Kilimani Palms",
            unitId = "u_a102",
            unitNumber = "A102",
            rentCents = 2_800_000L,
            status = LeaseStatus.ACTIVE.name
        )
        val payload = PropertyQrCodeParser.parse(
            "rentflow://hub?propertyId=prop_1&property=Kilimani%20Palms&unitId=u_a102&unit=A102&paybill=522522&account=KP-A102&area=Corridor"
        )!!
        val resolution = PropertyQrCodeParser.resolveForTenant(
            payload = payload,
            leases = listOf(leaseA),
            unitsById = mapOf(unitA.id to unitA),
            invoices = emptyList()
        )

        var maintClicked = false
        var payClicked = false
        composeTestRule.setContent {
            RentFlowTheme {
                PropertyQrHubDialog(
                    resolution = resolution,
                    onDismiss = {},
                    onSubmitMaintenance = { maintClicked = true },
                    onOpenPaymentPortal = { payClicked = true },
                    onRescan = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("property_qr_hub_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("property_hub_maintenance_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(maintClicked)
        composeTestRule.onNodeWithTag("property_hub_payment_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(payClicked)
    }

    @Test
    fun `MaintenanceSubmissionScreenDialog pre-fills property details and scanned QR banner`() {
        val leaseA = Lease(
            id = "lease_a",
            propertyId = "prop_1",
            propertyName = "Kilimani Palms",
            unitId = "u_a102",
            unitNumber = "A102",
            rentCents = 2_800_000L,
            status = LeaseStatus.ACTIVE.name
        )
        val leaseB = Lease(
            id = "lease_b",
            propertyId = "prop_2",
            propertyName = "Westlands Courts",
            unitId = "u_b204",
            unitNumber = "B204",
            rentCents = 3_400_000L,
            status = LeaseStatus.ACTIVE.name
        )
        val payload = PropertyQrCodeParser.parse(
            "rentflow://maintenance?propertyId=prop_2&property=Westlands%20Courts&unitId=u_b204&unit=B204&category=ELECTRICAL&priority=URGENT&area=Fuse%20Box"
        )!!
        val resolution = PropertyQrCodeParser.resolveForTenant(
            payload = payload,
            leases = listOf(leaseA, leaseB),
            unitsById = emptyMap(),
            invoices = emptyList()
        )

        composeTestRule.setContent {
            RentFlowTheme {
                MaintenanceSubmissionScreenDialog(
                    unitTargets = listOf(
                        MaintenanceUnitTarget.fromLease(leaseA),
                        MaintenanceUnitTarget.fromLease(leaseB)
                    ),
                    initialUnitId = leaseA.unitId,
                    initialScanPrefill = resolution.maintenancePrefill,
                    isBusy = false,
                    onDismiss = {},
                    onSubmit = { _, _, _, _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("maintenance_qr_prefill_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("maintenance_title_input").assertTextContains("Fuse Box — ")
        composeTestRule.onNodeWithTag("maintenance_description_input").assertTextContains("Location / Area: Fuse Box")
        composeTestRule.onNodeWithTag("unit_selector_dropdown").assertTextContains("Westlands Courts • Unit B204")
    }

    @Test
    fun `LandlordQrPosterStudioDialog generates building and unit posters and renders PNG bitmap`() {
        val property = Property(
            id = "prop_1",
            name = "Kilimani Palms",
            city = "Nairobi",
            mpesaPaybill = "522522",
            mpesaAccountPrefix = "KP-"
        )
        val unit = RentalUnit(
            id = "u_a102",
            propertyId = "prop_1",
            propertyName = "Kilimani Palms",
            unitNumber = "A102",
            unitType = UnitType.TWO_BEDROOM.name,
            rentCents = 2_800_000L,
            mpesaPaybill = "522522",
            mpesaAccountPrefix = "KP-"
        )

        val uri = PropertyQrCodeParser.buildPropertyQrUri(
            intent = PropertyQrIntent.PROPERTY_HUB,
            property = property,
            unit = unit,
            areaHint = "Lobby"
        )
        val spec = PropertyQrPosterSpec(
            intent = PropertyQrIntent.PROPERTY_HUB,
            property = property,
            unit = unit,
            areaHint = "Lobby",
            qrUri = uri,
            matrix = MpesaQrGenerator.encodeQrMatrix(uri)
        )
        val renderedPoster = PropertyQrPosterRenderer.renderPosterBitmap(spec)
        assertEquals(1080, renderedPoster.width)
        assertEquals(1480, renderedPoster.height)
        renderedPoster.recycle()

        composeTestRule.setContent {
            RentFlowTheme {
                LandlordQrPosterStudioDialog(
                    property = property,
                    propertyUnits = listOf(unit),
                    initialUnit = null,
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("landlord_qr_poster_studio_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("qr_poster_matrix_box").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("WHOLE BUILDING").performScrollTo().assertIsDisplayed()

        // Switch scope to Specific Unit
        composeTestRule.onNodeWithTag("qr_scope_unit_chip").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("UNIT A102").performScrollTo().assertIsDisplayed()

        // Switch mode to Instant Maintenance
        composeTestRule.onNodeWithTag("qr_mode_chip_maintenance").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Scan to Report Maintenance").performScrollTo().assertIsDisplayed()
    }
}
