package com.example.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ai.AiTaskState
import com.example.domain.finance.CurrencyUtils
import com.example.domain.finance.ReportExporter
import com.example.domain.model.Organization
import com.example.domain.model.PaymentStatus
import com.example.ui.components.AiInsightCard
import com.example.ui.components.BarChartSkeleton
import com.example.ui.components.DashboardCardListSkeleton
import com.example.ui.components.DashboardSkeletonVariant
import com.example.ui.components.DonutChartSkeleton
import com.example.ui.components.GuidedOnboardingCard
import com.example.ui.components.HeroSummaryCardSkeleton
import com.example.ui.components.IncomeExpenseBarChart
import com.example.ui.components.KpiRowSkeleton
import com.example.ui.components.OccupancyDonutChart
import com.example.ui.components.OnboardingStepItem
import com.example.ui.components.PillTone
import com.example.ui.components.RentFlowKpiCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.mergeFloatingContentPadding
import com.example.ui.components.rememberShouldPlayDashboardEntrance
import com.example.ui.components.staggeredDashboardEntrance
import com.example.ui.components.translucentCardBorder
import com.example.ui.components.translucentCardSurfaceColor
import com.example.ui.theme.BrushedSilver
import com.example.ui.theme.CobaltLight
import com.example.ui.theme.DarkOutline
import com.example.ui.theme.DarkPrimaryContainer
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.DarkTextSecondary
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MidnightInk
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.MutedCobalt
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessLight
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TabularMoneyStyle
import com.example.ui.viewmodel.LandlordViewModel
import com.example.ui.viewmodel.UiState

@Composable
fun LandlordDashboardScreen(
    viewModel: LandlordViewModel,
    organizations: List<Organization>,
    onNavigatePortfolio: () -> Unit,
    onNavigateFinance: () -> Unit,
    onNavigateOperations: () -> Unit,
    onOpenCreateOrg: () -> Unit,
    onOpenAddProperty: () -> Unit,
    canCreateProperty: Boolean = true,
    onOpenDocumentScanner: () -> Unit = {},
    onOpenAccountVault: () -> Unit = {},
    onOpenPortfolioMap: () -> Unit = {}
) {
    val context = LocalContext.current
    val summary by viewModel.portfolioSummary.collectAsStateWithLifecycle()
    val cashFlow by viewModel.cashFlowPoints.collectAsStateWithLifecycle()
    val propertiesState by viewModel.properties.collectAsStateWithLifecycle()
    val unitsState by viewModel.units.collectAsStateWithLifecycle()
    val leasesState by viewModel.leases.collectAsStateWithLifecycle()
    val invoicesState by viewModel.invoices.collectAsStateWithLifecycle()
    val paymentsState by viewModel.payments.collectAsStateWithLifecycle()
    val expensesState by viewModel.expenses.collectAsStateWithLifecycle()
    val aiInsightsState by viewModel.aiInsightsState.collectAsStateWithLifecycle()

    val properties = (propertiesState as? UiState.Success)?.data ?: emptyList()
    val units = (unitsState as? UiState.Success)?.data ?: emptyList()
    val leases = (leasesState as? UiState.Success)?.data ?: emptyList()
    val invoices = (invoicesState as? UiState.Success)?.data ?: emptyList()
    val payments = (paymentsState as? UiState.Success)?.data ?: emptyList()
    val expenses = (expensesState as? UiState.Success)?.data ?: emptyList()
    val isPortfolioLoading = propertiesState is UiState.Loading ||
        unitsState is UiState.Loading ||
        leasesState is UiState.Loading
    val isCollectionLoading = leasesState is UiState.Loading || paymentsState is UiState.Loading
    val isIncomeLoading = invoicesState is UiState.Loading ||
        paymentsState is UiState.Loading ||
        expensesState is UiState.Loading
    val isHeroLoading = isPortfolioLoading || isCollectionLoading || invoicesState is UiState.Loading
    val playEntrance = rememberShouldPlayDashboardEntrance("overview")

    LazyColumn(
        contentPadding = mergeFloatingContentPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        var animIndex = 0
        val heroSlot = animIndex++
        item {
            Crossfade(
                targetState = isHeroLoading,
                animationSpec = tween(durationMillis = 220),
                label = "landlord_hero_loading"
            ) { loading ->
                if (loading) {
                    HeroSummaryCardSkeleton(
                        modifier = Modifier.staggeredDashboardEntrance(index = heroSlot, enabled = playEntrance),
                        testTag = "landlord_hero_summary_skeleton"
                    )
                } else {
                    val isDark = LocalIsDarkTheme.current
                    val collectionProgress = if (summary.expectedMonthlyRentCents > 0L) {
                        (summary.totalCollectedCents.toFloat() / summary.expectedMonthlyRentCents.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val collectionPct = (collectionProgress * 100f).toInt()
                    val occupancyPct = if (summary.totalUnits > 0) {
                        ((summary.occupiedUnits.toFloat() / summary.totalUnits.toFloat()) * 100f).toInt()
                    } else {
                        0
                    }
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, if (isDark) DarkOutline else BrushedSilver.copy(alpha = 0.28f)),
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredDashboardEntrance(index = heroSlot, enabled = playEntrance)
                            .background(
                                brush = Brush.linearGradient(
                                    if (isDark) listOf(DarkSurfaceVariant, DarkPrimaryContainer)
                                    else listOf(MidnightInk, MidnightSlate)
                                ),
                                shape = MaterialTheme.shapes.extraLarge
                            )
                            .testTag("landlord_hero_summary_card")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    color = MutedCobalt.copy(alpha = 0.36f),
                                    border = BorderStroke(1.dp, BrushedSilver.copy(alpha = 0.34f)),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "PORTFOLIO PULSE",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = BrushedSilver,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                StatusPill(
                                    label = "$occupancyPct% Occupied",
                                    tone = if (occupancyPct >= 80) PillTone.SUCCESS else PillTone.INFO
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Rent Collected",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DarkTextSecondary
                                    )
                                    Text(
                                        text = CurrencyUtils.formatKes(summary.totalCollectedCents),
                                        style = TabularMoneyStyle.copy(fontSize = MaterialTheme.typography.headlineSmall.fontSize),
                                        color = DarkTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "Expected Roll",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DarkTextSecondary
                                    )
                                    Text(
                                        text = CurrencyUtils.formatKesCompact(summary.expectedMonthlyRentCents),
                                        style = TabularMoneyStyle.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize),
                                        color = CobaltLight
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                LinearProgressIndicator(
                                    progress = { collectionProgress },
                                    color = StatusSuccessLight,
                                    trackColor = DarkOutline.copy(alpha = 0.55f),
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "$collectionPct% monthly target collected",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DarkTextPrimary.copy(alpha = 0.85f)
                                    )
                                    Text(
                                        text = "${summary.activeTenants} active tenant(s)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrushedSilver
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        val quickActionsSlot = animIndex++
        item(key = "landlord_quick_actions") {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredDashboardEntrance(index = quickActionsSlot, enabled = playEntrance)
            ) {
                Surface(
                    onClick = onOpenPortfolioMap,
                    shape = MaterialTheme.shapes.medium,
                    color = translucentCardSurfaceColor(),
                    border = BorderStroke(1.dp, translucentCardBorder()),
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("landlord_quick_portfolio_map_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Map,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(com.example.R.string.dashboard_quick_portfolio_map),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${summary.totalProperties} properties • ${summary.vacantUnits} vacant units on map",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        StatusPill(
                            label = if (summary.vacantUnits > 0) "${summary.vacantUnits} Vacant" else "View Map",
                            tone = if (summary.vacantUnits > 0) PillTone.SUCCESS else PillTone.INFO
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onOpenDocumentScanner,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("landlord_quick_scan_doc_button")
                    ) {
                        Icon(Icons.Filled.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Scan Doc", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onOpenAccountVault,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("landlord_quick_vault_button")
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Account Vault", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        val onboardingResolved = propertiesState is UiState.Success &&
            unitsState is UiState.Success &&
            leasesState is UiState.Success
        if (onboardingResolved && (properties.isEmpty() || units.isEmpty() || leases.isEmpty())) {
            val onboardingSlot = animIndex++
            item {
                val onboardingSteps = buildList {
                    if (canCreateProperty) {
                        add(
                            OnboardingStepItem(
                                title = "Create Property Organization",
                                subtitle = if (organizations.isNotEmpty()) "${organizations.first().name} ready" else "Isolates your properties & accounting",
                                completed = organizations.isNotEmpty(),
                                onAction = onOpenCreateOrg
                            )
                        )
                        add(
                            OnboardingStepItem(
                                title = "Register Your First Property",
                                subtitle = "Add location, Kenyan city, category & photos",
                                completed = properties.isNotEmpty(),
                                onAction = onOpenAddProperty
                            )
                        )
                    } else if (properties.isEmpty()) {
                        add(
                            OnboardingStepItem(
                                title = "Await Property Assignment",
                                subtitle = "Ask the property owner to assign you to managed properties",
                                completed = false,
                                onAction = onNavigatePortfolio
                            )
                        )
                    }
                    add(
                        OnboardingStepItem(
                            title = "Add Rental Units & Publish Vacancies",
                            subtitle = "Configure KES rent, deposit & amenities",
                            completed = units.isNotEmpty(),
                            onAction = onNavigatePortfolio
                        )
                    )
                    add(
                        OnboardingStepItem(
                            title = "Approve Application or Assign Tenant",
                            subtitle = "Activate lease & generate monthly KES invoices",
                            completed = leases.isNotEmpty(),
                            onAction = onNavigatePortfolio
                        )
                    )
                }
                Box(modifier = Modifier.staggeredDashboardEntrance(index = onboardingSlot, enabled = playEntrance)) {
                    GuidedOnboardingCard(steps = onboardingSteps)
                }
            }
        }

        val headerSlot = animIndex++
        item {
            SectionHeader(
                title = "Portfolio Overview",
                actionLabel = "Export CSV",
                onActionClick = {
                    ReportExporter.exportLandlordFinancialCsv(context, summary, invoices, payments, expenses)
                },
                modifier = Modifier.staggeredDashboardEntrance(index = headerSlot, enabled = playEntrance)
            )
        }

        val kpiRow1Slot = animIndex++
        item {
            Crossfade(
                targetState = isPortfolioLoading,
                animationSpec = tween(durationMillis = 220),
                label = "landlord_kpi1_loading"
            ) { loading ->
                if (loading) {
                    KpiRowSkeleton(
                        modifier = Modifier.staggeredDashboardEntrance(index = kpiRow1Slot, enabled = playEntrance),
                        testTag = "landlord_kpi_row_1_skeleton"
                    )
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredDashboardEntrance(index = kpiRow1Slot, enabled = playEntrance)
                    ) {
                        RentFlowKpiCard(
                            title = "Properties",
                            value = summary.totalProperties.toString(),
                            subtitle = "${summary.totalUnits} total units",
                            icon = Icons.Filled.Apartment,
                            accentColor = StatusInfo,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigatePortfolio
                        )
                        RentFlowKpiCard(
                            title = "Occupancy",
                            value = "${summary.occupiedUnits}/${summary.totalUnits}",
                            subtitle = "${summary.vacantUnits} vacant • ${summary.activeTenants} tenants",
                            icon = Icons.Filled.HomeWork,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigatePortfolio
                        )
                    }
                }
            }
        }

        val kpiRow2Slot = animIndex++
        item {
            Crossfade(
                targetState = isCollectionLoading,
                animationSpec = tween(durationMillis = 220),
                label = "landlord_kpi2_loading"
            ) { loading ->
                if (loading) {
                    KpiRowSkeleton(
                        modifier = Modifier.staggeredDashboardEntrance(index = kpiRow2Slot, enabled = playEntrance),
                        testTag = "landlord_kpi_row_2_skeleton"
                    )
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredDashboardEntrance(index = kpiRow2Slot, enabled = playEntrance)
                    ) {
                        RentFlowKpiCard(
                            title = "Expected Monthly",
                            value = CurrencyUtils.formatKesCompact(summary.expectedMonthlyRentCents),
                            subtitle = "Active lease roll",
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            accentColor = StatusInfo,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateFinance
                        )
                        RentFlowKpiCard(
                            title = "Rent Collected",
                            value = CurrencyUtils.formatKesCompact(summary.totalCollectedCents),
                            subtitle = "${summary.pendingPaymentsCount} pending verify",
                            icon = Icons.Filled.Payments,
                            accentColor = StatusSuccess,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateFinance
                        )
                    }
                }
            }
        }

        val kpiRow3Slot = animIndex++
        item {
            Crossfade(
                targetState = isIncomeLoading,
                animationSpec = tween(durationMillis = 220),
                label = "landlord_kpi3_loading"
            ) { loading ->
                if (loading) {
                    KpiRowSkeleton(
                        modifier = Modifier.staggeredDashboardEntrance(index = kpiRow3Slot, enabled = playEntrance),
                        testTag = "landlord_kpi_row_3_skeleton"
                    )
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredDashboardEntrance(index = kpiRow3Slot, enabled = playEntrance)
                    ) {
                        RentFlowKpiCard(
                            title = "Outstanding Rent",
                            value = CurrencyUtils.formatKesCompact(summary.outstandingRentCents),
                            subtitle = "${summary.overdueInvoices.size} overdue",
                            icon = Icons.Filled.WarningAmber,
                            accentColor = StatusError,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateFinance
                        )
                        RentFlowKpiCard(
                            title = "Net Rental Income",
                            value = CurrencyUtils.formatKesCompact(summary.netRentalIncomeCents),
                            subtitle = "Exp: ${CurrencyUtils.formatKesCompact(summary.totalExpensesCents)}",
                            icon = Icons.AutoMirrored.Filled.TrendingUp,
                            accentColor = if (summary.netRentalIncomeCents >= 0) StatusSuccess else StatusError,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateFinance
                        )
                    }
                }
            }
        }

        val donutSlot = animIndex++
        item {
            Crossfade(
                targetState = unitsState is UiState.Loading,
                animationSpec = tween(durationMillis = 220),
                label = "landlord_donut_loading"
            ) { loading ->
                if (loading) {
                    DonutChartSkeleton(
                        modifier = Modifier.staggeredDashboardEntrance(index = donutSlot, enabled = playEntrance),
                        testTag = "landlord_donut_skeleton"
                    )
                } else {
                    Box(modifier = Modifier.staggeredDashboardEntrance(index = donutSlot, enabled = playEntrance)) {
                        OccupancyDonutChart(
                            occupied = summary.occupiedUnits,
                            vacant = summary.vacantUnits,
                            other = (summary.totalUnits - summary.occupiedUnits - summary.vacantUnits).coerceAtLeast(0)
                        )
                    }
                }
            }
        }

        val cashFlowSlot = animIndex++
        item {
            Crossfade(
                targetState = paymentsState is UiState.Loading || expensesState is UiState.Loading,
                animationSpec = tween(durationMillis = 220),
                label = "landlord_cashflow_loading"
            ) { loading ->
                if (loading) {
                    BarChartSkeleton(
                        modifier = Modifier.staggeredDashboardEntrance(index = cashFlowSlot, enabled = playEntrance),
                        testTag = "landlord_cashflow_skeleton"
                    )
                } else {
                    Box(modifier = Modifier.staggeredDashboardEntrance(index = cashFlowSlot, enabled = playEntrance)) {
                        IncomeExpenseBarChart(points = cashFlow)
                    }
                }
            }
        }

        val aiSlot = animIndex++
        item {
            val aiLoading = aiInsightsState is AiTaskState.Loading
            val aiText = when (val st = aiInsightsState) {
                is AiTaskState.Streaming -> st.text
                is AiTaskState.Success -> st.text
                else -> null
            }
            val aiError = (aiInsightsState as? AiTaskState.Error)?.message
            Box(modifier = Modifier.staggeredDashboardEntrance(index = aiSlot, enabled = playEntrance)) {
                AiInsightCard(
                    title = "Smart Rent Insights",
                    subtitle = "Portfolio arrears, occupancy & cash-flow brief",
                    isLoading = aiLoading,
                    streamingOrFinalText = aiText,
                    errorText = aiError,
                    actionLabel = if (aiText != null) "Refresh" else "Analyze",
                    onAction = { viewModel.generatePortfolioInsights() },
                    testTag = "smart_rent_insights_card"
                )
            }
        }

        val actionsSlot = animIndex++
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredDashboardEntrance(index = actionsSlot, enabled = playEntrance)
            ) {
                Button(
                    onClick = {
                        ReportExporter.exportPdfDocument(
                            context = context,
                            fileName = "rentflow_income_statement.pdf",
                            title = "RentFlow Monthly Income & Arrears Report",
                            subtitle = "Generated ${CurrencyUtils.formatDateTime(System.currentTimeMillis())} • Currency: KES",
                            lines = listOf(
                                "[H]PORTFOLIO SUMMARY",
                                "Active Properties: ${summary.totalProperties} | Units: ${summary.totalUnits} (${summary.occupiedUnits} occupied)",
                                "Expected Monthly Rent: ${CurrencyUtils.formatKes(summary.expectedMonthlyRentCents, true)}",
                                "Verified Rent Collected: ${CurrencyUtils.formatKes(summary.totalCollectedCents, true)}",
                                "Outstanding Arrears: ${CurrencyUtils.formatKes(summary.outstandingRentCents, true)}",
                                "Operating Expenses: ${CurrencyUtils.formatKes(summary.totalExpensesCents, true)}",
                                "Net Rental Income: ${CurrencyUtils.formatKes(summary.netRentalIncomeCents, true)}",
                                "---",
                                "[H]RECENT INVOICES (${invoices.size})"
                            ) + invoices.take(15).map {
                                "${it.invoiceNumber} | ${it.propertyName} (${it.unitNumber}) | Due ${CurrencyUtils.formatKes(it.outstandingCents, true)} | ${it.status}"
                            } + listOf("---", "[H]EXPENSES (${expenses.size})") + expenses.take(15).map {
                                "${it.title} (${it.category}) | ${it.propertyName} | ${CurrencyUtils.formatKes(it.amountCents, true)}"
                            }
                        )
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("export_pdf_report_button")
                ) {
                    Icon(Icons.Filled.Description, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("PDF Report")
                }
                OutlinedButton(
                    onClick = {
                        ReportExporter.exportLandlordFinancialCsv(context, summary, invoices, payments, expenses)
                    },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("export_csv_report_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("CSV Ledger")
                }
            }
        }

        // Action Alerts
        if (summary.pendingPaymentsCount > 0 || summary.overdueInvoices.isNotEmpty() || summary.upcomingLeaseExpiries.isNotEmpty() || summary.pendingMaintenanceCount > 0) {
            val alertHeaderSlot = animIndex++
            item {
                SectionHeader(
                    title = "Attention Required",
                    modifier = Modifier.staggeredDashboardEntrance(index = alertHeaderSlot, enabled = playEntrance)
                )
            }
            val alertCardSlot = animIndex++
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = translucentCardSurfaceColor()),
                    border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredDashboardEntrance(index = alertCardSlot, enabled = playEntrance)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (summary.pendingPaymentsCount > 0) {
                            AlertLine("${summary.pendingPaymentsCount} payment(s) awaiting verification", "Verify", onNavigateFinance)
                        }
                        if (summary.overdueInvoices.isNotEmpty()) {
                            AlertLine("${summary.overdueInvoices.size} overdue rent invoice(s)", "View", onNavigateFinance)
                        }
                        if (summary.upcomingLeaseExpiries.isNotEmpty()) {
                            AlertLine("${summary.upcomingLeaseExpiries.size} lease(s) expiring within 30 days", "Manage", onNavigatePortfolio)
                        }
                        if (summary.pendingMaintenanceCount > 0) {
                            AlertLine("${summary.pendingMaintenanceCount} open maintenance ticket(s)", "Assign", onNavigateOperations)
                        }
                    }
                }
            }
        }

        if (paymentsState is UiState.Loading) {
            val recentSkeletonSlot = animIndex++
            item {
                SectionHeader(
                    title = "Recent Payments",
                    actionLabel = "All Ledger",
                    onActionClick = onNavigateFinance,
                    modifier = Modifier.staggeredDashboardEntrance(index = recentSkeletonSlot, enabled = playEntrance)
                )
            }
            item {
                DashboardCardListSkeleton(
                    count = 2,
                    variant = DashboardSkeletonVariant.LEDGER_CARD,
                    testTag = "landlord_recent_payments_skeleton"
                )
            }
        } else if (payments.isNotEmpty()) {
            val recentHeaderSlot = animIndex++
            item {
                SectionHeader(
                    title = "Recent Payments",
                    actionLabel = "All Ledger",
                    onActionClick = onNavigateFinance,
                    modifier = Modifier.staggeredDashboardEntrance(index = recentHeaderSlot, enabled = playEntrance)
                )
            }
            val paymentBaseSlot = animIndex
            itemsIndexed(payments.take(5), key = { _, pay -> pay.id }) { idx, pay ->
                val tone = when (pay.statusEnum()) {
                    PaymentStatus.VERIFIED -> PillTone.SUCCESS
                    PaymentStatus.PENDING_VERIFICATION -> PillTone.WARNING
                    PaymentStatus.REJECTED, PaymentStatus.REVERSED -> PillTone.ERROR
                }
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = translucentCardSurfaceColor()),
                    border = BorderStroke(1.dp, translucentCardBorder()),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredDashboardEntrance(index = paymentBaseSlot + idx, enabled = playEntrance)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(14.dp).fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${pay.tenantName} • ${pay.propertyName} (${pay.unitNumber})", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${pay.methodEnum().label} • Ref: ${pay.referenceCode}${if (pay.simulatedCheckout) " (Simulated)" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(CurrencyUtils.formatKes(pay.amountCents, true), style = MaterialTheme.typography.titleSmall)
                            StatusPill(pay.statusEnum().label, tone)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertLine(text: String, cta: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = onClick, modifier = Modifier.heightIn(min = 40.dp)) {
            Text(cta)
        }
    }
}
