package com.example.domain.security

import com.example.domain.model.Lease
import com.example.domain.model.PaymentReceiptPdf
import java.security.MessageDigest

enum class TrustSealStatus(val label: String) {
    VERIFIED("Tamper-Evident Seal Verified"),
    NOT_ISSUED("Legacy Record — No Seal Recorded"),
    MISMATCH("Checksum Mismatch — Review Required")
}

data class TrustSealVerification(
    val status: TrustSealStatus,
    val storedDigest: String?,
    val recomputedDigest: String,
    val subjectLabel: String,
    val verifiedDetails: List<Pair<String, String>>
) {
    val isVerified: Boolean
        get() = status == TrustSealStatus.VERIFIED
}

object TrustSealGenerator {

    private const val SEAL_PREFIX = "SEAL-"

    fun sha256Hex(payload: String): String {
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest(payload.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02X".format(it) }
    }

    fun formatSealDigest(canonicalPayload: String): String {
        val hex = sha256Hex(canonicalPayload).take(24)
        return "$SEAL_PREFIX${hex.chunked(4).joinToString("-")}"
    }

    fun computeLeasePayload(lease: Lease): String = listOf(
        "LEASE_V1",
        lease.id.trim(),
        lease.orgId.trim(),
        lease.propertyId.trim(),
        lease.unitId.trim(),
        lease.ownerUid.trim(),
        lease.tenantUid.trim(),
        lease.rentCents.toString(),
        lease.depositCents.toString(),
        lease.startDateEpochMs.toString(),
        lease.endDateEpochMs.toString(),
        lease.dueDayOfMonth.toString(),
        lease.landlordSignature?.signedAtEpochMs?.toString() ?: "0",
        lease.tenantSignature?.signedAtEpochMs?.toString() ?: "0"
    ).joinToString("|")

    fun computeLeaseSeal(lease: Lease): String =
        formatSealDigest(computeLeasePayload(lease))

    fun verifyLeaseSeal(lease: Lease): TrustSealVerification {
        val recomputed = computeLeaseSeal(lease)
        val stored = lease.trustSealDigest?.trim()?.takeIf { it.isNotBlank() }
        val status = when {
            stored == null -> TrustSealStatus.NOT_ISSUED
            stored == recomputed -> TrustSealStatus.VERIFIED
            else -> TrustSealStatus.MISMATCH
        }
        val details = buildList {
            add("Lease ID" to lease.id.ifBlank { "Pending" })
            add("Property / Unit" to "${lease.propertyName} • Unit ${lease.unitNumber}")
            add("Monthly Rent (KES)" to (lease.rentCents / 100L).toString())
            add("Security Deposit (KES)" to (lease.depositCents / 100L).toString())
            add("Landlord Signed" to (lease.landlordSignature?.let { "${it.signerName} (${it.signedAtEpochMs})" } ?: "Pending"))
            add("Tenant Signed" to (lease.tenantSignature?.let { "${it.signerName} (${it.signedAtEpochMs})" } ?: "Pending"))
            add("ID KYC Parity" to "Tenant ${if (lease.tenantIdVerified) "Verified" else "Unverified"} • Landlord ${if (lease.landlordIdVerified) "Verified" else "Unverified"}")
        }
        return TrustSealVerification(
            status = status,
            storedDigest = stored,
            recomputedDigest = recomputed,
            subjectLabel = "Tenancy Agreement • Unit ${lease.unitNumber}",
            verifiedDetails = details
        )
    }

    fun computeReceiptPayload(receipt: PaymentReceiptPdf): String = listOf(
        "RECEIPT_V1",
        receipt.id.trim(),
        receipt.receiptNumber.trim(),
        receipt.invoiceId.trim(),
        receipt.leaseId.trim(),
        receipt.orgId.trim(),
        receipt.propertyId.trim(),
        receipt.unitId.trim(),
        receipt.tenantUid.trim(),
        receipt.totalPaidCents.toString(),
        receipt.totalDueCents.toString(),
        receipt.paidAtEpochMs.toString(),
        receipt.paymentReferenceCode?.trim()?.uppercase().orEmpty(),
        receipt.paymentMethod?.trim().orEmpty()
    ).joinToString("|")

    fun computeReceiptSeal(receipt: PaymentReceiptPdf): String =
        formatSealDigest(computeReceiptPayload(receipt))

    fun verifyReceiptSeal(receipt: PaymentReceiptPdf): TrustSealVerification {
        val recomputed = computeReceiptSeal(receipt)
        val stored = receipt.trustSealDigest?.trim()?.takeIf { it.isNotBlank() }
        val status = when {
            stored == null -> TrustSealStatus.NOT_ISSUED
            stored == recomputed -> TrustSealStatus.VERIFIED
            else -> TrustSealStatus.MISMATCH
        }
        val details = buildList {
            add("Receipt Number" to receipt.receiptNumber)
            add("Invoice Ref" to receipt.invoiceNumber)
            add("Paid Amount (KES)" to (receipt.totalPaidCents / 100L).toString())
            add("Payment Reference" to (receipt.paymentReferenceCode ?: "Ledger Settlement"))
            add("Payment Method" to (receipt.paymentMethod ?: "Verified Settlement"))
            add("Issued By" to receipt.generatedByName)
        }
        return TrustSealVerification(
            status = status,
            storedDigest = stored,
            recomputedDigest = recomputed,
            subjectLabel = "Payment Receipt • ${receipt.receiptNumber}",
            verifiedDetails = details
        )
    }
}
