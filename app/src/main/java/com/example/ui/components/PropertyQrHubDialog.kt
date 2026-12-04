package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.finance.CurrencyUtils
import com.example.domain.finance.ScannedPropertyQrResolution
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MpesaEmerald
import com.example.ui.theme.MpesaEmeraldBorderDark
import com.example.ui.theme.MpesaEmeraldBorderLight
import com.example.ui.theme.MpesaEmeraldContainerDark
import com.example.ui.theme.MpesaEmeraldContainerLight
import com.example.ui.theme.MpesaEmeraldLight
import com.example.ui.theme.PaperWhite
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.StatusWarningBgDark
import com.example.ui.theme.StatusWarningLight
import com.example.ui.theme.TabularMoneyStyle

/**
 * Dual-action Property QR Quick-Action Hub shown when a tenant scans a unified building/unit hub QR
 * or when a scanned property QR does not match any of the tenant's linked tenancies.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PropertyQrHubDialog(
    resolution: ScannedPropertyQrResolution,
    onDismiss: () -> Unit,
    onSubmitMaintenance: () -> Unit,
    onOpenPaymentPortal: () -> Unit,
    onRescan: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val emeraldAccent = if (isDark) MpesaEmeraldLight else MpesaEmerald
    val emeraldContainer = if (isDark) MpesaEmeraldContainerDark else MpesaEmeraldContainerLight
    val emeraldBorder = if (isDark) MpesaEmeraldBorderDark else MpesaEmeraldBorderLight
    val warnColor = if (isDark) StatusWarningLight else StatusWarning
    val warnBg = if (isDark) StatusWarningBgDark else StatusWarningBg

    val lease = resolution.matchedLease
    val paymentNotice = resolution.resolvedPaymentNotice
    val invoice = resolution.targetInvoice

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
        ) {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, translucentCardBorder()),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .testTag("property_qr_hub_dialog")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = if (resolution.isLinkedPropertyMatch) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    warnBg
                                },
                                shape = CircleShape,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (resolution.isLinkedPropertyMatch) {
                                            Icons.Filled.QrCode2
                                        } else {
                                            Icons.Filled.WarningAmber
                                        },
                                        contentDescription = null,
                                        tint = if (resolution.isLinkedPropertyMatch) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            warnColor
                                        },
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = if (resolution.isLinkedPropertyMatch) {
                                        "Property QR Hub"
                                    } else {
                                        "Property Match Notice"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = resolution.payload.sourceFormat.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("close_property_qr_hub_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Close Property QR Hub")
                        }
                    }

                    // Property / Unit summary card
                    Surface(
                        color = translucentCardSurfaceColor(),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, translucentCardBorder()),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Apartment,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = lease?.let { "${it.propertyName} • Unit ${it.unitNumber}" }
                                        ?: resolution.payload.displayTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill(
                                    label = if (resolution.isLinkedPropertyMatch) "Linked Lease Verified" else "Not Linked",
                                    tone = if (resolution.isLinkedPropertyMatch) PillTone.SUCCESS else PillTone.WARNING
                                )
                                resolution.payload.areaHint?.let { area ->
                                    StatusPill(label = "Area: $area", tone = PillTone.INFO)
                                }
                                resolution.payload.maintenanceCategory?.let { cat ->
                                    StatusPill(label = cat.label, tone = PillTone.NEUTRAL)
                                }
                            }

                            if (paymentNotice != null) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${paymentNotice.channel.displayName} ${paymentNotice.formattedShortcode}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = emeraldAccent
                                        )
                                        if (!paymentNotice.accountReference.isNullOrBlank()) {
                                            Text(
                                                text = "Account Ref: ${paymentNotice.accountReference}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    val displayAmountCents = invoice?.outstandingCents?.takeIf { it > 0L }
                                        ?: paymentNotice.amountCents?.takeIf { it > 0L }
                                        ?: lease?.rentCents?.takeIf { it > 0L }
                                    if (displayAmountCents != null) {
                                        Surface(
                                            color = emeraldContainer,
                                            shape = MaterialTheme.shapes.small,
                                            border = BorderStroke(1.dp, emeraldBorder)
                                        ) {
                                            Text(
                                                text = CurrencyUtils.formatKes(displayAmountCents),
                                                style = TabularMoneyStyle.copy(
                                                    fontSize = MaterialTheme.typography.labelLarge.fontSize,
                                                    color = emeraldAccent
                                                ),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!resolution.isLinkedPropertyMatch) {
                        Surface(
                            color = warnBg,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, warnColor.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("property_qr_mismatch_banner")
                        ) {
                            Text(
                                text = resolution.mismatchReason
                                    ?: "This QR code does not belong to an active lease on your account.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp)
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Close")
                            }
                            Button(
                                onClick = onRescan,
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("property_hub_rescan_button")
                            ) {
                                Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Scan Again")
                            }
                        }
                    } else {
                        Text(
                            text = "Choose where you want to go for this unit:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Button(
                            onClick = onSubmitMaintenance,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("property_hub_maintenance_button")
                        ) {
                            Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Submit Maintenance Request")
                        }

                        Button(
                            onClick = onOpenPaymentPortal,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MpesaEmerald,
                                contentColor = PaperWhite
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("property_hub_payment_button")
                        ) {
                            Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Open Payment Portal")
                        }

                        TextButton(
                            onClick = onRescan,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .heightIn(min = 48.dp)
                                .testTag("property_hub_rescan_button")
                        ) {
                            Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Scan a Different QR Code")
                        }
                    }
                }
            }
        }
    }
}
