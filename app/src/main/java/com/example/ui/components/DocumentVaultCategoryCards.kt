package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.finance.CurrencyUtils
import com.example.domain.model.LeaseStatus
import com.example.domain.model.PaymentReceiptStatus
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusInfoBgDark
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusSuccessBgDark

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VaultLeaseCard(
    entry: DocumentVaultEntry.LeaseEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showCategoryBadge: Boolean = false
) {
    val lease = entry.lease
    val isDark = LocalIsDarkTheme.current
    val badgeBg = if (isDark) StatusInfoBgDark else StatusInfoBg
    val mutuallySigned = (lease.landlordSignature ?: entry.landlordFallbackSignature) != null &&
        (lease.tenantSignature ?: entry.tenantFallbackSignature) != null
    val landlordSigned = (lease.landlordSignature ?: entry.landlordFallbackSignature) != null
    val statusTone = when (lease.statusEnum()) {
        LeaseStatus.ACTIVE -> PillTone.SUCCESS
        LeaseStatus.EXPIRED, LeaseStatus.TERMINATED -> PillTone.WARNING
        else -> PillTone.NEUTRAL
    }

    VaultStructuredCardShell(
        icon = Icons.Filled.Description,
        iconTint = StatusInfo,
        iconBg = badgeBg,
        onClick = onClick,
        modifier = modifier.testTag("vault_lease_card_${lease.id}")
    ) {
        Text(
            text = "Tenancy Agreement • Unit ${lease.unitNumber}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${lease.propertyName} • ${CurrencyUtils.formatDate(lease.startDateEpochMs)} – ${CurrencyUtils.formatDate(lease.endDateEpochMs)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (showCategoryBadge) {
                StatusPill(DocumentVaultTab.LEASES.singularLabel, PillTone.INFO)
            }
            StatusPill(lease.statusEnum().label, statusTone)
            StatusPill("${CurrencyUtils.formatKes(lease.rentCents)}/mo", PillTone.INFO)
            when {
                mutuallySigned -> StatusPill("Mutually Signed", PillTone.SUCCESS)
                landlordSigned -> StatusPill("Landlord Signed", PillTone.WARNING)
                else -> StatusPill("Lease Terms", PillTone.NEUTRAL)
            }
        }
        VaultPreviewFooterRow()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VaultReceiptCard(
    entry: DocumentVaultEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showCategoryBadge: Boolean = false
) {
    val isDark = LocalIsDarkTheme.current
    val badgeBg = if (isDark) StatusSuccessBgDark else StatusSuccessBg

    when (entry) {
        is DocumentVaultEntry.StoredReceiptEntry -> {
            val receipt = entry.receipt
            val statusTone = if (receipt.statusEnum() == PaymentReceiptStatus.ISSUED) PillTone.SUCCESS else PillTone.ERROR
            VaultStructuredCardShell(
                icon = Icons.Filled.Receipt,
                iconTint = StatusSuccess,
                iconBg = badgeBg,
                onClick = onClick,
                modifier = modifier.testTag("vault_receipt_card_${receipt.id}")
            ) {
                Text(
                    text = "Receipt ${receipt.receiptNumber}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${receipt.propertyName} • Unit ${receipt.unitNumber} • ${CurrencyUtils.billingPeriodLabel(receipt.billingPeriod)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (showCategoryBadge) {
                        StatusPill(DocumentVaultTab.RECEIPTS.singularLabel, PillTone.INFO)
                    }
                    StatusPill(CurrencyUtils.formatKes(receipt.totalPaidCents, true), PillTone.SUCCESS)
                    StatusPill(receipt.statusEnum().label, statusTone)
                    StatusPill("Official PDF", PillTone.INFO)
                    receipt.paymentReferenceCode?.takeIf { it.isNotBlank() }?.let { ref ->
                        StatusPill("Ref $ref", PillTone.NEUTRAL)
                    }
                }
                VaultPreviewFooterRow()
            }
        }

        is DocumentVaultEntry.PaymentReceiptEntry -> {
            val payment = entry.payment
            val title = payment.receiptNumber?.takeIf { it.isNotBlank() }?.let { "Receipt $it" }
                ?: "Payment • ${payment.referenceCode}"
            VaultStructuredCardShell(
                icon = Icons.Filled.Receipt,
                iconTint = StatusSuccess,
                iconBg = badgeBg,
                onClick = onClick,
                modifier = modifier.testTag("vault_payment_receipt_card_${payment.id}")
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${payment.propertyName} • Unit ${payment.unitNumber} • ${CurrencyUtils.formatDate(payment.paymentDateEpochMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (showCategoryBadge) {
                        StatusPill(DocumentVaultTab.RECEIPTS.singularLabel, PillTone.INFO)
                    }
                    StatusPill(CurrencyUtils.formatKes(payment.amountCents, true), PillTone.SUCCESS)
                    StatusPill(payment.statusEnum().label, PillTone.SUCCESS)
                    StatusPill(payment.methodEnum().label, PillTone.INFO)
                    if (payment.referenceCode.isNotBlank()) {
                        StatusPill("Ref ${payment.referenceCode}", PillTone.NEUTRAL)
                    }
                }
                VaultPreviewFooterRow()
            }
        }

        else -> Unit
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VaultNoticeCard(
    entry: DocumentVaultEntry.NoticeEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showCategoryBadge: Boolean = false
) {
    val announcement = entry.announcement
    val isDark = LocalIsDarkTheme.current
    val badgeBg = if (isDark) StatusInfoBgDark else StatusInfoBg
    val postedMs = announcement.createdAt?.toDate()?.time

    VaultStructuredCardShell(
        icon = Icons.Filled.Campaign,
        iconTint = StatusInfo,
        iconBg = badgeBg,
        onClick = onClick,
        modifier = modifier.testTag("vault_notice_card_${announcement.id}")
    ) {
        Text(
            text = announcement.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (announcement.body.isNotBlank()) {
            Text(
                text = announcement.body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (showCategoryBadge) {
                StatusPill(DocumentVaultTab.NOTICES.singularLabel, PillTone.INFO)
            }
            StatusPill(stringResource(R.string.doc_preview_category_notice), PillTone.INFO)
            if (announcement.propertyName.isNotBlank()) {
                StatusPill(announcement.propertyName, PillTone.NEUTRAL)
            }
        }
        val metaText = buildString {
            append("Posted by ${announcement.authorName.ifBlank { "Building Management" }}")
            if (postedMs != null) append(" • ${CurrencyUtils.formatDate(postedMs)}")
        }
        Text(
            text = metaText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        VaultPreviewFooterRow()
    }
}

@Composable
private fun VaultStructuredCardShell(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(iconBg)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun VaultPreviewFooterRow() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Visibility,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = stringResource(R.string.doc_vault_tap_preview),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary
        )
    }
}
