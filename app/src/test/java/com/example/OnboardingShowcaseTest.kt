package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.UserRole
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.OnboardingPillar
import com.example.ui.screens.RoleOnboardingScreen
import com.example.ui.screens.WelcomeOnboardingScreen
import com.example.ui.theme.RentFlowTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OnboardingShowcaseTest {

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
    fun `onboarding pillars map to distinct deep-blue and brushed-silver illustrations`() {
        assertEquals(
            R.drawable.img_onboarding_property_management,
            OnboardingPillar.PROPERTY_MANAGEMENT.drawableResId
        )
        assertEquals(
            R.drawable.img_onboarding_tenant_cooperation,
            OnboardingPillar.TENANT_COOPERATION.drawableResId
        )
        assertEquals(
            R.drawable.img_onboarding_maintenance_efficiency,
            OnboardingPillar.MAINTENANCE_EFFICIENCY.drawableResId
        )
        assertNotEquals(
            OnboardingPillar.PROPERTY_MANAGEMENT.drawableResId,
            OnboardingPillar.TENANT_COOPERATION.drawableResId
        )
        assertNotEquals(
            OnboardingPillar.TENANT_COOPERATION.drawableResId,
            OnboardingPillar.MAINTENANCE_EFFICIENCY.drawableResId
        )
        assertEquals(OnboardingPillar.PROPERTY_MANAGEMENT, OnboardingPillar.forRole(UserRole.LANDLORD))
        assertEquals(OnboardingPillar.TENANT_COOPERATION, OnboardingPillar.forRole(UserRole.TENANT))
        assertEquals(OnboardingPillar.MAINTENANCE_EFFICIENCY, OnboardingPillar.forRole(UserRole.MAINTENANCE_STAFF))
    }

    @Test
    fun `welcome onboarding steps across all three illustrated slides and completes`() {
        var finished = false
        composeTestRule.setContent {
            RentFlowTheme(darkTheme = true) {
                WelcomeOnboardingScreen(
                    onFinish = { finished = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("onboarding_pillar_image_property_management").assertIsDisplayed()
        composeTestRule.onNodeWithText("Command Your Entire Portfolio").assertIsDisplayed()

        composeTestRule.onNodeWithTag("welcome_onboarding_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_pillar_image_tenant_cooperation").assertIsDisplayed()
        composeTestRule.onNodeWithText("Aligned Leases & Transparent Rent").assertIsDisplayed()

        composeTestRule.onNodeWithTag("welcome_onboarding_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_pillar_image_maintenance_efficiency").assertIsDisplayed()
        composeTestRule.onNodeWithText("Swift Repairs, Tracked End-to-End").assertIsDisplayed()

        composeTestRule.onNodeWithTag("welcome_onboarding_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Aligned Leases & Transparent Rent").assertIsDisplayed()

        composeTestRule.onNodeWithTag("welcome_onboarding_dot_2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("welcome_onboarding_next_button").performClick()
        assertTrue(finished)
    }

    @Test
    fun `welcome onboarding skip button exits immediately`() {
        var skipped = false
        composeTestRule.setContent {
            RentFlowTheme(darkTheme = false) {
                WelcomeOnboardingScreen(
                    onFinish = {},
                    onSkip = { skipped = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("welcome_onboarding_skip_button").performClick()
        assertTrue(skipped)
    }

    @Test
    fun `auth screen tour pill launches welcome tour`() {
        var tourOpened = false
        composeTestRule.setContent {
            RentFlowTheme(darkTheme = false) {
                AuthScreen(
                    onAuthSuccess = {},
                    onBrowsePublicListings = {},
                    onOpenWelcomeTour = { tourOpened = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("auth_welcome_tour_button").assertIsDisplayed().performClick()
        assertTrue(tourOpened)
    }

    @Test
    fun `role onboarding carousel steps through pillars and expands to full tour`() {
        composeTestRule.setContent {
            RentFlowTheme(darkTheme = true) {
                RoleOnboardingScreen(
                    isBusy = false,
                    errorText = null,
                    onSubmit = { _, _, _, _, _, _, _ -> },
                    onSignOut = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("onboarding_roles_illustration").assertIsDisplayed()
        composeTestRule.onNodeWithTag("role_setup_illustration_property_management").assertIsDisplayed()

        composeTestRule.onNodeWithTag("role_setup_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("role_setup_illustration_tenant_cooperation").assertIsDisplayed()

        composeTestRule.onNodeWithTag("role_setup_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("role_setup_illustration_maintenance_efficiency").assertIsDisplayed()

        composeTestRule.onNodeWithTag("role_setup_full_tour_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("welcome_onboarding_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("Continue Setup").assertIsDisplayed()
        composeTestRule.onNodeWithTag("welcome_onboarding_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Complete Your RentFlow Profile").assertIsDisplayed()
    }
}
