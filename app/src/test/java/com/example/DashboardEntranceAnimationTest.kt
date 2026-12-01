package com.example

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.example.domain.model.UserRole
import com.example.ui.components.DashboardEntranceRegistry
import com.example.ui.components.LocalDashboardEntranceRegistry
import com.example.ui.components.RentFlowKpiCard
import com.example.ui.components.rememberShouldPlayDashboardEntrance
import com.example.ui.components.staggeredDashboardEntrance
import com.example.ui.theme.RentFlowTheme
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
class DashboardEntranceAnimationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `dashboard entrance registry plays once per dashboard and resets on role switch`() {
        val landlordRegistry = DashboardEntranceRegistry()
        assertTrue(landlordRegistry.consumeShouldPlay("overview"))
        assertFalse(landlordRegistry.consumeShouldPlay("overview"))
        assertTrue(landlordRegistry.hasPlayed("overview"))

        val tenantRegistry = DashboardEntranceRegistry()
        assertTrue(tenantRegistry.consumeShouldPlay("tenant_home"))
        assertFalse(tenantRegistry.consumeShouldPlay("tenant_home"))
    }

    @Test
    fun `staggered dashboard cards settle to visible state and skip replay on tab return`() {
        var activeRole by mutableStateOf(UserRole.LANDLORD)
        var activeTab by mutableStateOf("dashboard")
        val playedFlags = mutableListOf<Boolean>()

        composeTestRule.setContent {
            RentFlowTheme(darkTheme = false) {
                val registry = remember(activeRole) { DashboardEntranceRegistry() }
                CompositionLocalProvider(LocalDashboardEntranceRegistry provides registry) {
                    if (activeTab == "dashboard") {
                        val key = if (activeRole == UserRole.LANDLORD) "overview" else "tenant_home"
                        val shouldPlay = rememberShouldPlayDashboardEntrance(key)
                        remember(activeRole, activeTab) {
                            playedFlags.add(shouldPlay)
                            shouldPlay
                        }
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item {
                                RentFlowKpiCard(
                                    title = "Properties",
                                    value = "4",
                                    subtitle = "18 units",
                                    icon = Icons.Filled.Apartment,
                                    modifier = Modifier
                                        .staggeredDashboardEntrance(index = 0, enabled = shouldPlay)
                                        .testTag("anim_kpi_1")
                                )
                            }
                            item {
                                RentFlowKpiCard(
                                    title = "Collected",
                                    value = "KES 420K",
                                    subtitle = "This month",
                                    icon = Icons.Filled.Payments,
                                    modifier = Modifier
                                        .staggeredDashboardEntrance(index = 1, enabled = shouldPlay)
                                        .testTag("anim_kpi_2")
                                )
                            }
                        }
                    } else {
                        Column {
                            Text("Secondary Tab")
                        }
                    }
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("anim_kpi_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("anim_kpi_2").assertIsDisplayed()

        // Navigate to secondary tab and return within the same role -> should NOT replay
        activeTab = "other"
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Secondary Tab").assertIsDisplayed()

        activeTab = "dashboard"
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("anim_kpi_1").assertIsDisplayed()

        // Switch role -> should replay once for the new role
        activeRole = UserRole.TENANT
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("anim_kpi_1").assertIsDisplayed()

        assertEquals(listOf(true, false, true), playedFlags)
    }
}
