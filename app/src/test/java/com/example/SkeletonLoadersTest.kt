package com.example

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.domain.finance.AnnualRentPaidSummary
import com.example.domain.finance.PaymentHistoryEntry
import com.example.domain.finance.PaymentHistoryStatus
import com.example.domain.finance.TenantPaymentHistorySummary
import com.example.domain.model.ChecklistOverviewEngine
import com.example.domain.model.ChecklistOverviewSummary
import com.example.domain.model.Invoice
import com.example.domain.model.InvoiceStatus
import com.example.domain.model.Lease
import com.example.domain.model.LeaseStatus
import com.example.domain.model.PaymentChannelType
import com.example.domain.model.PaymentRoleScope
import com.example.domain.model.SavedPaymentMethod
import com.example.domain.model.UserRole
import com.example.ui.components.AiInsightCard
import com.example.ui.components.BarChartSkeleton
import com.example.ui.components.ChatMessagesSkeleton
import com.example.ui.components.ChecklistOverviewSkeleton
import com.example.ui.components.ChecklistOverviewTab
import com.example.ui.components.DashboardCardListSkeleton
import com.example.ui.components.DashboardSkeletonVariant
import com.example.ui.components.DiscoveryMapSkeleton
import com.example.ui.components.DonutChartSkeleton
import com.example.ui.components.HeroSummaryCardSkeleton
import com.example.ui.components.KpiRowSkeleton
import com.example.ui.components.PaymentHistoryList
import com.example.ui.components.PaymentHistorySkeleton
import com.example.ui.components.ProfileBootstrapSkeletonScreen
import com.example.ui.components.QuickActionsRowSkeleton
import com.example.ui.screens.PaymentMethodSelectionScreen
import com.example.ui.theme.RentFlowTheme
import com.example.ui.viewmodel.ChecklistOverviewFilterState
import com.example.ui.viewmodel.UiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class SkeletonLoadersTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `core dashboard skeleton components render cleanly in light and dark themes`() {
        var darkMode by mutableStateOf(false)

        composeTestRule.setContent {
            RentFlowTheme(darkTheme = darkMode) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    HeroSummaryCardSkeleton(testTag = "test_hero_skeleton")
                    QuickActionsRowSkeleton(testTag = "test_quick_actions_skeleton")
                    KpiRowSkeleton(testTag = "test_kpi_row_skeleton")
                    DonutChartSkeleton(testTag = "test_donut_skeleton")
                    BarChartSkeleton(testTag = "test_bar_skeleton")
                    ChatMessagesSkeleton(testTag = "test_chat_skeleton")
                    Box(modifier = Modifier.fillMaxWidth().height(320.dp)) {
                        DiscoveryMapSkeleton(testTag = "test_discovery_map_skeleton")
                    }
                    DashboardSkeletonVariant.entries.forEach { variant ->
                        DashboardCardListSkeleton(
                            count = 1,
                            variant = variant,
                            testTag = "test_variant_${variant.name.lowercase()}"
                        )
                    }
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("test_hero_skeleton").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_quick_actions_skeleton").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_kpi_row_skeleton").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_donut_skeleton").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_bar_skeleton").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_chat_skeleton").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_discovery_map_skeleton").performScrollTo().assertIsDisplayed()
        DashboardSkeletonVariant.entries.forEach { variant ->
            composeTestRule.onNodeWithTag("test_variant_${variant.name.lowercase()}")
                .performScrollTo()
                .assertIsDisplayed()
        }

        darkMode = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("test_hero_skeleton").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `profile bootstrap, checklist overview, and payment history standalone skeletons render cleanly`() {
        var screenMode by mutableStateOf(0)

        composeTestRule.setContent {
            RentFlowTheme(darkTheme = true) {
                when (screenMode) {
                    0 -> ProfileBootstrapSkeletonScreen()
                    1 -> ChecklistOverviewSkeleton()
                    else -> PaymentHistorySkeleton()
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_bootstrap_skeleton").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_bootstrap_hero_skeleton").assertIsDisplayed()

        screenMode = 1
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("checklist_overview_skeleton").assertIsDisplayed()

        screenMode = 2
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tenant_payment_history_skeleton").assertIsDisplayed()
    }

    @Test
    fun `ai insight card shows shimmer skeleton while loading and reveals generated insight`() {
        var isLoading by mutableStateOf(true)
        var insightText by mutableStateOf<String?>(null)

        composeTestRule.setContent {
            RentFlowTheme(darkTheme = false) {
                AiInsightCard(
                    title = "Portfolio Pulse",
                    subtitle = "Gemini intelligence",
                    isLoading = isLoading,
                    streamingOrFinalText = insightText,
                    errorText = null,
                    actionLabel = "Analyze",
                    onAction = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_insight_skeleton").assertIsDisplayed()

        isLoading = false
        insightText = "Occupancy across Nairobi units stands at 92% with timely M-Pesa settlements."
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_insight_skeleton").assertDoesNotExist()
        composeTestRule.onNodeWithText(
            "Occupancy across Nairobi units stands at 92% with timely M-Pesa settlements."
        ).assertIsDisplayed()
    }

    @Test
    fun `checklist overview tab transitions smoothly from skeleton to loaded health card`() {
        val sampleLease = Lease(
            id = "lease_sk_1",
            orgId = "org_1",
            propertyId = "prop_1",
            propertyName = "Kilimani Courts",
            unitId = "unit_1",
            unitNumber = "A1",
            ownerUid = "owner_1",
            tenantUid = "tenant_1",
            tenantName = "Amina Hassan",
            status = LeaseStatus.ACTIVE.name,
            startDateEpochMs = 1_750_000_000_000L
        )
        val loadedSummary = ChecklistOverviewEngine.buildSummary(
            leases = listOf(sampleLease),
            checklists = emptyList()
        )
        var state by mutableStateOf<UiState<ChecklistOverviewSummary>>(UiState.Loading)

        composeTestRule.setContent {
            RentFlowTheme(darkTheme = false) {
                ChecklistOverviewTab(
                    overviewState = state,
                    filterState = ChecklistOverviewFilterState(),
                    canManageChecklist = { true },
                    onBucketFilterToggle = {},
                    onPropertyFilterToggle = {},
                    onSearchQueryChange = {},
                    onClearFilters = {},
                    onOpenChecklist = {},
                    onOpenPdfPreview = { _, _ -> }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("checklist_overview_skeleton").assertIsDisplayed()

        state = UiState.Success(loadedSummary)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("checklist_overview_health_card").assertIsDisplayed()
    }

    @Test
    fun `payment history list transitions smoothly from skeleton to loaded summary`() {
        val sampleInvoice = Invoice(
            id = "inv_sk_1",
            invoiceNumber = "INV-2026-001",
            leaseId = "lease_sk_1",
            propertyId = "prop_1",
            propertyName = "Kilimani Courts",
            unitId = "unit_1",
            unitNumber = "A1",
            billingPeriod = "2026-10",
            rentCents = 4_500_000L,
            totalDueCents = 4_500_000L,
            paidCents = 4_500_000L,
            outstandingCents = 0L,
            dueDateEpochMs = 1_760_000_000_000L,
            paidAtEpochMs = 1_759_900_000_000L,
            status = InvoiceStatus.PAID.name
        )
        val loadedHistory = TenantPaymentHistorySummary(
            entries = listOf(
                PaymentHistoryEntry(
                    invoice = sampleInvoice,
                    status = PaymentHistoryStatus.PAID,
                    historyYear = 2026,
                    effectiveActivityEpochMs = 1_759_900_000_000L,
                    daysLate = 0
                )
            ),
            annualSummaries = listOf(
                AnnualRentPaidSummary(
                    year = 2026,
                    totalPaidCents = 4_500_000L,
                    totalBilledCents = 4_500_000L,
                    totalOutstandingCents = 0L,
                    invoiceCount = 1,
                    paidOnTimeCount = 1,
                    lateCount = 0,
                    partialCount = 0
                )
            ),
            overallTotalPaidCents = 4_500_000L,
            overallPaidCount = 1,
            overallLateCount = 0,
            overallPartialCount = 0
        )
        var state by mutableStateOf<UiState<TenantPaymentHistorySummary>>(UiState.Loading)

        composeTestRule.setContent {
            RentFlowTheme(darkTheme = false) {
                PaymentHistoryList(historyState = state)
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tenant_payment_history_skeleton").assertIsDisplayed()

        state = UiState.Success(loadedHistory)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payment_history_list").assertIsDisplayed()
    }

    @Test
    fun `payment method selection screen shows skeleton cards during loading and saved methods when loaded`() {
        val sampleMethod = SavedPaymentMethod(
            id = "pm_sk_1",
            userId = "user_1",
            label = "Westlands Paybill",
            channelType = PaymentChannelType.MPESA_PAYBILL.name,
            roleScope = PaymentRoleScope.LANDLORD.name,
            paybillNumber = "522522",
            accountReference = "UNIT-A1",
            defaultMethod = true
        )
        var methodsState by mutableStateOf<UiState<List<SavedPaymentMethod>>>(UiState.Loading)

        composeTestRule.setContent {
            RentFlowTheme(darkTheme = false) {
                PaymentMethodSelectionScreen(
                    methodsState = methodsState,
                    selectedMethodId = null,
                    userRole = UserRole.LANDLORD,
                    onBack = {},
                    onSelectMethod = {},
                    onConfirmUseMethod = {},
                    onSaveMethod = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onSetDefaultMethod = {},
                    onDeleteMethod = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payment_methods_skeleton").assertIsDisplayed()

        methodsState = UiState.Success(listOf(sampleMethod))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("saved_payment_method_card_pm_sk_1").assertIsDisplayed()
    }
}
