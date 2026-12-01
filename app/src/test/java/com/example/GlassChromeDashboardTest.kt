package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.domain.model.Organization
import com.example.domain.model.UserRole
import com.example.ui.components.LocalFloatingChromePadding
import com.example.ui.components.LocalHazeState
import com.example.ui.components.NavItemData
import com.example.ui.components.RentFlowAtmosphereBackdrop
import com.example.ui.components.RentFlowFloatingPillDock
import com.example.ui.components.RentFlowFrostedNavigationRail
import com.example.ui.components.RentFlowFrostedTopBar
import com.example.ui.components.RentFlowKpiCard
import com.example.ui.components.mergeFloatingContentPadding
import com.example.ui.theme.RentFlowTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GlassChromeDashboardTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleNavItems = listOf(
        NavItemData("overview", "Overview", Icons.Filled.Dashboard),
        NavItemData("portfolio", "Portfolio", Icons.Filled.Apartment),
        NavItemData("finance", "Finance", Icons.Filled.AccountBalanceWallet),
        NavItemData("more", "More", Icons.Filled.Person)
    )

    @Test
    fun `frosted top bar and floating pill dock blur backdrop and switch tabs in light mode`() {
        var selectedRoute by mutableStateOf("overview")
        var notificationsToggled = false

        composeTestRule.setContent {
            RentFlowTheme(darkTheme = false) {
                val hazeState = remember { HazeState() }
                val chromePadding = PaddingValues(top = 72.dp, bottom = 92.dp)
                var menuOpen by remember { mutableStateOf(false) }

                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .hazeSource(state = hazeState)
                    ) {
                        RentFlowAtmosphereBackdrop(modifier = Modifier.fillMaxSize())
                        CompositionLocalProvider(
                            LocalHazeState provides hazeState,
                            LocalFloatingChromePadding provides chromePadding
                        ) {
                            LazyColumn(
                                contentPadding = mergeFloatingContentPadding(),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                item {
                                    RentFlowKpiCard(
                                        title = "Rent Collected",
                                        value = "KES 185,000",
                                        subtitle = "92% collected",
                                        icon = Icons.Filled.AccountBalanceWallet
                                    )
                                }
                            }
                        }
                    }

                    RentFlowFrostedTopBar(
                        title = "RentFlow",
                        activeRole = UserRole.LANDLORD,
                        activeOrganization = Organization(id = "org-1", name = "Kilimani Estates"),
                        availableRoles = listOf(UserRole.LANDLORD, UserRole.TENANT),
                        pendingInviteCount = 1,
                        unreadNotificationCount = 3,
                        roleMenuExpanded = menuOpen,
                        onRoleMenuExpandedChange = { menuOpen = it },
                        onSelectRole = {},
                        onOpenPendingInvites = {},
                        onToggleNotifications = { notificationsToggled = true },
                        hazeState = hazeState,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )

                    RentFlowFloatingPillDock(
                        items = sampleNavItems,
                        currentRoute = selectedRoute,
                        onSelectRoute = { selectedRoute = it },
                        hazeState = hazeState,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("floating_nav_pill_dock").assertIsDisplayed()
        composeTestRule.onNodeWithTag("switch_role_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("notifications_bell_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Kilimani Estates", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("KES 185,000").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_item_finance").performClick()
        assertEquals("finance", selectedRoute)

        composeTestRule.onNodeWithTag("notifications_bell_button").performClick()
        assertTrue(notificationsToggled)
    }

    @Test
    fun `frosted navigation rail and translucent kpi cards render in dark mode`() {
        var selectedRoute by mutableStateOf("overview")

        composeTestRule.setContent {
            RentFlowTheme(darkTheme = true) {
                val hazeState = remember { HazeState() }
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .hazeSource(state = hazeState)
                    ) {
                        RentFlowAtmosphereBackdrop(modifier = Modifier.fillMaxSize())
                        Column {
                            RentFlowKpiCard(
                                title = "Occupancy",
                                value = "11/12",
                                subtitle = "1 vacant",
                                icon = Icons.Filled.Apartment
                            )
                        }
                    }

                    RentFlowFrostedNavigationRail(
                        items = sampleNavItems,
                        currentRoute = selectedRoute,
                        onSelectRoute = { selectedRoute = it },
                        hazeState = hazeState,
                        modifier = Modifier.align(Alignment.CenterStart)
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("frosted_navigation_rail").assertIsDisplayed()
        composeTestRule.onNodeWithText("11/12").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_item_portfolio").performClick()
        assertEquals("portfolio", selectedRoute)
    }
}
