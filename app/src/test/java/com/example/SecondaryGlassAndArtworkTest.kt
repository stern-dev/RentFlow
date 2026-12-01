package com.example

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.ui.components.EmptyStateArt
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RentFlowAtmosphereBackdrop
import com.example.ui.components.RentFlowFrostedScrollableTabRow
import com.example.ui.components.RentFlowFrostedTabRow
import com.example.ui.screens.RoleOnboardingScreen
import com.example.ui.theme.RentFlowTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecondaryGlassAndArtworkTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun setUpFirebase() {
        val context: Context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("1:1234567890:android:abcdef123456")
                    .setApiKey("AIzaSyDummyApiKeyForUnitTestingOnly")
                    .setProjectId("rentflow-test-project")
                    .build()
            )
        }
    }

    @Test
    fun `empty state artwork variants render distinct illustrations and trigger actions`() {
        assertEquals(R.drawable.img_onboarding_welcome, EmptyStateArt.WELCOME.drawableResId)
        assertEquals(R.drawable.img_empty_portfolio, EmptyStateArt.PORTFOLIO.drawableResId)
        assertEquals(R.drawable.img_empty_payments, EmptyStateArt.PAYMENTS.drawableResId)
        assertEquals(R.drawable.img_empty_repairs, EmptyStateArt.REPAIRS.drawableResId)
        assertNotEquals(EmptyStateArt.PORTFOLIO.drawableResId, EmptyStateArt.PAYMENTS.drawableResId)
        assertNotEquals(EmptyStateArt.PAYMENTS.drawableResId, EmptyStateArt.REPAIRS.drawableResId)

        var ctaClicked = ""
        composeTestRule.setContent {
            RentFlowTheme(darkTheme = false) {
                Box(modifier = Modifier.fillMaxSize()) {
                    RentFlowAtmosphereBackdrop(modifier = Modifier.fillMaxSize())
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        EmptyStateCard(
                            title = "No Properties Registered",
                            message = "Register your first property.",
                            ctaLabel = "Register Property",
                            onCtaClick = { ctaClicked = "portfolio" },
                            art = EmptyStateArt.PORTFOLIO
                        )
                        EmptyStateCard(
                            title = "No Payments Recorded",
                            message = "M-Pesa rent receipts appear here.",
                            ctaLabel = "Add Method",
                            onCtaClick = { ctaClicked = "payments" },
                            art = EmptyStateArt.PAYMENTS
                        )
                        EmptyStateCard(
                            title = "No Maintenance Tickets",
                            message = "Log plumbing or electrical repairs.",
                            ctaLabel = "Log Ticket",
                            onCtaClick = { ctaClicked = "repairs" },
                            art = EmptyStateArt.REPAIRS
                        )
                    }
                }
            }
        }

        composeTestRule.onNodeWithTag("empty_state_art_portfolio").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("empty_state_art_payments").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("empty_state_art_repairs").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Log Ticket").performScrollTo().performClick()
        assertEquals("repairs", ctaClicked)
    }

    @Test
    fun `frosted tab rows switch tabs cleanly on atmospheric backdrop in dark mode`() {
        var primaryTab by mutableIntStateOf(0)
        var portfolioTab by mutableIntStateOf(0)

        composeTestRule.setContent {
            RentFlowTheme(darkTheme = true) {
                Box(modifier = Modifier.fillMaxSize()) {
                    RentFlowAtmosphereBackdrop(modifier = Modifier.fillMaxSize())
                    Column(modifier = Modifier.fillMaxSize()) {
                        RentFlowFrostedTabRow(selectedTabIndex = primaryTab) {
                            Tab(
                                selected = primaryTab == 0,
                                onClick = { primaryTab = 0 },
                                text = { Text("Invoices") },
                                modifier = Modifier.testTag("frosted_tab_invoices")
                            )
                            Tab(
                                selected = primaryTab == 1,
                                onClick = { primaryTab = 1 },
                                text = { Text("Payments") },
                                modifier = Modifier.testTag("frosted_tab_payments")
                            )
                        }
                        RentFlowFrostedScrollableTabRow(selectedTabIndex = portfolioTab) {
                            Tab(
                                selected = portfolioTab == 0,
                                onClick = { portfolioTab = 0 },
                                text = { Text("Properties") },
                                modifier = Modifier.testTag("frosted_scroll_tab_props")
                            )
                            Tab(
                                selected = portfolioTab == 1,
                                onClick = { portfolioTab = 1 },
                                text = { Text("Leases") },
                                modifier = Modifier.testTag("frosted_scroll_tab_leases")
                            )
                        }
                    }
                }
            }
        }

        composeTestRule.onNodeWithTag("frosted_tab_payments").performClick()
        assertEquals(1, primaryTab)
        composeTestRule.onNodeWithTag("frosted_scroll_tab_leases").performClick()
        assertEquals(1, portfolioTab)
    }

    @Test
    fun `role onboarding displays custom role illustration and translucent cards`() {
        composeTestRule.setContent {
            RentFlowTheme(darkTheme = false) {
                RoleOnboardingScreen(
                    isBusy = false,
                    errorText = null,
                    onSubmit = { _, _, _, _, _, _, _ -> },
                    onSignOut = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("onboarding_roles_illustration").assertIsDisplayed()
        composeTestRule.onNodeWithText("Complete Your RentFlow Profile").assertIsDisplayed()
        composeTestRule.onNodeWithText("Account Details").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Select Your Initial Roles & Primary Dashboard").performScrollTo().assertIsDisplayed()
    }
}
