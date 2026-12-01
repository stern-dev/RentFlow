package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.UserRole
import com.example.ui.components.RentFlowAtmosphereBackdrop
import com.example.ui.components.translucentCardBorder
import com.example.ui.components.translucentCardSurfaceColor
import com.example.ui.theme.BrushedSilver
import com.example.ui.theme.CobaltLight
import com.example.ui.theme.DarkOutline
import com.example.ui.theme.DarkPrimaryContainer
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.DarkTextSecondary
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MidnightInk
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.MutedCobalt
import kotlinx.coroutines.launch

enum class OnboardingPillar(
    val tagSuffix: String,
    @DrawableRes val drawableResId: Int,
    @StringRes val badgeResId: Int,
    @StringRes val titleResId: Int,
    @StringRes val subtitleResId: Int,
    @StringRes val contentDescResId: Int,
    val icon: ImageVector,
    val highlights: List<String>
) {
    PROPERTY_MANAGEMENT(
        tagSuffix = "property_management",
        drawableResId = R.drawable.img_onboarding_property_management,
        badgeResId = R.string.onboarding_pillar_property_badge,
        titleResId = R.string.onboarding_pillar_property_title,
        subtitleResId = R.string.onboarding_pillar_property_subtitle,
        contentDescResId = R.string.onboarding_pillar_property_cd,
        icon = Icons.Filled.Business,
        highlights = listOf("Multi-Unit Portfolios", "KES & M-Pesa Ledger", "Occupancy Insights")
    ),
    TENANT_COOPERATION(
        tagSuffix = "tenant_cooperation",
        drawableResId = R.drawable.img_onboarding_tenant_cooperation,
        badgeResId = R.string.onboarding_pillar_tenant_badge,
        titleResId = R.string.onboarding_pillar_tenant_title,
        subtitleResId = R.string.onboarding_pillar_tenant_subtitle,
        contentDescResId = R.string.onboarding_pillar_tenant_cd,
        icon = Icons.Filled.Handshake,
        highlights = listOf("Digital Leases", "Move-In Checklists", "Verified Receipts")
    ),
    MAINTENANCE_EFFICIENCY(
        tagSuffix = "maintenance_efficiency",
        drawableResId = R.drawable.img_onboarding_maintenance_efficiency,
        badgeResId = R.string.onboarding_pillar_maintenance_badge,
        titleResId = R.string.onboarding_pillar_maintenance_title,
        subtitleResId = R.string.onboarding_pillar_maintenance_subtitle,
        contentDescResId = R.string.onboarding_pillar_maintenance_cd,
        icon = Icons.Filled.Build,
        highlights = listOf("Instant Tickets", "Staff Dispatch", "Live Status Tracking")
    );

    companion object {
        fun forRole(role: UserRole): OnboardingPillar = when (role) {
            UserRole.LANDLORD, UserRole.PROPERTY_MANAGER, UserRole.ADMIN -> PROPERTY_MANAGEMENT
            UserRole.TENANT -> TENANT_COOPERATION
            UserRole.MAINTENANCE_STAFF -> MAINTENANCE_EFFICIENCY
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WelcomeOnboardingScreen(
    onFinish: () -> Unit,
    onSkip: () -> Unit = onFinish,
    initialPillarIndex: Int = 0,
    primaryCtaLabel: String? = null
) {
    val pillars = OnboardingPillar.entries
    val pagerState = rememberPagerState(
        initialPage = initialPillarIndex.coerceIn(0, pillars.lastIndex),
        pageCount = { pillars.size }
    )
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == pillars.lastIndex

    BackHandler(enabled = pagerState.currentPage > 0) {
        scope.launch {
            pagerState.animateScrollToPage(pagerState.currentPage - 1)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("welcome_onboarding_screen")
    ) {
        RentFlowAtmosphereBackdrop(modifier = Modifier.fillMaxSize())

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Pinned Top brand & skip bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MidnightInk.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, BrushedSilver.copy(alpha = 0.36f)),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Apartment,
                                contentDescription = null,
                                tint = BrushedSilver,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "RENTFLOW",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = BrushedSilver
                            )
                            Text(
                                text = "• ${stringResource(R.string.onboarding_step_indicator, pagerState.currentPage + 1, pillars.size)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CobaltLight
                            )
                        }
                    }

                    TextButton(
                        onClick = onSkip,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("welcome_onboarding_skip_button")
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_skip),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Weighted middle 3-Slide Frosted Architectural Showcase Pager
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("welcome_onboarding_pager")
                ) { page ->
                    val pillar = pillars[page]
                    Card(
                        shape = MaterialTheme.shapes.extraLarge,
                        colors = CardDefaults.cardColors(containerColor = translucentCardSurfaceColor()),
                        border = BorderStroke(1.dp, translucentCardBorder()),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("onboarding_pillar_slide_${pillar.tagSuffix}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 132.dp, max = 260.dp)
                                    .aspectRatio(4f / 3f, matchHeightConstraintsFirst = false)
                                    .clip(
                                        RoundedCornerShape(
                                            topStart = 28.dp,
                                            topEnd = 28.dp
                                        )
                                    )
                            ) {
                                Image(
                                    painter = painterResource(id = pillar.drawableResId),
                                    contentDescription = stringResource(pillar.contentDescResId),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("onboarding_pillar_image_${pillar.tagSuffix}")
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    Color.Transparent,
                                                    Color.Transparent,
                                                    MidnightInk.copy(alpha = 0.78f)
                                                )
                                            )
                                        )
                                        .padding(14.dp),
                                    contentAlignment = Alignment.BottomStart
                                ) {
                                    Surface(
                                        color = MutedCobalt.copy(alpha = 0.56f),
                                        border = BorderStroke(1.dp, BrushedSilver.copy(alpha = 0.42f)),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Icon(
                                                imageVector = pillar.icon,
                                                contentDescription = null,
                                                tint = BrushedSilver,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = stringResource(pillar.badgeResId),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = BrushedSilver
                                            )
                                        }
                                    }
                                }
                            }

                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                            ) {
                                Text(
                                    text = stringResource(pillar.titleResId),
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(pillar.subtitleResId),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(top = 2.dp)
                                ) {
                                    pillar.highlights.forEach { chipLabel ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text(
                                                text = chipLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Pinned bottom page indicators & navigation controls
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OnboardingPagerDots(
                        count = pillars.size,
                        currentPage = pagerState.currentPage,
                        tagPrefix = "welcome_onboarding_dot",
                        onSelectPage = { index ->
                            scope.launch { pagerState.animateScrollToPage(index) }
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (pagerState.currentPage > 0) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                    }
                                },
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 50.dp)
                                    .testTag("welcome_onboarding_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.onboarding_back))
                            }
                        }

                        Button(
                            onClick = {
                                if (isLastPage) {
                                    onFinish()
                                } else {
                                    scope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isLastPage) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                contentColor = if (isLastPage) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(if (pagerState.currentPage > 0) 1.6f else 1f)
                                .heightIn(min = 50.dp)
                                .testTag("welcome_onboarding_next_button")
                        ) {
                            Text(
                                text = when {
                                    isLastPage -> primaryCtaLabel ?: stringResource(R.string.onboarding_get_started)
                                    else -> stringResource(R.string.onboarding_next)
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RoleSetupPillarCarousel(
    primaryRole: UserRole,
    onLaunchFullTour: (currentPageIndex: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val pillars = OnboardingPillar.entries
    val targetForRole = OnboardingPillar.forRole(primaryRole)
    val pagerState = rememberPagerState(
        initialPage = targetForRole.ordinal,
        pageCount = { pillars.size }
    )
    val scope = rememberCoroutineScope()
    val isDark = LocalIsDarkTheme.current

    LaunchedEffect(primaryRole) {
        val targetIndex = OnboardingPillar.forRole(primaryRole).ordinal
        if (pagerState.currentPage != targetIndex) {
            pagerState.animateScrollToPage(targetIndex)
        }
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
        border = BorderStroke(1.dp, if (isDark) DarkOutline else BrushedSilver.copy(alpha = 0.28f)),
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .background(
                brush = Brush.linearGradient(
                    if (isDark) listOf(DarkSurfaceVariant, DarkPrimaryContainer)
                    else listOf(MidnightInk, MidnightSlate)
                ),
                shape = MaterialTheme.shapes.large
            )
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MutedCobalt.copy(alpha = 0.36f),
                    border = BorderStroke(1.dp, BrushedSilver.copy(alpha = 0.34f)),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "ONBOARDING • ${pagerState.currentPage + 1}/${pillars.size}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = BrushedSilver,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    onClick = { onLaunchFullTour(pagerState.currentPage) },
                    color = BrushedSilver.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, BrushedSilver.copy(alpha = 0.36f)),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("role_setup_full_tour_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.OpenInFull,
                            contentDescription = stringResource(R.string.onboarding_full_tour_cd),
                            tint = BrushedSilver,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.onboarding_tour_pill),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = DarkTextPrimary
                        )
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_roles_illustration")
            ) { page ->
                val pillar = pillars[page]
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, BrushedSilver.copy(alpha = 0.32f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(116.dp)
                        .testTag("role_setup_card_${pillar.tagSuffix}")
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = pillar.drawableResId),
                            contentDescription = stringResource(pillar.contentDescResId),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("role_setup_illustration_${pillar.tagSuffix}")
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Transparent,
                                            MidnightInk.copy(alpha = 0.86f)
                                        )
                                    )
                                )
                                .padding(10.dp),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = MutedCobalt.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, BrushedSilver.copy(alpha = 0.4f)),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Icon(
                                            imageVector = pillar.icon,
                                            contentDescription = null,
                                            tint = BrushedSilver,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = stringResource(pillar.badgeResId),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = BrushedSilver
                                        )
                                    }
                                }
                                Text(
                                    text = stringResource(pillar.titleResId),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = DarkTextPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        scope.launch {
                            val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                            pagerState.animateScrollToPage(prev)
                        }
                    },
                    enabled = pagerState.currentPage > 0,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("role_setup_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.onboarding_back),
                        tint = if (pagerState.currentPage > 0) BrushedSilver else BrushedSilver.copy(alpha = 0.3f)
                    )
                }

                OnboardingPagerDots(
                    count = pillars.size,
                    currentPage = pagerState.currentPage,
                    tagPrefix = "role_setup_dot",
                    activeColor = BrushedSilver,
                    inactiveColor = BrushedSilver.copy(alpha = 0.34f),
                    onSelectPage = { index ->
                        scope.launch { pagerState.animateScrollToPage(index) }
                    }
                )

                IconButton(
                    onClick = {
                        scope.launch {
                            val next = (pagerState.currentPage + 1).coerceAtMost(pillars.lastIndex)
                            pagerState.animateScrollToPage(next)
                        }
                    },
                    enabled = pagerState.currentPage < pillars.lastIndex,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("role_setup_next_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = stringResource(R.string.onboarding_next),
                        tint = if (pagerState.currentPage < pillars.lastIndex) BrushedSilver else BrushedSilver.copy(alpha = 0.3f)
                    )
                }
            }

            Text(
                text = "Complete Your RentFlow Profile",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = DarkTextPrimary
            )
            Text(
                text = "Your selected roles are locked after setup. New roles later require an organization invite or Admin grant.",
                style = MaterialTheme.typography.bodySmall,
                color = DarkTextSecondary
            )
        }
    }
}

@Composable
private fun OnboardingPagerDots(
    count: Int,
    currentPage: Int,
    tagPrefix: String,
    activeColor: Color = MutedCobalt,
    inactiveColor: Color = BrushedSilver.copy(alpha = 0.55f),
    onSelectPage: (Int) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(count) { index ->
            val selected = index == currentPage
            val width by animateDpAsState(
                targetValue = if (selected) 26.dp else 10.dp,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "onboarding_dot_width"
            )
            val color by animateColorAsState(
                targetValue = if (selected) activeColor else inactiveColor,
                label = "onboarding_dot_color"
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .widthIn(min = 32.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(
                        role = Role.Tab,
                        onClickLabel = "Slide ${index + 1}",
                        onClick = { onSelectPage(index) }
                    )
                    .padding(horizontal = 4.dp)
                    .testTag("${tagPrefix}_$index")
            ) {
                Box(
                    modifier = Modifier
                        .width(width)
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }
    }
}
