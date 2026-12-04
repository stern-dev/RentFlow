package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.ui.components.PillTone
import com.example.ui.screens.AccountGroupHeader
import com.example.ui.screens.AccountIdentitySnapshotCard
import com.example.ui.screens.AccountSection
import com.example.ui.screens.AccountSectionFilterBar
import com.example.ui.screens.extractUserInitials
import com.example.ui.screens.formatCompactCountLabel
import com.example.ui.theme.RentFlowTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class AccountHubScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `extractUserInitials and formatCompactCountLabel handle singular plural and fallbacks cleanly`() {
        assertEquals("GW", extractUserInitials("Grace Wanjiku", "grace@rentflow.ke"))
        assertEquals("DA", extractUserInitials("Daniel", "daniel@rentflow.ke"))
        assertEquals("ST", extractUserInitials("  ", "stern@rentflow.ke"))

        assertEquals("0 Docs", formatCompactCountLabel(0, "Doc"))
        assertEquals("1 Doc", formatCompactCountLabel(1, "Doc"))
        assertEquals("4 Docs", formatCompactCountLabel(4, "Doc"))
        assertEquals("1 Channel", formatCompactCountLabel(1, "Channel"))
    }

    @Test
    fun `AccountIdentitySnapshotCard displays tabular counts initials and triggers tile callbacks`() {
        var vaultClicked = false
        var channelsClicked = false
        var leasesClicked = false
        var rolesClicked = false

        val profile = UserProfile(
            userId = "uid_test_12345",
            fullName = "Grace Wanjiku",
            email = "grace@rentflow.ke",
            activeRole = UserRole.TENANT.name,
            roles = listOf(UserRole.TENANT.name, UserRole.LANDLORD.name)
        )

        composeTestRule.setContent {
            RentFlowTheme {
                AccountIdentitySnapshotCard(
                    currentUser = profile,
                    vaultDocCount = 3,
                    paymentChannelsCount = 2,
                    activeLeasesCount = 1,
                    totalLeasesCount = 2,
                    rolesCount = 2,
                    pendingInvitesCount = 1,
                    onTapVaultTile = { vaultClicked = true },
                    onTapChannelsTile = { channelsClicked = true },
                    onTapLeasesTile = { leasesClicked = true },
                    onTapRolesTile = { rolesClicked = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("account_identity_snapshot_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("GW").assertIsDisplayed()
        composeTestRule.onNodeWithText("Grace Wanjiku").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tenant").assertIsDisplayed()
        composeTestRule.onNodeWithTag("account_copy_uid_button").assertHeightIsAtLeast(48.dp)

        composeTestRule.onNodeWithTag("account_count_tile_vault").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("account_count_tile_channels").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("account_count_tile_leases").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("account_count_tile_roles").assertIsDisplayed().assertHeightIsAtLeast(48.dp)

        composeTestRule.onNodeWithText("1 Invite").assertIsDisplayed()
        composeTestRule.onNodeWithText("of 2").assertIsDisplayed()

        composeTestRule.onNodeWithTag("account_count_tile_vault").performClick()
        composeTestRule.onNodeWithTag("account_count_tile_channels").performClick()
        composeTestRule.onNodeWithTag("account_count_tile_leases").performClick()
        composeTestRule.onNodeWithTag("account_count_tile_roles").performClick()

        assertTrue(vaultClicked)
        assertTrue(channelsClicked)
        assertTrue(leasesClicked)
        assertTrue(rolesClicked)
    }

    @Test
    fun `AccountSectionFilterBar switches between Workspace Finance Profile Security and Show All`() {
        composeTestRule.setContent {
            RentFlowTheme {
                var selectedSection by remember { mutableStateOf(AccountSection.ALL) }
                Column {
                    AccountSectionFilterBar(
                        selectedSection = selectedSection,
                        workspaceBadgeCount = 1,
                        financeBadgeCount = 5,
                        onSelectSection = { selectedSection = it }
                    )
                    if (selectedSection == AccountSection.ALL || selectedSection == AccountSection.WORKSPACE) {
                        AccountGroupHeader(
                            title = "Workspace",
                            subtitle = "Roles, invitations, and display appearance",
                            countBadge = "1 Pending",
                            badgeTone = PillTone.WARNING,
                            showViewAllAction = selectedSection != AccountSection.ALL,
                            onViewAll = { selectedSection = AccountSection.ALL }
                        )
                    }
                    if (selectedSection == AccountSection.ALL || selectedSection == AccountSection.FINANCE) {
                        AccountGroupHeader(
                            title = "Finance & Vault",
                            subtitle = "Digitized records, payment channels, and M-Pesa automation",
                            countBadge = "5 Items",
                            badgeTone = PillTone.SUCCESS,
                            showViewAllAction = selectedSection != AccountSection.ALL,
                            onViewAll = { selectedSection = AccountSection.ALL }
                        )
                    }
                    if (selectedSection == AccountSection.ALL || selectedSection == AccountSection.SECURITY) {
                        AccountGroupHeader(
                            title = "Security & Privacy",
                            subtitle = "App lock, local cache cleanup, data export, and session",
                            countBadge = "0 B",
                            badgeTone = PillTone.NEUTRAL,
                            showViewAllAction = selectedSection != AccountSection.ALL,
                            onViewAll = { selectedSection = AccountSection.ALL }
                        )
                    }
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Workspace (1)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Finance (5)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Finance & Vault").assertIsDisplayed()
        composeTestRule.onNodeWithText("Security & Privacy").assertIsDisplayed()

        composeTestRule.onNodeWithTag(AccountSection.FINANCE.testTag).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Finance & Vault").assertIsDisplayed()
        composeTestRule.onNodeWithText("Security & Privacy").assertDoesNotExist()
        composeTestRule.onNodeWithTag("account_show_all_sections_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Security & Privacy").assertIsDisplayed()

        composeTestRule.onNodeWithTag("account_section_filter_row")
            .performScrollToNode(hasTestTag(AccountSection.SECURITY.testTag))
        composeTestRule.onNodeWithTag(AccountSection.SECURITY.testTag).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Security & Privacy").assertIsDisplayed()
        composeTestRule.onNodeWithText("Finance & Vault").assertDoesNotExist()
    }
}
