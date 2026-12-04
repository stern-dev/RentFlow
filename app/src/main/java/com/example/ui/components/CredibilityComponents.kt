package com.example.ui.components

import android.app.Activity
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.finance.CurrencyUtils
import com.example.domain.finance.IdOcrMatchResult
import com.example.domain.finance.MlKitDocumentOcrParser
import com.example.domain.model.KycStatus
import com.example.domain.model.KycSubmission
import com.example.domain.model.KycSubmissionType
import com.example.domain.model.Organization
import com.example.domain.model.OwnershipProofCategory
import com.example.domain.model.OwnershipVerificationStatus
import com.example.domain.model.ScanFilterMode
import com.example.domain.model.ScannedDocument
import com.example.domain.model.UserProfile
import com.example.domain.security.IdentityVerificationHelper
import com.example.domain.security.ProfileCompletenessStatus
import com.example.domain.security.TrustSealStatus
import com.example.domain.security.TrustSealVerification
import com.example.ui.media.DocumentScanProcessor
import com.example.ui.media.MlKitDocumentScannerHelper
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MpesaEmerald
import com.example.ui.theme.MpesaEmeraldContainerDark
import com.example.ui.theme.MpesaEmeraldContainerLight
import com.example.ui.theme.MpesaEmeraldLight
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusErrorBgDark
import com.example.ui.theme.StatusErrorLight
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusInfoBgDark
import com.example.ui.theme.StatusInfoLight
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusSuccessBgDark
import com.example.ui.theme.StatusSuccessLight
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.StatusWarningBgDark
import com.example.ui.theme.StatusWarningLight
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.launch

@Composable
fun IdVerifiedBadge(
    verified: Boolean,
    label: String? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val bg = if (verified) {
        if (isDark) StatusSuccessBgDark else StatusSuccessBg
    } else {
        if (isDark) StatusWarningBgDark else StatusWarningBg
    }
    val fg = if (verified) {
        if (isDark) StatusSuccessLight else StatusSuccess
    } else {
        if (isDark) StatusWarningLight else StatusWarning
    }
    val text = label ?: stringResource(if (verified) R.string.badge_id_verified else R.string.badge_id_unverified)
    Surface(
        color = bg,
        border = BorderStroke(0.5.dp, fg.copy(alpha = if (isDark) 0.35f else 0.25f)),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier.testTag(if (verified) "badge_id_verified" else "badge_id_unverified")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = if (verified) Icons.Filled.VerifiedUser else Icons.Filled.Badge,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun VerifiedLandlordBadge(
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val bg = if (isDark) StatusSuccessBgDark else StatusSuccessBg
    val fg = if (isDark) StatusSuccessLight else StatusSuccess
    Surface(
        color = bg,
        border = BorderStroke(0.5.dp, fg.copy(alpha = 0.28f)),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier.testTag("badge_verified_landlord")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Verified,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = stringResource(R.string.badge_verified_landlord),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
fun VerifiedPaybillBadge(
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val bg = if (isDark) MpesaEmeraldContainerDark else MpesaEmeraldContainerLight
    val fg = if (isDark) MpesaEmeraldLight else MpesaEmerald
    Surface(
        color = bg,
        border = BorderStroke(0.5.dp, fg.copy(alpha = 0.30f)),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier.testTag("badge_verified_paybill")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.GppGood,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = stringResource(R.string.badge_verified_paybill),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
fun KycStatusPill(
    status: KycStatus,
    modifier: Modifier = Modifier
) {
    val tone = when (status) {
        KycStatus.OCR_VERIFIED, KycStatus.ADMIN_APPROVED -> PillTone.SUCCESS
        KycStatus.PENDING_ADMIN_REVIEW -> PillTone.WARNING
        KycStatus.REJECTED -> PillTone.ERROR
        KycStatus.UNVERIFIED -> PillTone.NEUTRAL
    }
    StatusPill(label = status.label, tone = tone, modifier = modifier)
}

@Composable
fun TrustSealBadgeChip(
    verification: TrustSealVerification,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val (bg, fg, label, icon) = when (verification.status) {
        TrustSealStatus.VERIFIED -> Quad(
            if (isDark) StatusSuccessBgDark else StatusSuccessBg,
            if (isDark) StatusSuccessLight else StatusSuccess,
            stringResource(R.string.trust_seal_verified),
            Icons.Filled.Lock
        )
        TrustSealStatus.NOT_ISSUED -> Quad(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            stringResource(R.string.trust_seal_legacy),
            Icons.Filled.Security
        )
        TrustSealStatus.MISMATCH -> Quad(
            if (isDark) StatusErrorBgDark else StatusErrorBg,
            if (isDark) StatusErrorLight else StatusError,
            stringResource(R.string.trust_seal_mismatch),
            Icons.Filled.WarningAmber
        )
    }

    Surface(
        color = bg,
        border = BorderStroke(0.75.dp, fg.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag("trust_seal_badge_chip")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun TrustSealVerifierDialog(
    verification: TrustSealVerification,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val statusColor = when (verification.status) {
        TrustSealStatus.VERIFIED -> if (isDark) StatusSuccessLight else StatusSuccess
        TrustSealStatus.NOT_ISSUED -> MaterialTheme.colorScheme.onSurfaceVariant
        TrustSealStatus.MISMATCH -> if (isDark) StatusErrorLight else StatusError
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("trust_seal_verifier_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (verification.isVerified) Icons.Filled.GppGood else Icons.Filled.Security,
                    contentDescription = null,
                    tint = statusColor
                )
                Text(stringResource(R.string.trust_seal_dialog_title))
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = verification.subjectLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    color = statusColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Text(
                            text = verification.status.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = statusColor
                        )
                        Text(
                            text = when (verification.status) {
                                TrustSealStatus.VERIFIED ->
                                    "Cryptographic SHA-256 fingerprint matches the sealed record fields and timestamps."
                                TrustSealStatus.NOT_ISSUED ->
                                    "This record was created before cryptographic trust seals were introduced. Re-exporting or updating new records automatically issues a seal."
                                TrustSealStatus.MISMATCH ->
                                    "One or more financial terms or signature timestamps differ from the stored seal checksum. Contact an administrator before relying on this copy."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Text(
                            text = "Recorded Seal Digest",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = verification.storedDigest ?: "Not recorded",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Live Recomputed Checksum",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = verification.recomputedDigest,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = statusColor
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                verification.verifiedDetails.forEach { (k, v) ->
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = k,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = v,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("trust_seal_dialog_close")
            ) {
                Text("Done")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileCompletenessKycCard(
    profile: UserProfile,
    completeness: ProfileCompletenessStatus,
    latestIdentitySubmission: KycSubmission?,
    onLaunchKycScanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val status = profile.kycStatusEnum()
    val progress = completeness.completedStepsCount.toFloat() / completeness.totalStepsCount.coerceAtLeast(1)

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = translucentCardSurfaceColor()),
        border = BorderStroke(
            width = 1.dp,
            color = if (completeness.isComplete) StatusSuccess.copy(alpha = 0.45f) else StatusWarning.copy(alpha = 0.45f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_completeness_kyc_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (completeness.isComplete) Icons.Filled.VerifiedUser else Icons.Filled.Badge,
                        contentDescription = null,
                        tint = if (completeness.isComplete) StatusSuccess else StatusWarning
                    )
                    Text(
                        text = stringResource(R.string.kyc_profile_gate_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                KycStatusPill(status = status)
            }

            Text(
                text = stringResource(R.string.kyc_profile_gate_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LinearProgressIndicator(
                progress = { progress },
                color = if (completeness.isComplete) StatusSuccess else MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RequirementCheckChip("Kenyan Phone", completeness.hasValidPhone)
                RequirementCheckChip("Emergency Contact", completeness.hasEmergencyContact)
                RequirementCheckChip("ID / Passport No.", completeness.hasValidIdNumber)
                RequirementCheckChip("ML Kit ID Scan", completeness.hasVerifiedIdScan)
            }

            val reviewNote = profile.kycReviewNote ?: latestIdentitySubmission?.reviewNote
            if (!reviewNote.isNullOrBlank() && (status == KycStatus.REJECTED || status == KycStatus.ADMIN_APPROVED)) {
                Surface(
                    color = if (status == KycStatus.REJECTED) StatusErrorBg else StatusSuccessBg,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Admin Note: $reviewNote",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (status == KycStatus.REJECTED) StatusError else StatusSuccess,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Button(
                onClick = onLaunchKycScanner,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (completeness.isComplete) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("launch_identity_kyc_scanner_button")
            ) {
                Icon(Icons.Filled.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        if (profile.hasVerifiedIdentity()) R.string.kyc_rescan_id else R.string.kyc_launch_scanner
                    )
                )
            }
        }
    }
}

@Composable
private fun RequirementCheckChip(label: String, satisfied: Boolean) {
    val isDark = LocalIsDarkTheme.current
    val bg = if (satisfied) {
        if (isDark) StatusSuccessBgDark else StatusSuccessBg
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = if (satisfied) {
        if (isDark) StatusSuccessLight else StatusSuccess
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = if (satisfied) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LandlordOwnershipKycCard(
    organizations: List<Organization>,
    submissions: List<KycSubmission>,
    onLaunchOwnershipKyc: (Organization) -> Unit,
    modifier: Modifier = Modifier
) {
    if (organizations.isEmpty()) return

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = translucentCardSurfaceColor()),
        border = BorderStroke(1.dp, translucentCardBorder()),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("landlord_ownership_kyc_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Text(stringResource(R.string.kyc_ownership_card_title), style = MaterialTheme.typography.titleMedium)
                }
                val verifiedCount = organizations.count { it.verified && it.paybillVerified }
                StatusPill(
                    label = "$verifiedCount/${organizations.size} Verified",
                    tone = if (verifiedCount == organizations.size) PillTone.SUCCESS else PillTone.INFO
                )
            }

            Text(
                text = stringResource(R.string.kyc_ownership_card_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            organizations.forEach { org ->
                val ownershipStatus = org.ownershipStatusEnum()
                val latestOrgSub = submissions.firstOrNull {
                    it.submissionTypeEnum() == KycSubmissionType.LANDLORD_OWNERSHIP_KYC && it.orgId == org.id
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(org.name, style = MaterialTheme.typography.titleSmall)
                                val shortcodeText = listOfNotNull(
                                    org.mpesaPaybill?.takeIf { it.isNotBlank() }?.let { "Paybill $it" },
                                    org.mpesaTill?.takeIf { it.isNotBlank() }?.let { "Till $it" }
                                ).joinToString(" • ").ifBlank { "No M-Pesa Paybill/Till registered" }
                                Text(
                                    text = shortcodeText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                label = ownershipStatus.label,
                                tone = when (ownershipStatus) {
                                    OwnershipVerificationStatus.VERIFIED -> PillTone.SUCCESS
                                    OwnershipVerificationStatus.PENDING_REVIEW -> PillTone.WARNING
                                    OwnershipVerificationStatus.REJECTED -> PillTone.ERROR
                                    OwnershipVerificationStatus.UNVERIFIED -> PillTone.NEUTRAL
                                }
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (org.verified) VerifiedLandlordBadge()
                            if (org.paybillVerified) VerifiedPaybillBadge()
                        }
                        latestOrgSub?.reviewNote?.takeIf { it.isNotBlank() }?.let { note ->
                            Text(
                                text = "Review Note: $note",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = { onLaunchOwnershipKyc(org) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("ownership_kyc_org_${org.id}")
                        ) {
                            Icon(Icons.Filled.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (org.verified && org.paybillVerified) {
                                    "Update Ownership & Paybill Proof"
                                } else {
                                    stringResource(R.string.kyc_ownership_submit_cta)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun IdentityKycScannerDialog(
    currentUser: UserProfile,
    initialFullName: String,
    initialPhone: String,
    initialIdNumber: String,
    initialEmergencyName: String,
    initialEmergencyPhone: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmitKyc: (
        fullName: String,
        phoneNumber: String,
        emergencyContactName: String,
        emergencyContactPhone: String,
        idNumber: String,
        pageImageRefs: List<String>,
        ocrMatch: IdOcrMatchResult,
        ocrExtractedText: String?
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fullName by remember { mutableStateOf(initialFullName) }
    var phone by remember { mutableStateOf(initialPhone) }
    var idNumber by remember { mutableStateOf(initialIdNumber) }
    var emergencyName by remember { mutableStateOf(initialEmergencyName) }
    var emergencyPhone by remember { mutableStateOf(initialEmergencyPhone) }

    val capturedPages = remember { mutableStateListOf<Bitmap>() }
    var ocrRawText by remember { mutableStateOf("") }
    var processingScan by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val ocrMatch = remember(ocrRawText, idNumber) {
        if (ocrRawText.isBlank()) null
        else MlKitDocumentOcrParser.matchIdentityNumber(ocrRawText, idNumber)
    }

    fun runOnDeviceOcr(bitmaps: List<Bitmap>) {
        if (bitmaps.isEmpty()) return
        scope.launch {
            processingScan = true
            MlKitDocumentScannerHelper.recognizeTextWithRawFromBitmaps(
                bitmaps = bitmaps,
                hintType = com.example.domain.model.DocumentType.TENANT_ID_KYC
            ).fold(
                onSuccess = { outcome ->
                    ocrRawText = outcome.rawText
                    localError = null
                },
                onFailure = { err ->
                    localError = err.localizedMessage ?: "Unable to extract text from ID scan."
                }
            )
            processingScan = false
        }
    }

    val mlKitScannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK || result.data == null) return@rememberLauncherForActivityResult
        val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data) ?: return@rememberLauncherForActivityResult
        val uris = scanResult.pages?.map { it.imageUri }.orEmpty()
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            processingScan = true
            localError = null
            val added = mutableListOf<Bitmap>()
            for (uri in uris) {
                if (capturedPages.size + added.size >= 2) break
                DocumentScanProcessor.decodeUriForEditing(context, uri)?.let(added::add)
            }
            if (added.isNotEmpty()) {
                capturedPages.addAll(added)
                runOnDeviceOcr(capturedPages.toList())
            } else {
                processingScan = false
                localError = "Unable to decode scanned ID page."
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            processingScan = true
            localError = null
            val bmp = DocumentScanProcessor.decodeUriForEditing(context, uri)
            if (bmp != null) {
                if (capturedPages.size >= 2) {
                    capturedPages.removeAt(0)
                }
                capturedPages.add(bmp)
                runOnDeviceOcr(capturedPages.toList())
            } else {
                processingScan = false
                localError = "Could not load image from gallery."
            }
        }
    }

    val canSubmit = !isBusy && !processingScan && capturedPages.isNotEmpty()

    AlertDialog(
        onDismissRequest = { if (!isBusy && !processingScan) onDismiss() },
        modifier = Modifier.testTag("identity_kyc_scanner_dialog"),
        title = { Text("National ID / Passport Verification") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (!localError.isNullOrBlank()) {
                    ErrorBannerCard(localError!!)
                }

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; localError = null },
                    label = { Text("Full Legal Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("kyc_full_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it; localError = null },
                    label = { Text("Kenyan Phone (+254...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("kyc_phone_input")
                )
                OutlinedTextField(
                    value = idNumber,
                    onValueChange = { idNumber = it; localError = null },
                    label = { Text("National ID / Passport Number") },
                    supportingText = {
                        Text("Must match the printed document ID for instant ML Kit approval.")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("kyc_id_number_input")
                )
                OutlinedTextField(
                    value = emergencyName,
                    onValueChange = { emergencyName = it; localError = null },
                    label = { Text("Emergency Contact Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("kyc_emergency_name_input")
                )
                OutlinedTextField(
                    value = emergencyPhone,
                    onValueChange = { emergencyPhone = it; localError = null },
                    label = { Text("Emergency Contact Kenyan Phone") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("kyc_emergency_phone_input")
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                Text("Step 2: Scan ID Front / Back (Max 2 Pages)", style = MaterialTheme.typography.titleSmall)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val activity = MlKitDocumentScannerHelper.findActivity(context)
                            if (activity == null) {
                                localError = "Scanner host activity unavailable. Use Gallery Photo below."
                                return@Button
                            }
                            scope.launch {
                                processingScan = true
                                MlKitDocumentScannerHelper.requestScannerIntentSender(
                                    activity = activity,
                                    remainingPages = (2 - capturedPages.size).coerceIn(1, 2)
                                ).fold(
                                    onSuccess = { sender ->
                                        mlKitScannerLauncher.launch(IntentSenderRequest.Builder(sender).build())
                                    },
                                    onFailure = {
                                        localError = "ML Kit Document Scanner unavailable on this device. Use Gallery Photo."
                                    }
                                )
                                processingScan = false
                            }
                        },
                        enabled = !isBusy && !processingScan && capturedPages.size < 2,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("kyc_mlkit_scan_btn")
                    ) {
                        Icon(Icons.Filled.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ML Kit Scan", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isBusy && !processingScan,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("kyc_gallery_pick_btn")
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Gallery", maxLines = 1)
                    }
                }

                if (processingScan) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Scanning ID and matching number via ML Kit OCR…", style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (capturedPages.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(capturedPages) { idx, bmp ->
                            Box(
                                modifier = Modifier
                                    .size(width = 110.dp, height = 74.dp)
                                    .clip(MaterialTheme.shapes.small)
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Scanned ID page ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(74.dp)
                                )
                                IconButton(
                                    onClick = {
                                        capturedPages.removeAt(idx)
                                        if (capturedPages.isEmpty()) ocrRawText = "" else runOnDeviceOcr(capturedPages.toList())
                                    },
                                    modifier = Modifier.align(Alignment.TopEnd).size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove page ${idx + 1}",
                                        tint = StatusError
                                    )
                                }
                            }
                        }
                    }
                }

                ocrMatch?.let { match ->
                    Surface(
                        color = if (match.matched) StatusSuccessBg else StatusWarningBg,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().testTag("kyc_ocr_match_banner")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Text(
                                text = if (match.matched) {
                                    "OCR Match Confirmed — Instant Verification Eligible"
                                } else {
                                    "OCR Check Did Not Auto-Match — Submits to Admin KYC Queue"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (match.matched) StatusSuccess else StatusWarning
                            )
                            Text(
                                text = match.summaryReason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = fullName.trim()
                    val cleanEmergencyName = emergencyName.trim()
                    when {
                        cleanName.length < 2 -> localError = "Enter your full legal name."
                        !IdentityVerificationHelper.isValidKenyanPhone(phone) ->
                            localError = "Enter a valid Kenyan phone number (+2547... / 07...)."
                        !IdentityVerificationHelper.isValidNationalIdOrPassport(idNumber) ->
                            localError = "Enter a valid National ID (6-9 digits) or Passport (6-12 alphanumeric characters)."
                        cleanEmergencyName.length < 2 || !IdentityVerificationHelper.isValidKenyanPhone(emergencyPhone) ->
                            localError = "Enter a valid emergency contact name and Kenyan phone number."
                        capturedPages.isEmpty() ->
                            localError = "Scan or upload your National ID or Passport first."
                        else -> {
                            scope.launch {
                                processingScan = true
                                val compressed = DocumentScanProcessor.compressPagesToBudget(
                                    pages = capturedPages.toList(),
                                    maxTotalChars = ScannedDocument.MAX_TOTAL_PAYLOAD_CHARS,
                                    maxPerPageChars = ScannedDocument.MAX_SINGLE_PAGE_CHARS
                                )
                                processingScan = false
                                compressed.fold(
                                    onSuccess = { refs ->
                                        val finalMatch = ocrMatch ?: MlKitDocumentOcrParser.matchIdentityNumber(
                                            rawText = ocrRawText,
                                            enteredId = idNumber
                                        )
                                        onSubmitKyc(
                                            cleanName,
                                            IdentityVerificationHelper.formatCanonicalKenyanPhone(phone),
                                            cleanEmergencyName,
                                            IdentityVerificationHelper.formatCanonicalKenyanPhone(emergencyPhone),
                                            IdentityVerificationHelper.normalizeIdNumber(idNumber),
                                            refs,
                                            finalMatch,
                                            ocrRawText.takeIf { it.isNotBlank() }
                                        )
                                    },
                                    onFailure = { err ->
                                        localError = err.localizedMessage ?: "Failed to compress ID images."
                                    }
                                )
                            }
                        }
                    }
                },
                enabled = canSubmit,
                modifier = Modifier.heightIn(min = 48.dp).testTag("kyc_submit_button")
            ) {
                Text(
                    if (ocrMatch?.matched == true) "Verify & Save" else "Submit for Review"
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy && !processingScan,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LandlordOwnershipKycDialog(
    initialOrg: Organization,
    organizations: List<Organization>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmitOwnershipKyc: (
        org: Organization,
        category: OwnershipProofCategory,
        mpesaPaybill: String?,
        mpesaTill: String?,
        pageImageRefs: List<String>,
        ocrExtractedText: String?
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedOrg by remember(initialOrg) { mutableStateOf(initialOrg) }
    var selectedCategory by remember { mutableStateOf(OwnershipProofCategory.TITLE_DEED) }
    var paybill by remember(selectedOrg.id) { mutableStateOf(selectedOrg.mpesaPaybill.orEmpty()) }
    var till by remember(selectedOrg.id) { mutableStateOf(selectedOrg.mpesaTill.orEmpty()) }

    val capturedPages = remember { mutableStateListOf<Bitmap>() }
    var ocrRawText by remember { mutableStateOf("") }
    var processingScan by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    fun extractDocText(bitmaps: List<Bitmap>) {
        if (bitmaps.isEmpty()) return
        scope.launch {
            processingScan = true
            MlKitDocumentScannerHelper.recognizeTextWithRawFromBitmaps(
                bitmaps = bitmaps,
                hintType = com.example.domain.model.DocumentType.OTHER
            ).onSuccess { outcome ->
                ocrRawText = outcome.rawText
            }
            processingScan = false
        }
    }

    val mlKitScannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK || result.data == null) return@rememberLauncherForActivityResult
        val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data) ?: return@rememberLauncherForActivityResult
        val uris = scanResult.pages?.map { it.imageUri }.orEmpty()
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            processingScan = true
            localError = null
            val added = mutableListOf<Bitmap>()
            for (uri in uris) {
                if (capturedPages.size + added.size >= 3) break
                DocumentScanProcessor.decodeUriForEditing(context, uri)?.let(added::add)
            }
            if (added.isNotEmpty()) {
                capturedPages.addAll(added)
                extractDocText(capturedPages.toList())
            } else {
                processingScan = false
                localError = "Unable to decode scanned ownership document."
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            processingScan = true
            localError = null
            val bmp = DocumentScanProcessor.decodeUriForEditing(context, uri)
            if (bmp != null) {
                if (capturedPages.size >= 3) {
                    capturedPages.removeAt(0)
                }
                capturedPages.add(bmp)
                extractDocText(capturedPages.toList())
            } else {
                processingScan = false
                localError = "Could not decode selected document image."
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy && !processingScan) onDismiss() },
        modifier = Modifier.testTag("landlord_ownership_kyc_dialog"),
        title = { Text("Verify Ownership & M-Pesa Paybill") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (!localError.isNullOrBlank()) ErrorBannerCard(localError!!)

                if (organizations.size > 1) {
                    Text("Organization", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        organizations.forEach { org ->
                            FilterChip(
                                selected = selectedOrg.id == org.id,
                                onClick = {
                                    selectedOrg = org
                                    paybill = org.mpesaPaybill.orEmpty()
                                    till = org.mpesaTill.orEmpty()
                                },
                                label = { Text(org.name) }
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Organization: ${selectedOrg.name}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                Text("Ownership Proof Document Type", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OwnershipProofCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = paybill,
                    onValueChange = { paybill = it.filter { ch -> ch.isDigit() }.take(7); localError = null },
                    label = { Text("Safaricom M-Pesa Paybill (5–7 digits)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ownership_paybill_input")
                )
                OutlinedTextField(
                    value = till,
                    onValueChange = { till = it.filter { ch -> ch.isDigit() }.take(7); localError = null },
                    label = { Text("M-Pesa Buy Goods Till (5–7 digits)") },
                    singleLine = true,
                    supportingText = { Text("Provide a valid Paybill, Till, or both.") },
                    modifier = Modifier.fillMaxWidth().testTag("ownership_till_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val activity = MlKitDocumentScannerHelper.findActivity(context)
                            if (activity == null) {
                                localError = "Scanner host unavailable. Use Gallery Photo."
                                return@Button
                            }
                            scope.launch {
                                processingScan = true
                                MlKitDocumentScannerHelper.requestScannerIntentSender(
                                    activity = activity,
                                    remainingPages = (3 - capturedPages.size).coerceIn(1, 3)
                                ).fold(
                                    onSuccess = { sender ->
                                        mlKitScannerLauncher.launch(IntentSenderRequest.Builder(sender).build())
                                    },
                                    onFailure = {
                                        localError = "ML Kit scanner unavailable. Import photo from Gallery."
                                    }
                                )
                                processingScan = false
                            }
                        },
                        enabled = !isBusy && !processingScan && capturedPages.size < 3,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Scan Proof", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isBusy && !processingScan,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Gallery", maxLines = 1)
                    }
                }

                if (capturedPages.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(capturedPages) { idx, bmp ->
                            Box(
                                modifier = Modifier
                                    .size(width = 100.dp, height = 72.dp)
                                    .clip(MaterialTheme.shapes.small)
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Ownership proof page ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(72.dp)
                                )
                                IconButton(
                                    onClick = { capturedPages.removeAt(idx) },
                                    modifier = Modifier.align(Alignment.TopEnd).size(28.dp)
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Remove page", tint = StatusError)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanPaybill = paybill.trim().takeIf { it.isNotEmpty() }
                    val cleanTill = till.trim().takeIf { it.isNotEmpty() }
                    when {
                        !IdentityVerificationHelper.isValidShortcodePair(cleanPaybill, cleanTill) ->
                            localError = "Provide at least one valid 5–7 digit M-Pesa Paybill or Till."
                        capturedPages.isEmpty() ->
                            localError = "Scan or upload at least one page of your ownership proof."
                        else -> {
                            scope.launch {
                                processingScan = true
                                val compressed = DocumentScanProcessor.compressPagesToBudget(
                                    pages = capturedPages.toList(),
                                    maxTotalChars = ScannedDocument.MAX_TOTAL_PAYLOAD_CHARS,
                                    maxPerPageChars = ScannedDocument.MAX_SINGLE_PAGE_CHARS
                                )
                                processingScan = false
                                compressed.fold(
                                    onSuccess = { refs ->
                                        onSubmitOwnershipKyc(
                                            selectedOrg,
                                            selectedCategory,
                                            cleanPaybill,
                                            cleanTill,
                                            refs,
                                            ocrRawText.takeIf { it.isNotBlank() }
                                        )
                                    },
                                    onFailure = { err ->
                                        localError = err.localizedMessage ?: "Failed to compress document pages."
                                    }
                                )
                            }
                        }
                    }
                },
                enabled = !isBusy && !processingScan && capturedPages.isNotEmpty(),
                modifier = Modifier.heightIn(min = 48.dp).testTag("ownership_kyc_submit_button")
            ) {
                Text("Submit to Admin")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy && !processingScan,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminKycReviewCard(
    submission: KycSubmission,
    isBusy: Boolean,
    onApprove: () -> Unit,
    onRequestReject: () -> Unit,
    modifier: Modifier = Modifier
) {
    val subType = submission.submissionTypeEnum()
    val status = submission.statusEnum()
    val thumbnails = remember(submission.id, submission.pageImageRefs) {
        submission.pageImageRefs.mapNotNull { ref ->
            DocumentScanProcessor.decodeDataUriToImageBitmap(ref, maxDimPx = 420)
        }
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = translucentCardSurfaceColor()),
        border = BorderStroke(1.dp, translucentCardBorder()),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_kyc_card_${submission.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = submission.applicantName,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "${subType.label} • ${submission.applicantPhone.ifBlank { submission.applicantEmail }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                KycStatusPill(status = status)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (subType == KycSubmissionType.IDENTITY_KYC) {
                    if (submission.idNumberMasked.isNotBlank()) {
                        StatusPill("ID ${submission.idNumberMasked}", PillTone.INFO)
                    }
                    StatusPill(
                        label = if (submission.ocrMatched) "OCR Auto-Matched" else "Manual Review",
                        tone = if (submission.ocrMatched) PillTone.SUCCESS else PillTone.WARNING
                    )
                } else {
                    submission.orgName?.let { orgName ->
                        StatusPill("Org: $orgName", PillTone.INFO)
                    }
                    submission.proofCategoryEnum()?.let { cat ->
                        StatusPill(cat.label, PillTone.NEUTRAL)
                    }
                    submission.mpesaShortcode?.takeIf { it.isNotBlank() }?.let { code ->
                        StatusPill("M-Pesa: $code", PillTone.SUCCESS)
                    }
                }
            }

            if (submission.submittedAtEpochMs > 0L) {
                Text(
                    text = "Submitted ${CurrencyUtils.formatDateTime(submission.submittedAtEpochMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (thumbnails.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(thumbnails) { idx, bitmap ->
                        Image(
                            bitmap = bitmap,
                            contentDescription = "KYC document scan page ${idx + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 128.dp, height = 84.dp)
                                .clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                    }
                }
            }

            submission.reviewNote?.takeIf { it.isNotBlank() }?.let { note ->
                Text(
                    text = "Review Note: $note",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            if (status == KycStatus.PENDING_ADMIN_REVIEW || status == KycStatus.OCR_VERIFIED) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onApprove,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_kyc_approve_${submission.id}")
                    ) {
                        Text("Approve KYC")
                    }
                    OutlinedButton(
                        onClick = onRequestReject,
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_kyc_reject_${submission.id}")
                    ) {
                        Text("Reject", color = StatusError)
                    }
                }
            }
        }
    }
}

@Composable
fun KycRejectReasonDialog(
    submission: KycSubmission,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmReject: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("kyc_reject_reason_dialog"),
        title = { Text("Reject KYC: ${submission.applicantName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Explain what was missing or unclear so the applicant can resubmit a clean scan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!err.isNullOrBlank()) ErrorBannerCard(err!!)
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it; err = null },
                    label = { Text("Rejection Reason") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("kyc_reject_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (reason.trim().length < 3) {
                        err = "Enter a reason (at least 3 characters)."
                    } else {
                        onConfirmReject(reason.trim())
                    }
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                modifier = Modifier.heightIn(min = 48.dp).testTag("kyc_confirm_reject_button")
            ) {
                Text("Confirm Reject")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel")
            }
        }
    )
}
