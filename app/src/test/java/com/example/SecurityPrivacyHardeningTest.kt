package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.SecurityPreferences
import com.example.data.repository.SecurityPreferencesRepository
import com.example.data.security.BiometricAvailability
import com.example.data.security.LocalCacheCleanupHelper
import com.example.data.security.PersonalDataExporter
import com.example.data.security.PrivacyRedaction
import com.example.domain.finance.MpesaSmsParser
import com.example.domain.model.Lease
import com.example.domain.model.LeaseStatus
import com.example.domain.model.MpesaReceipt
import com.example.domain.model.Organization
import com.example.domain.model.SavedPaymentMethod
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.ui.components.ProvideSensitiveScreenController
import com.example.ui.components.SensitiveScreenController
import com.example.ui.components.SensitiveScreenScopeEffect
import com.example.ui.screens.AppSecurityPrivacyCard
import com.example.ui.screens.DataPrivacyControlsCard
import com.example.ui.screens.DeleteAccountConfirmationDialog
import com.example.ui.screens.PrivacySummaryDialog
import com.example.ui.theme.RentFlowTheme
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecurityPrivacyHardeningTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `PrivacyRedaction masks IDs, phones, account suffixes, and redacts M-Pesa balance and log PII`() {
        assertEquals("••••5678", PrivacyRedaction.maskIdNumber("12345678"))
        assertEquals("••••", PrivacyRedaction.maskIdNumber("99"))
        assertEquals("+2547•••678", PrivacyRedaction.maskPhoneNumber("+254712345678"))
        assertEquals("••••••7890", PrivacyRedaction.maskAccountSuffix("1234567890"))

        val rawSms = "SJK45AB89C Confirmed. You have received Ksh25,000.00 from JOHN DOE 0712345678 on 12/04/26 at 10:15 AM. New M-PESA balance is Ksh145,200.50. Transaction cost, Ksh30.00."
        val sanitized = PrivacyRedaction.sanitizeMpesaSnippet(rawSms)
        assertTrue(sanitized.contains("SJK45AB89C"))
        assertTrue(sanitized.contains("Ksh25,000.00"))
        assertTrue(sanitized.contains("New balance: [Redacted]."))
        assertFalse(sanitized.contains("145,200.50"))
        assertFalse(sanitized.contains("Transaction cost"))
        assertFalse(sanitized.contains("0712345678"))
        assertTrue(sanitized.contains("0712•••678"))

        val redactedLog = PrivacyRedaction.redactLogText("Auth error for tenant@example.com phone +254712345678 Bearer eyJhbGciOiJIUzI1NiJ9")
        assertFalse(redactedLog.contains("tenant@example.com"))
        assertFalse(redactedLog.contains("+254712345678"))
        assertFalse(redactedLog.contains("eyJhbGciOiJIUzI1NiJ9"))
        assertTrue(redactedLog.contains("[redacted-email]"))
        assertTrue(redactedLog.contains("[redacted-phone]"))
        assertTrue(redactedLog.contains("[redacted-token]"))
    }

    @Test
    fun `MpesaSmsParser sanitizes rawSnippet while preserving transaction code and amount`() {
        val raw = "UAF29KL30M Confirmed. Ksh32,500.00 paid to ACACIA ESTATES on 15/05/26 at 2:10 PM. New M-PESA balance is Ksh88,900.00. Transaction cost, Ksh105.00."
        val parsed = MpesaSmsParser.parse(raw)
        requireNotNull(parsed)
        assertEquals("UAF29KL30M", parsed.transactionCode)
        assertEquals(3_250_000L, parsed.amountCents)
        assertFalse(parsed.rawSnippet.contains("88,900.00"))
        assertFalse(parsed.rawSnippet.contains("105.00"))
        assertTrue(parsed.rawSnippet.contains("New balance: [Redacted]."))
    }

    @Test
    fun `LocalCacheCleanupHelper calculates and clears sensitive cache directories and preview files`() {
        LocalCacheCleanupHelper.clearSensitiveLocalCaches(context)
        assertEquals(0L, LocalCacheCleanupHelper.calculateReclaimableCacheBytes(context))

        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val exportedPdf = File(exportsDir, "rent_report.pdf").apply {
            writeBytes(ByteArray(2048) { 1 })
        }
        val previewPdf = File(context.cacheDir, "preview_lease_1.pdf").apply {
            writeBytes(ByteArray(1024) { 2 })
        }
        val nonSensitiveDir = File(context.cacheDir, "keep_me_folder").apply { mkdirs() }
        val nonSensitiveFile = File(nonSensitiveDir, "config.txt").apply {
            writeText("safe")
        }

        assertTrue(exportedPdf.exists())
        assertTrue(previewPdf.exists())
        val bytes = LocalCacheCleanupHelper.calculateReclaimableCacheBytes(context)
        assertTrue(bytes >= 3072L)
        assertEquals("3 KB", LocalCacheCleanupHelper.formatByteSize(bytes))

        val deletedCount = LocalCacheCleanupHelper.clearSensitiveLocalCaches(context)
        assertTrue(deletedCount >= 2)
        assertFalse(exportedPdf.exists())
        assertFalse(previewPdf.exists())
        assertEquals(0L, LocalCacheCleanupHelper.calculateReclaimableCacheBytes(context))
        assertTrue(nonSensitiveFile.exists())
        nonSensitiveDir.deleteRecursively()
    }

    @Test
    fun `PersonalDataExporter produces privacy-masked portable JSON`() {
        val profile = UserProfile(
            userId = "user_1",
            fullName = "Amina Wanjiku",
            email = "amina@example.com",
            phoneNumber = "+254712345678",
            idNumber = "29485678",
            emergencyContactName = "Grace Wanjiku",
            emergencyContactPhone = "+254798765432",
            roles = listOf(UserRole.TENANT.name),
            activeRole = UserRole.TENANT.name
        )
        val method = SavedPaymentMethod(
            id = "pm_1",
            label = "Equity Rent Account",
            channelType = "BANK_TRANSFER",
            roleScope = "TENANT",
            bankAccountNumber = "011092837465",
            defaultMethod = true
        )
        val receipt = MpesaReceipt(
            id = "rcpt_1",
            transactionCode = "SJK45AB89C",
            amountCents = 2_500_000L,
            direction = "OUTGOING_SENT",
            status = "RECONCILED",
            captureSource = "MANUAL_PASTE",
            rawSnippet = "SJK45AB89C Confirmed. Ksh25,000.00 sent to +254712345678. New M-PESA balance is Ksh99,999.00.",
            transactionTimestampMs = 1_715_000_000_000L
        )
        val lease = Lease(
            id = "lease_1",
            propertyName = "Acacia Heights",
            unitNumber = "B4",
            status = LeaseStatus.ACTIVE.name,
            rentCents = 2_500_000L
        )
        val org = Organization(id = "org_1", name = "Acacia Estates", country = "Kenya", currency = "KES", memberUids = listOf("user_1"))

        val jsonText = PersonalDataExporter.buildPersonalDataExportJson(
            profile = profile,
            organizations = listOf(org),
            paymentMethods = listOf(method),
            mpesaReceipts = listOf(receipt),
            leases = listOf(lease)
        )

        val root = JSONObject(jsonText)
        assertEquals(1, root.getInt("schemaVersion"))
        val account = root.getJSONObject("account")
        assertEquals("••••5678", account.getString("idNumberMasked"))
        assertEquals("+2547•••432", account.getString("emergencyContactPhoneMasked"))
        assertFalse(jsonText.contains("29485678"))
        assertFalse(jsonText.contains("011092837465"))
        assertFalse(jsonText.contains("99,999.00"))

        val exportedMethod = root.getJSONArray("savedPaymentMethods").getJSONObject(0)
        assertEquals("••••••7465", exportedMethod.getString("accountSuffixMasked"))
    }

    @Test
    fun `SecurityPreferencesRepository toggles screenPrivacyEnabled and clears on clearAll`() = runTest {
        val repo = SecurityPreferencesRepository(context)
        repo.clearAll()
        val initial = repo.securityPreferences.first()
        assertTrue(initial.screenPrivacyEnabled)

        repo.setScreenPrivacyEnabled(false)
        assertFalse(repo.securityPreferences.first().screenPrivacyEnabled)

        repo.clearAll()
        assertTrue(repo.securityPreferences.first().screenPrivacyEnabled)
    }

    @Test
    fun `SensitiveScreenScopeEffect activates and releases controller cleanly`() {
        val controller = SensitiveScreenController()
        var showSensitive by mutableStateOf(false)

        composeTestRule.setContent {
            RentFlowTheme {
                ProvideSensitiveScreenController(controller) {
                    if (showSensitive) {
                        Column {
                            SensitiveScreenScopeEffect()
                            Text("Sensitive Content")
                        }
                    } else {
                        Text("Public Content")
                    }
                }
            }
        }

        composeTestRule.waitForIdle()
        assertFalse(controller.isSensitiveActive)

        composeTestRule.runOnUiThread { showSensitive = true }
        composeTestRule.waitForIdle()
        assertTrue(controller.isSensitiveActive)

        composeTestRule.runOnUiThread { showSensitive = false }
        composeTestRule.waitForIdle()
        assertFalse(controller.isSensitiveActive)
    }

    @Test
    fun `AppSecurityPrivacyCard and DataPrivacyControlsCard trigger privacy toggles, summary, cache wipe, and guarded deletion`() {
        var screenPrivacyToggledTo: Boolean? = null
        var showSummary = mutableStateOf(false)
        var showDelete = mutableStateOf(false)
        var clearedCache = false
        var deleteInvoked = false

        composeTestRule.setContent {
            RentFlowTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    AppSecurityPrivacyCard(
                        securityPrefs = SecurityPreferences(screenPrivacyEnabled = true),
                        biometricAvailability = BiometricAvailability.AVAILABLE,
                        onToggleBiometricLock = {},
                        onToggleScreenPrivacy = { screenPrivacyToggledTo = it },
                        onSessionTimeoutChange = {}
                    )
                    DataPrivacyControlsCard(
                        reclaimableCacheBytes = 4096L,
                        isExporting = false,
                        isBusy = false,
                        onOpenPrivacySummary = { showSummary.value = true },
                        onClearCache = { clearedCache = true },
                        onExportData = {},
                        onOpenDeleteAccount = { showDelete.value = true }
                    )
                    if (showSummary.value) {
                        PrivacySummaryDialog(onDismiss = { showSummary.value = false })
                    }
                    if (showDelete.value) {
                        DeleteAccountConfirmationDialog(
                            hasActiveLandlordLeases = true,
                            requiresPasswordReauth = true,
                            isRecentlyAuthenticated = { false },
                            onReauthenticateGoogle = { Result.success(Unit) },
                            onReauthenticatePassword = { Result.success(Unit) },
                            isBusy = false,
                            onDismiss = { showDelete.value = false },
                            onConfirmDelete = { _ -> deleteInvoked = true }
                        )
                    }
                }
            }
        }

        composeTestRule.onNodeWithTag("switch_screen_privacy").performScrollTo().performClick()
        assertEquals(false, screenPrivacyToggledTo)

        composeTestRule.onNodeWithTag("privacy_summary_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("privacy_summary_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Close").performClick()

        composeTestRule.onNodeWithTag("clear_cache_button").performScrollTo().performClick()
        assertTrue(clearedCache)

        composeTestRule.onNodeWithTag("delete_account_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("delete_account_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_delete_account_button").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("delete_account_confirm_input").performTextInput("DELETE")
        composeTestRule.onNodeWithTag("confirm_delete_account_button").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("delete_account_password_input").performTextInput("StrongPass123!")
        composeTestRule.onNodeWithTag("confirm_delete_account_button").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()
        assertTrue(deleteInvoked)
    }
}
