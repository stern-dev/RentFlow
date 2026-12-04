package com.example

import com.example.domain.finance.MlKitDocumentOcrParser
import com.example.domain.model.DigitalSignature
import com.example.domain.model.KycStatus
import com.example.domain.model.Lease
import com.example.domain.model.PaymentReceiptPdf
import com.example.domain.model.UserProfile
import com.example.domain.security.IdentityVerificationHelper
import com.example.domain.security.TrustSealGenerator
import com.example.domain.security.TrustSealStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CredibilityDomainLogicTest {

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
}
