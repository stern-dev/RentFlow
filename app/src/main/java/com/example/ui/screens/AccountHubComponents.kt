package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.UserProfile
import com.example.ui.components.IdVerifiedBadge
import com.example.ui.components.PillTone
import com.example.ui.components.StatusPill
import com.example.ui.components.translucentCardBorder
import com.example.ui.components.translucentCardSurfaceColor
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MidnightInk
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.MutedCobalt
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TabularMoneyStyle

enum class AccountSection(
    val label: String,
    val testTag: String,
    val icon: ImageVector
) {
    ALL("All", "account_section_chip_all", Icons.Filled.GridView),
    WORKSPACE("Workspace", "account_section_chip_workspace", Icons.Filled.Workspaces),
    FINANCE("Finance", "account_section_chip_finance", Icons.Filled.AccountBalanceWallet),
    PROFILE("Profile", "account_section_chip_profile", Icons.Filled.Person),
    SECURITY("Security", "account_section_chip_security", Icons.Filled.Shield)
}

internal fun extractUserInitials(fullName: String, email: String): String {
    val words = fullName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    val fromWords = when {
        words.size >= 2 -> "${words.first().first().uppercaseChar()}${words.last().first().uppercaseChar()}"
        words.size == 1 && words.first().length >= 2 -> words.first().take(2).uppercase()
        words.size == 1 -> words.first().take(1).uppercase()
        else -> ""
    }
    if (fromWords.isNotBlank()) return fromWords
    val cleanEmail = email.trim()
    return if (cleanEmail.isNotEmpty()) cleanEmail.take(2).uppercase() else "RF"
}

internal fun formatCompactCountLabel(count: Int, singular: String, plural: String = "${singular}s"): String {
    val safe = count.coerceAtLeast(0)
    return if (safe == 1) "1 $singular" else "$safe $plural"
}

@Composable
fun AccountIdentitySnapshotCard(
    currentUser: UserProfile,
    vaultDocCount: Int,
    paymentChannelsCount: Int,
    activeLeasesCount: Int,
    totalLeasesCount: Int,
    rolesCount: Int,
    pendingInvitesCount: Int,
    onTapVaultTile: () -> Unit,
    onTapChannelsTile: () -> Unit,
    onTapLeasesTile: () -> Unit,
    onTapRolesTile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val initials = extractUserInitials(currentUser.fullName, currentUser.email)

    val heroGradient = Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                MidnightSlate.copy(alpha = 0.72f),
                MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
            )
        } else {
            listOf(
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.46f),
                translucentCardSurfaceColor()
            )
        }
    )

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, translucentCardBorder()),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("account_identity_snapshot_card")
    ) {
        Column(
            modifier = Modifier
                .background(heroGradient)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (isDark) MutedCobalt else MidnightInk)
                ) {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = currentUser.fullName.ifBlank { "RentFlow User" },
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = currentUser.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatusPill(
                        label = currentUser.activeRoleEnum().label,
                        tone = PillTone.INFO
                    )
                    IdVerifiedBadge(verified = currentUser.hasVerifiedIdentity())
                }
            }

            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.55f else 0.78f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "RentFlow User ID",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = currentUser.userId,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("RentFlow UID", currentUser.userId))
                            Toast.makeText(context, "User ID copied", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("account_copy_uid_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy User ID",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_snapshot_counts_row")
            ) {
                AccountMetricTile(
                    count = vaultDocCount,
                    label = "Vault Docs",
                    sublabel = if (vaultDocCount == 0) "Personal" else "Stored",
                    icon = Icons.Filled.FolderOpen,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    onClick = onTapVaultTile,
                    testTag = "account_count_tile_vault",
                    modifier = Modifier.weight(1f)
                )
                AccountMetricTile(
                    count = paymentChannelsCount,
                    label = "Channels",
                    sublabel = if (paymentChannelsCount == 0) "M-Pesa/Bank" else "Saved",
                    icon = Icons.Filled.Payments,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    onClick = onTapChannelsTile,
                    testTag = "account_count_tile_channels",
                    modifier = Modifier.weight(1f)
                )
                AccountMetricTile(
                    count = activeLeasesCount,
                    label = "Leases",
                    sublabel = if (totalLeasesCount > activeLeasesCount) "of $totalLeasesCount" else "Active",
                    icon = Icons.Filled.Description,
                    accentColor = MaterialTheme.colorScheme.primary,
                    onClick = onTapLeasesTile,
                    testTag = "account_count_tile_leases",
                    modifier = Modifier.weight(1f)
                )
                AccountMetricTile(
                    count = rolesCount,
                    label = "Roles",
                    sublabel = if (pendingInvitesCount > 0) "$pendingInvitesCount Invite" else "Active",
                    icon = Icons.Filled.Badge,
                    accentColor = if (pendingInvitesCount > 0) StatusWarning else MaterialTheme.colorScheme.secondary,
                    highlightAlert = pendingInvitesCount > 0,
                    onClick = onTapRolesTile,
                    testTag = "account_count_tile_roles",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun AccountMetricTile(
    count: Int,
    label: String,
    sublabel: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    highlightAlert: Boolean = false
) {
    val isDark = LocalIsDarkTheme.current
    val bgColor = if (highlightAlert) {
        StatusWarning.copy(alpha = if (isDark) 0.16f else 0.10f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.58f else 0.85f)
    }
    val borderColor = if (highlightAlert) {
        StatusWarning.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .heightIn(min = 76.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.Start,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = count.coerceAtLeast(0).toString(),
                    style = TabularMoneyStyle.copy(
                        fontSize = MaterialTheme.typography.titleLarge.fontSize,
                        lineHeight = MaterialTheme.typography.titleLarge.lineHeight
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sublabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                color = if (highlightAlert) StatusWarning else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AccountSectionFilterBar(
    selectedSection: AccountSection,
    workspaceBadgeCount: Int,
    financeBadgeCount: Int,
    onSelectSection: (AccountSection) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("account_section_filter_row")
    ) {
        items(AccountSection.entries, key = { it.name }) { section ->
            val selected = selectedSection == section
            val chipLabel = when (section) {
                AccountSection.ALL -> section.label
                AccountSection.WORKSPACE -> if (workspaceBadgeCount > 0) "${section.label} ($workspaceBadgeCount)" else section.label
                AccountSection.FINANCE -> if (financeBadgeCount > 0) "${section.label} ($financeBadgeCount)" else section.label
                AccountSection.PROFILE -> section.label
                AccountSection.SECURITY -> section.label
            }
            FilterChip(
                selected = selected,
                onClick = { onSelectSection(section) },
                leadingIcon = {
                    Icon(
                        imageVector = section.icon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = {
                    Text(
                        text = chipLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondary,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondary
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(section.testTag)
            )
        }
    }
}

@Composable
fun AccountGroupHeader(
    title: String,
    subtitle: String,
    countBadge: String? = null,
    badgeTone: PillTone = PillTone.NEUTRAL,
    showViewAllAction: Boolean = false,
    onViewAll: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.weight(1f)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (!countBadge.isNullOrBlank()) {
                    StatusPill(label = countBadge, tone = badgeTone)
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showViewAllAction && onViewAll != null) {
            TextButton(
                onClick = onViewAll,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("account_show_all_sections_button")
            ) {
                Text("Show All")
            }
        }
    }
}
