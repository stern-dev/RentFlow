package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.domain.finance.MlKitDocumentOcrParser
import com.example.domain.model.DigitalSignature
import com.example.domain.model.KycStatus
import com.example.domain.model.KycSubmission
import com.example.domain.model.KycSubmissionType
import com.example.domain.model.Lease
import com.example.domain.model.OwnershipProofCategory
import com.example.domain.model.PaymentReceiptPdf
import com.example.domain.model.UserProfile
import com.example.domain.security.IdentityVerificationHelper
import com.example.domain.security.TrustSealGenerator
import com.example.domain.security.TrustSealStatus
import com.example.ui.components.AdminKycReviewCard
import com.example.ui.components.IdVerifiedBadge
import com.example.ui.components.ProfileCompletenessKycCard
import com.example.ui.components.TrustSealBadgeChip
import com.example.ui.components.TrustSealVerifierDialog
import com.example.ui.components.VerifiedLandlordBadge
import com.example.ui.components.VerifiedPaybillBadge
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
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class CredibilityAndTrustSealTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `IdentityVerificationHelper validates phone ID shortcodes and profile completeness gate`() {
        assertTrue(IdentityVerificationHelper.isValidKenyanPhone("+254712345678"))
        assertTrue(IdentityVerificationHelper.isValidKenyanPhone("0712345678"))
        assertFalse(IdentityVerificationHelper.isValidKenyanPhone("12345"))

        assertTrue(IdentityVerificationHelper.isValidNationalIdOrPassport("34567890"))
        assertTrue(IdentityVerificationHelper.isValidNationalIdOrPassport("AK1234567"))
        assertFalse(IdentityVerificationHelper.isValidNationalIdOrPassport("123"))

        assertTrue(IdentityVerificationHelper.isValidShortcodePair("522522", null))
        assertFalse(IdentityVerificationHelper.isValidShortcodePair(null, null))
        assertFalse(IdentityVerificationHelper.isValidShortcodePair("0123", null))

        val incomplete = UserProfile(
            userId = "uid_1",
            fullName = "Amina Otieno",
            phoneNumber = "+254712345678",
            idNumber = "31234567",
            kycStatus = KycStatus.UNVERIFIED.name
        )
        val incompleteStatus = IdentityVerificationHelper.evaluateProfileCompleteness(incomplete)
        assertFalse(incompleteStatus.isComplete)
        assertEquals(2, incompleteStatus.completedStepsCount)

        val complete = incomplete.copy(
            emergencyContactName = "Peter Otieno",
            emergencyContactPhone = "+254722111222",
            kycStatus = KycStatus.OCR_VERIFIED.name,
            idScanDocId = "doc_scan_kyc_1"
        )
        val completeStatus = IdentityVerificationHelper.evaluateProfileCompleteness(complete)
        assertTrue(completeStatus.isComplete)
        assertEquals(4, completeStatus.completedStepsCount)
        assertTrue(complete.hasVerifiedIdentity())
    }

    @Test
    fun `MlKitDocumentOcrParser matchIdentityNumber detects matching and mismatched IDs`() {
        val rawIdCardText = """
            JAMHURI YA KENYA
            REPUBLIC OF KENYA
            IDENTITY CARD
            SERIAL NUMBER: 248192011
            ID NUMBER: 3456 7890
            FULL NAMES: AMINA OTIENO
        """.trimIndent()

        val matched = MlKitDocumentOcrParser.matchIdentityNumber(rawIdCardText, "34567890")
        assertTrue(matched.matched)
        assertEquals("34567890", matched.matchedCandidate)

        val mismatched = MlKitDocumentOcrParser.matchIdentityNumber(rawIdCardText, "99887766")
        assertFalse(mismatched.matched)
    }

    @Test
    fun `TrustSealGenerator verifies intact seals and flags tampered records`() {
        val baseLease = Lease(
            id = "lease_101",
            orgId = "org_1",
            propertyId = "prop_1",
            unitId = "unit_1",
            ownerUid = "landlord_1",
            tenantUid = "tenant_1",
            propertyName = "Kilimani Heights",
            unitNumber = "A4",
            rentCents = 4_500_000L,
            depositCents = 4_500_000L,
            startDateEpochMs = 1_700_000_000_000L,
            endDateEpochMs = 1_731_536_000_000L,
            dueDayOfMonth = 5L,
            landlordSignature = DigitalSignature(
                signerUid = "landlord_1",
                signerName = "David Kamau",
                signerRole = "LANDLORD",
                signedAtEpochMs = 1_700_000_001_000L
            ),
            tenantSignature = DigitalSignature(
                signerUid = "tenant_1",
                signerName = "Amina Otieno",
                signerRole = "TENANT",
                signedAtEpochMs = 1_700_000_002_000L
            ),
            tenantIdVerified = true,
            landlordIdVerified = true
        )
        val sealedLease = baseLease.copy(trustSealDigest = TrustSealGenerator.computeLeaseSeal(baseLease))
        assertEquals(TrustSealStatus.VERIFIED, TrustSealGenerator.verifyLeaseSeal(sealedLease).status)

        val tamperedLease = sealedLease.copy(rentCents = 9_900_000L)
        assertEquals(TrustSealStatus.MISMATCH, TrustSealGenerator.verifyLeaseSeal(tamperedLease).status)

        assertEquals(TrustSealStatus.NOT_ISSUED, TrustSealGenerator.verifyLeaseSeal(baseLease).status)

        val baseReceipt = PaymentReceiptPdf(
            id = "rcpt_1",
            receiptNumber = "RCP-2026-0001",
            invoiceId = "inv_1",
            invoiceNumber = "INV-2026-0001",
            leaseId = "lease_101",
            orgId = "org_1",
            propertyId = "prop_1",
            unitId = "unit_1",
            tenantUid = "tenant_1",
            totalPaidCents = 4_500_000L,
            totalDueCents = 4_500_000L,
            paidAtEpochMs = 1_700_100_000_000L,
            paymentReferenceCode = "TJK891AB23",
            paymentMethod = "M-Pesa Paybill"
        )
        val sealedReceipt = baseReceipt.copy(trustSealDigest = TrustSealGenerator.computeReceiptSeal(baseReceipt))
        assertEquals(TrustSealStatus.VERIFIED, TrustSealGenerator.verifyReceiptSeal(sealedReceipt).status)
        assertEquals(
            TrustSealStatus.MISMATCH,
            TrustSealGenerator.verifyReceiptSeal(sealedReceipt.copy(totalPaidCents = 1_000_000L)).status
        )
    }

    @Test
    fun `ProfileCompletenessKycCard badges and TrustSealVerifierDialog render and respond cleanly`() {
        var launchClicked = false
        val profile = UserProfile(
            userId = "uid_1",
            fullName = "Amina Otieno",
            phoneNumber = "+254712345678",
            idNumber = "34567890",
            emergencyContactName = "Peter Otieno",
            emergencyContactPhone = "+254722111222",
            kycStatus = KycStatus.OCR_VERIFIED.name,
            idScanDocId = "scan_1"
        )
        val completeness = IdentityVerificationHelper.evaluateProfileCompleteness(profile)
        val lease = Lease(
            id = "lease_sealed",
            orgId = "org_1",
            propertyId = "prop_1",
            unitId = "unit_1",
            ownerUid = "landlord_1",
            tenantUid = "tenant_1",
            propertyName = "Westlands Court",
            unitNumber = "B2",
            rentCents = 3_500_000L,
            depositCents = 3_500_000L,
            startDateEpochMs = 1_700_000_000_000L,
            endDateEpochMs = 1_731_536_000_000L
        )
        val sealed = lease.copy(trustSealDigest = TrustSealGenerator.computeLeaseSeal(lease))
        val verification = TrustSealGenerator.verifyLeaseSeal(sealed)

        composeTestRule.setContent {
            RentFlowTheme {
                var showSealDialog by remember { mutableStateOf(false) }
                Column {
                    ProfileCompletenessKycCard(
                        profile = profile,
                        completeness = completeness,
                        latestIdentitySubmission = null,
                        onLaunchKycScanner = { launchClicked = true }
                    )
                    IdVerifiedBadge(verified = true)
                    VerifiedLandlordBadge()
                    VerifiedPaybillBadge()
                    TrustSealBadgeChip(
                        verification = verification,
                        onClick = { showSealDialog = true }
                    )
                    if (showSealDialog) {
                        TrustSealVerifierDialog(
                            verification = verification,
                            onDismiss = { showSealDialog = false }
                        )
                    }
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_completeness_kyc_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("badge_id_verified").assertIsDisplayed()
        composeTestRule.onNodeWithTag("badge_verified_landlord").assertIsDisplayed()
        composeTestRule.onNodeWithTag("badge_verified_paybill").assertIsDisplayed()

        composeTestRule.onNodeWithTag("launch_identity_kyc_scanner_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(launchClicked)

        composeTestRule.onNodeWithTag("trust_seal_badge_chip").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("trust_seal_verifier_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("trust_seal_dialog_close").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("trust_seal_verifier_dialog").assertDoesNotExist()
    }

    @Test
    fun `AdminKycReviewCard triggers approve and reject actions for pending submissions`() {
        var approved = false
        var rejected = false
        val sub = KycSubmission(
            id = "kyc_sub_1",
            applicantUid = "uid_landlord",
            applicantName = "David Kamau",
            applicantPhone = "+254711000222",
            submissionType = KycSubmissionType.LANDLORD_OWNERSHIP_KYC.name,
            orgId = "org_1",
            orgName = "Kilimani Homes",
            ownershipProofCategory = OwnershipProofCategory.TITLE_DEED.name,
            mpesaShortcode = "522522",
            status = KycStatus.PENDING_ADMIN_REVIEW.name,
            submittedAtEpochMs = 1_700_000_000_000L
        )

        composeTestRule.setContent {
            RentFlowTheme {
                AdminKycReviewCard(
                    submission = sub,
                    isBusy = false,
                    onApprove = { approved = true },
                    onRequestReject = { rejected = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_kyc_card_kyc_sub_1").assertIsDisplayed()
        composeTestRule.onNodeWithText("David Kamau").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_kyc_approve_kyc_sub_1").assertHeightIsAtLeast(48.dp).performClick()
        composeTestRule.onNodeWithTag("admin_kyc_reject_kyc_sub_1").assertHeightIsAtLeast(48.dp).performClick()
        assertTrue(approved)
        assertTrue(rejected)
    }
}
