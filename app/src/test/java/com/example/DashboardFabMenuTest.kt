package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AddHomeWork
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.domain.model.UserRole
import com.example.ui.components.DashboardFabAction
import com.example.ui.components.DashboardFrostedFabMenu
import com.example.ui.components.RentFlowAtmosphereBackdrop
import com.example.ui.theme.RentFlowTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DashboardFabMenuTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `frosted cobalt pill fab expands anchored popup closes on scrim and triggers action`() {
        var expanded by mutableStateOf(false)
        var triggeredActionId by mutableStateOf<String?>(null)

        val landlordActions = listOf(
            DashboardFabAction(
                id = "add_property",
                label = "Add New Property",
                subtitle = "Register a building and units",
                icon = Icons.Filled.AddHomeWork,
                onClick = { triggeredActionId = "add_property" }
            ),
            DashboardFabAction(
                id = "record_payment",
                label = "Record Payment",
                subtitle = "Log tenant rent or M-Pesa receipt",
                icon = Icons.Filled.Payments,
                onClick = { triggeredActionId = "record_payment" }
            ),
            DashboardFabAction(
                id = "log_expense",
                label = "Log Expense",
                subtitle = "Track repair or operating bills",
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                onClick = { triggeredActionId = "log_expense" }
            ),
            DashboardFabAction(
                id = "post_announcement",
                label = "Post Announcement",
                subtitle = "Broadcast notice to tenants",
                icon = Icons.Filled.Campaign,
                onClick = { triggeredActionId = "post_announcement" }
            )
        )

        composeTestRule.setContent {
            RentFlowTheme(darkTheme = false) {
                val hazeState = remember { HazeState() }
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .hazeSource(state = hazeState)
                    ) {
                        RentFlowAtmosphereBackdrop(modifier = Modifier.fillMaxSize())
                    }
                    DashboardFrostedFabMenu(
                        roleLabel = UserRole.LANDLORD.label,
                        actions = landlordActions,
                        expanded = expanded,
                        onExpandedChange = { expanded = it },
                        hazeState = hazeState,
                        bottomClearance = 88.dp
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("dashboard_fab_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_fab_popup").assertDoesNotExist()

        // Tap FAB to open anchored frosted popup
        composeTestRule.onNodeWithTag("dashboard_fab_button").performClick()
        assertTrue(expanded)
        composeTestRule.onNodeWithTag("dashboard_fab_popup").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fab_action_add_property").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fab_action_record_payment").assertIsDisplayed()

        // Tap scrim to collapse menu
        composeTestRule.onNodeWithTag("dashboard_fab_scrim").performClick()
        assertFalse(expanded)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dashboard_fab_popup").assertDoesNotExist()

        // Re-open and invoke Add New Property
        composeTestRule.onNodeWithTag("dashboard_fab_button").performClick()
        composeTestRule.onNodeWithTag("fab_action_add_property").performClick()
        assertFalse(expanded)
        assertEquals("add_property", triggeredActionId)
    }

    @Test
    fun `role switching updates popup actions for tenant staff and admin in dark mode`() {
        var activeRole by mutableStateOf(UserRole.TENANT)
        var expanded by mutableStateOf(true)
        var lastAction by mutableStateOf<String?>(null)

        composeTestRule.setContent {
            RentFlowTheme(darkTheme = true) {
                val hazeState = remember { HazeState() }
                val actions = when (activeRole) {
                    UserRole.TENANT -> listOf(
                        DashboardFabAction("pay_rent", "Pay Rent", "Submit payment", Icons.Filled.Payments) { lastAction = "pay_rent" },
                        DashboardFabAction("submit_ticket", "Submit New Ticket", "Report repair", Icons.Filled.Build) { lastAction = "submit_ticket" },
                        DashboardFabAction("scan_qr", "Scan Rent QR", "Scan Paybill QR", Icons.Filled.QrCodeScanner) { lastAction = "scan_qr" },
                        DashboardFabAction("browse_rentals", "Browse Rentals", "Find units", Icons.Filled.Search) { lastAction = "browse_rentals" }
                    )
                    UserRole.MAINTENANCE_STAFF -> listOf(
                        DashboardFabAction("update_next_job", "Update Next Open Job", "Open active task", Icons.Filled.TaskAlt) { lastAction = "update_next_job" },
                        DashboardFabAction("team_messages", "Team Messages", "Open chat", Icons.AutoMirrored.Filled.Chat) { lastAction = "team_messages" },
                        DashboardFabAction("job_alerts", "Job Alerts", "View alerts", Icons.Filled.Notifications) { lastAction = "job_alerts" }
                    )
                    UserRole.ADMIN -> listOf(
                        DashboardFabAction("verify_landlords", "Verify Landlords", "Review orgs", Icons.Filled.VerifiedUser) { lastAction = "verify_landlords" },
                        DashboardFabAction("triage_issues", "Triage Reported Issues", "Resolve reports", Icons.Filled.ReportProblem) { lastAction = "triage_issues" },
                        DashboardFabAction("manage_users", "Manage User Roles", "Grant roles", Icons.Filled.ManageAccounts) { lastAction = "manage_users" },
                        DashboardFabAction("view_audit", "View Audit Trail", "Audit logs", Icons.Filled.History) { lastAction = "view_audit" }
                    )
                    else -> emptyList()
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .hazeSource(state = hazeState)
                    ) {
                        RentFlowAtmosphereBackdrop(modifier = Modifier.fillMaxSize())
                    }
                    DashboardFrostedFabMenu(
                        roleLabel = activeRole.label,
                        actions = actions,
                        expanded = expanded,
                        onExpandedChange = { expanded = it },
                        hazeState = hazeState,
                        bottomClearance = 88.dp
                    )
                }
            }
        }

        // Tenant role actions
        composeTestRule.onNodeWithText("Tenant").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fab_action_pay_rent").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fab_action_submit_ticket").performClick()
        assertEquals("submit_ticket", lastAction)
        assertFalse(expanded)

        // Staff role actions
        activeRole = UserRole.MAINTENANCE_STAFF
        expanded = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("fab_action_update_next_job").performClick()
        assertEquals("update_next_job", lastAction)

        // Admin role actions
        activeRole = UserRole.ADMIN
        expanded = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("fab_action_triage_issues").performClick()
        assertEquals("triage_issues", lastAction)
    }
}
