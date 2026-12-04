package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.domain.finance.CurrencyUtils
import com.example.domain.maintenance.UnitMaintenanceHistoryEngine
import com.example.domain.maintenance.UnitMaintenanceHistoryItem
import com.example.domain.maintenance.UnitMaintenanceOrigin
import com.example.domain.maintenance.UnitMaintenanceStatusFilter
import com.example.domain.model.MaintenanceCategory
import com.example.domain.model.MaintenancePriority
import com.example.domain.model.MaintenanceRequest
import com.example.domain.model.MaintenanceStatus
import com.example.domain.model.Property
import com.example.domain.model.RentalUnit
import com.example.domain.model.UnitMaintenanceLog
import com.example.domain.model.UnitType
import com.example.ui.components.PropertyUnitHistoryPickerDialog
import com.example.ui.components.UnitMaintenanceHistoryDialog
import com.example.ui.components.UnitMaintenanceHistorySummaryCard
import com.example.ui.theme.RentFlowTheme
import com.example.ui.viewmodel.UiState
import com.google.firebase.Timestamp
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
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UnitMaintenanceHistoryTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `toSanitizedUnitLog and sanitize helpers strip prior tenant PII and preserve completion dates`() {
        val reportedMs = 1_730_000_000_000L
        val completedMs = 1_730_500_000_000L
        val priorReq = MaintenanceRequest(
            id = "req_prior_1",
            orgId = "org_1",
            propertyId = "prop_1",
            propertyName = "Kilimani Palms",
            unitId = "unit_a102",
            unitNumber = "A102",
            tenantUid = "uid_wambui",
            tenantName = "Grace Wambui",
            title = "Bathroom Pipe Leak",
            description = "Reported by Grace Wambui in master bath.\n\n[Follow-up]: Water still dripping.",
            category = MaintenanceCategory.PLUMBING.name,
            priority = MaintenancePriority.HIGH.name,
            status = MaintenanceStatus.COMPLETED.name,
            assignedStaffUid = "staff_9",
            assignedStaffName = "Peter Plumber",
            repairCostCents = 450_000L,
            latestUpdateNote = "Tenant follow-up (Grace Wambui): Plumber replaced valve successfully.",
            imageRefs = listOf("data:image/jpeg;base64,abc123"),
            completedAtEpochMs = completedMs,
            createdAt = Timestamp(Date(reportedMs)),
            updatedAt = Timestamp(Date(completedMs))
        )

        val log = UnitMaintenanceHistoryEngine.toSanitizedUnitLog(priorReq)
        val createMap = log.toCreateMap()

        assertFalse(createMap.containsKey("tenantUid"))
        assertFalse(createMap.containsKey("tenantName"))
        assertFalse(createMap.containsKey("assignedStaffUid"))
        assertFalse(createMap.containsKey("imageRefs"))
        assertFalse(log.sanitizedSummary.contains("Wambui", ignoreCase = true))
        assertFalse(log.sanitizedSummary.contains("Grace", ignoreCase = true))
        assertFalse(log.resolutionNote.orEmpty().contains("Wambui", ignoreCase = true))
        assertTrue(log.resolutionNote.orEmpty().contains("Resident follow-up:"))
        assertEquals(completedMs, log.completedAtEpochMs)
        assertEquals(reportedMs, log.reportedAtEpochMs)

        // Open tickets never carry a completedAtEpochMs
        val openReq = priorReq.copy(
            id = "req_open_1",
            status = MaintenanceStatus.IN_PROGRESS.name,
            completedAtEpochMs = completedMs
        )
        assertNull(UnitMaintenanceHistoryEngine.resolveCompletedAtEpochMs(openReq))
    }

    @Test
    fun `buildTenantUnitHistory anonymizes prior tenancy logs while keeping full context on own tickets`() {
        val t1 = 1_731_000_000_000L
        val t2 = 1_732_000_000_000L
        val t3 = 1_733_000_000_000L

        val ownReq = MaintenanceRequest(
            id = "req_own_1",
            propertyId = "prop_1",
            propertyName = "Kilimani Palms",
            unitId = "unit_a102",
            unitNumber = "A102",
            tenantUid = "uid_current",
            tenantName = "Kevin Otieno",
            title = "Kitchen Socket Sparking",
            description = "Main cooker switch sparks when turned on.",
            category = MaintenanceCategory.ELECTRICAL.name,
            priority = MaintenancePriority.URGENT.name,
            status = MaintenanceStatus.IN_PROGRESS.name,
            assignedStaffName = "Tech Kamau",
            latestUpdateNote = "Electrician scheduled for today 2pm.",
            createdAt = Timestamp(Date(t2)),
            updatedAt = Timestamp(Date(t3))
        )
        // Duplicate sanitized log for own ticket should be deduplicated in favor of ownReq
        val ownSanitizedDuplicate = UnitMaintenanceHistoryEngine.toSanitizedUnitLog(ownReq)

        val priorLog = UnitMaintenanceLog(
            id = "req_prior_99",
            requestId = "req_prior_99",
            propertyId = "prop_1",
            propertyName = "Kilimani Palms",
            unitId = "unit_a102",
            unitNumber = "A102",
            title = "Repaired Living Room Lock",
            category = MaintenanceCategory.DOORS_WINDOWS.name,
            priority = MaintenancePriority.MEDIUM.name,
            status = MaintenanceStatus.COMPLETED.name,
            sanitizedSummary = "Deadbolt cylinder jammed after heavy rain.",
            resolutionNote = "Installed new brass cylinder and tested spare keys.",
            reportedAtEpochMs = t1,
            completedAtEpochMs = t2,
            updatedAtEpochMs = t2
        )

        val history = UnitMaintenanceHistoryEngine.buildTenantUnitHistory(
            unitId = "unit_a102",
            currentTenantUid = "uid_current",
            ownRequests = listOf(ownReq),
            sanitizedUnitLogs = listOf(ownSanitizedDuplicate, priorLog)
        )

        assertEquals(2, history.size)
        val currentItem = history.first { it.id == "req_own_1" }
        assertEquals(UnitMaintenanceOrigin.CURRENT_TENANT, currentItem.origin)
        assertEquals("Your Ticket", currentItem.submitterDisplayLabel)
        assertEquals("Tech Kamau", currentItem.assignedStaffName)

        val priorItem = history.first { it.id == "req_prior_99" }
        assertEquals(UnitMaintenanceOrigin.PRIOR_TENANCY, priorItem.origin)
        assertEquals("Prior Tenancy (Anonymized)", priorItem.submitterDisplayLabel)
        assertNull(priorItem.assignedStaffName)
        assertEquals(0L, priorItem.repairCostCents)
        assertEquals(t2, priorItem.completedAtEpochMs)

        val summary = UnitMaintenanceHistoryEngine.summarize(history)
        assertEquals(2, summary.totalCount)
        assertEquals(1, summary.inProgressCount)
        assertEquals(1, summary.completedCount)
        assertTrue(summary.hasAnonymizedPriorLogs)
        assertEquals(t2, summary.latestCompletedAtEpochMs)
    }

    @Test
    fun `buildLandlordUnitHistory retains tenant attribution, technician, cost, and filter counts`() {
        val completedMs = 1_734_000_000_000L
        val requests = listOf(
            MaintenanceRequest(
                id = "r1",
                unitId = "unit_a102",
                unitNumber = "A102",
                propertyId = "prop_1",
                propertyName = "Kilimani Palms",
                tenantUid = "uid_1",
                tenantName = "Grace Wambui",
                title = "Sink Trap Replacement",
                description = "Leaking P-trap under sink.",
                status = MaintenanceStatus.COMPLETED.name,
                assignedStaffName = "Fundi Joseph",
                repairCostCents = 250_000L,
                latestUpdateNote = "Replaced P-trap and sealed joints.",
                completedAtEpochMs = completedMs
            ),
            MaintenanceRequest(
                id = "r2",
                unitId = "unit_a102",
                unitNumber = "A102",
                propertyId = "prop_1",
                propertyName = "Kilimani Palms",
                tenantUid = "uid_2",
                tenantName = "Kevin Otieno",
                title = "Balcony Hinge Loose",
                description = "Needs realignment.",
                status = MaintenanceStatus.ASSIGNED.name
            ),
            MaintenanceRequest(
                id = "r3",
                unitId = "unit_a102",
                unitNumber = "A102",
                propertyId = "prop_1",
                propertyName = "Kilimani Palms",
                tenantUid = "uid_2",
                tenantName = "Kevin Otieno",
                title = "Duplicate Request",
                description = "Already handled in r2.",
                status = MaintenanceStatus.REJECTED.name,
                latestUpdateNote = "Merged with balcony ticket."
            )
        )

        val history = UnitMaintenanceHistoryEngine.buildLandlordUnitHistory(
            unitId = "unit_a102",
            allRequests = requests
        )
        assertEquals(3, history.size)
        val completedItem = history.first { it.id == "r1" }
        assertEquals(UnitMaintenanceOrigin.MANAGEMENT_VIEW, completedItem.origin)
        assertEquals("Logged by Grace Wambui", completedItem.submitterDisplayLabel)
        assertEquals("Fundi Joseph", completedItem.assignedStaffName)
        assertEquals(250_000L, completedItem.repairCostCents)

        assertEquals(1, UnitMaintenanceHistoryEngine.filterItems(history, UnitMaintenanceStatusFilter.OPEN).size)
        assertEquals(1, UnitMaintenanceHistoryEngine.filterItems(history, UnitMaintenanceStatusFilter.COMPLETED).size)
        assertEquals(1, UnitMaintenanceHistoryEngine.filterItems(history, UnitMaintenanceStatusFilter.REJECTED).size)
        assertEquals(0, UnitMaintenanceHistoryEngine.filterItems(history, UnitMaintenanceStatusFilter.IN_PROGRESS).size)
    }

    @Test
    fun `UnitMaintenanceHistorySummaryCard and Dialog display anonymized tenant logs, dates, notes, and filters`() {
        val reportedMs = 1_731_000_000_000L
        val completedMs = 1_732_500_000_000L
        val completedDateText = CurrencyUtils.formatDate(completedMs)

        val items = listOf(
            UnitMaintenanceHistoryItem(
                id = "own_1",
                unitId = "unit_a102",
                unitNumber = "A102",
                propertyId = "prop_1",
                propertyName = "Kilimani Palms",
                title = "Kitchen Breaker Tripping",
                summary = "Breaker trips whenever microwave runs.",
                category = MaintenanceCategory.ELECTRICAL,
                priority = MaintenancePriority.HIGH,
                status = MaintenanceStatus.IN_PROGRESS,
                resolutionNote = "Electrician ordered 20A replacement MCB.",
                reportedAtEpochMs = completedMs,
                completedAtEpochMs = null,
                updatedAtEpochMs = completedMs,
                origin = UnitMaintenanceOrigin.CURRENT_TENANT,
                submitterDisplayLabel = "Your Ticket"
            ),
            UnitMaintenanceHistoryItem(
                id = "prior_1",
                unitId = "unit_a102",
                unitNumber = "A102",
                propertyId = "prop_1",
                propertyName = "Kilimani Palms",
                title = "Shower Heater Thermostat Fixed",
                summary = "Water temperature fluctuating during morning use.",
                category = MaintenanceCategory.PLUMBING,
                priority = MaintenancePriority.MEDIUM,
                status = MaintenanceStatus.COMPLETED,
                resolutionNote = "Installed new Instant Shower thermostat and tested.",
                reportedAtEpochMs = reportedMs,
                completedAtEpochMs = completedMs,
                updatedAtEpochMs = completedMs,
                origin = UnitMaintenanceOrigin.PRIOR_TENANCY,
                submitterDisplayLabel = "Prior Tenancy (Anonymized)"
            )
        )
        val summary = UnitMaintenanceHistoryEngine.summarize(items)

        composeTestRule.setContent {
            var showDialog by remember { mutableStateOf(false) }
            RentFlowTheme {
                UnitMaintenanceHistorySummaryCard(
                    unitLabel = "Kilimani Palms • Unit A102",
                    summary = summary,
                    isTenantView = true,
                    onOpenHistory = { showDialog = true }
                )
                if (showDialog) {
                    UnitMaintenanceHistoryDialog(
                        propertyName = "Kilimani Palms",
                        unitNumber = "A102",
                        historyState = UiState.Success(items),
                        isTenantView = true,
                        onDismiss = { showDialog = false },
                        onReportNewIssue = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("unit_maintenance_history_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Includes anonymized repair logs from prior tenancies (no prior resident names).").assertIsDisplayed()
        composeTestRule.onNodeWithTag("open_unit_maintenance_history_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("unit_maintenance_history_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("unit_history_privacy_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Kitchen Breaker Tripping").assertIsDisplayed()
        composeTestRule.onNodeWithTag("unit_history_list").performScrollToNode(hasTestTag("unit_history_item_prior_1"))
        composeTestRule.onNodeWithTag("unit_history_item_prior_1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Prior Tenancy • Anonymized").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Completed: $completedDateText").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Resolution Note: Installed new Instant Shower thermostat and tested.").performScrollTo().assertIsDisplayed()

        // Filter down to Completed only
        composeTestRule.onNodeWithTag("unit_history_filter_completed").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("unit_history_item_prior_1").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("unit_history_item_own_1").assertDoesNotExist()

        // Filter to Rejected (0 items) -> shows empty filter reset button
        composeTestRule.onNodeWithTag("unit_history_filter_rejected").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("unit_history_filter_empty").assertIsDisplayed()
        composeTestRule.onNodeWithText("Show All Repairs").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("unit_history_list").performScrollToNode(hasTestTag("unit_history_item_own_1"))
        composeTestRule.onNodeWithText("Kitchen Breaker Tripping").assertIsDisplayed()
    }

    @Test
    fun `Landlord UnitMaintenanceHistoryDialog shows full attribution, technician, and repair cost`() {
        val completedMs = 1_732_500_000_000L
        val items = listOf(
            UnitMaintenanceHistoryItem(
                id = "m1",
                unitId = "unit_a102",
                unitNumber = "A102",
                propertyId = "prop_1",
                propertyName = "Kilimani Palms",
                title = "Replaced Kitchen Mixer Tap",
                summary = "Cold tap handle snapped.",
                category = MaintenanceCategory.PLUMBING,
                priority = MaintenancePriority.HIGH,
                status = MaintenanceStatus.COMPLETED,
                resolutionNote = "Fitted Cobra mixer tap with warranty.",
                reportedAtEpochMs = completedMs - 86_400_000L,
                completedAtEpochMs = completedMs,
                updatedAtEpochMs = completedMs,
                origin = UnitMaintenanceOrigin.MANAGEMENT_VIEW,
                submitterDisplayLabel = "Logged by Grace Wambui",
                assignedStaffName = "Fundi Joseph",
                repairCostCents = 650_000L
            )
        )

        composeTestRule.setContent {
            RentFlowTheme {
                UnitMaintenanceHistoryDialog(
                    propertyName = "Kilimani Palms",
                    unitNumber = "A102",
                    historyState = UiState.Success(items),
                    isTenantView = false,
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("unit_history_privacy_banner").assertDoesNotExist()
        composeTestRule.onNodeWithText("Plumbing • Logged by Grace Wambui").assertIsDisplayed()
        composeTestRule.onNodeWithText("Technician: Fundi Joseph").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Repair Cost: ${CurrencyUtils.formatKes(650_000L, true)}").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Resolution Note: Fitted Cobra mixer tap with warranty.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `PropertyUnitHistoryPickerDialog displays unit repair counts and selects unit`() {
        val completedMs = 1_732_500_000_000L
        val items = listOf(
            UnitMaintenanceHistoryItem(
                id = "m1",
                unitId = "unit_a102",
                unitNumber = "A102",
                propertyId = "prop_1",
                propertyName = "Kilimani Palms",
                title = "Replaced Kitchen Mixer Tap",
                summary = "Cold tap handle snapped.",
                category = MaintenanceCategory.PLUMBING,
                priority = MaintenancePriority.HIGH,
                status = MaintenanceStatus.COMPLETED,
                resolutionNote = "Fitted Cobra mixer tap with warranty.",
                reportedAtEpochMs = completedMs - 86_400_000L,
                completedAtEpochMs = completedMs,
                updatedAtEpochMs = completedMs,
                origin = UnitMaintenanceOrigin.MANAGEMENT_VIEW,
                submitterDisplayLabel = "Logged by Grace Wambui",
                assignedStaffName = "Fundi Joseph",
                repairCostCents = 650_000L
            )
        )
        val prop = Property(id = "prop_1", name = "Kilimani Palms", city = "Nairobi")
        val unitA = RentalUnit(id = "unit_a102", propertyId = "prop_1", propertyName = "Kilimani Palms", unitNumber = "A102", unitType = UnitType.TWO_BEDROOM.name)
        var pickedUnit: RentalUnit? = null

        composeTestRule.setContent {
            RentFlowTheme {
                PropertyUnitHistoryPickerDialog(
                    property = prop,
                    units = listOf(unitA),
                    summariesByUnitId = mapOf("unit_a102" to UnitMaintenanceHistoryEngine.summarize(items)),
                    onDismiss = {},
                    onSelectUnit = { pickedUnit = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("property_unit_history_picker_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("picker_unit_history_unit_a102").performClick()
        assertNotNull(pickedUnit)
        assertEquals("unit_a102", pickedUnit?.id)
    }
}
