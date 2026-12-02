package com.example.ui.components

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.Organization
import com.example.domain.model.UserRole
import com.example.ui.theme.CobaltLight
import com.example.ui.theme.CoolSlateBorder
import com.example.ui.theme.DarkBg
import com.example.ui.theme.DarkOutline
import com.example.ui.theme.DarkPrimaryContainer
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.GlassCardSurfaceDark
import com.example.ui.theme.GlassCardSurfaceLight
import com.example.ui.theme.GlassDockShadowDark
import com.example.ui.theme.GlassDockShadowLight
import com.example.ui.theme.GlassHighlightDark
import com.example.ui.theme.GlassHighlightLight
import com.example.ui.theme.GlassSurfaceDark
import com.example.ui.theme.GlassSurfaceLight
import com.example.ui.theme.IceCardSurface
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MistBlueBg
import com.example.ui.theme.MutedCobalt
import com.example.ui.theme.TopAuraDarkGlow
import com.example.ui.theme.TopAuraDarkMid
import com.example.ui.theme.TopAuraDarkStart
import com.example.ui.theme.TopAuraLightGlow
import com.example.ui.theme.TopAuraLightMid
import com.example.ui.theme.TopAuraLightStart
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

data class NavItemData(
    val route: String,
    val label: String,
    val icon: ImageVector
)

val LocalHazeState = compositionLocalOf<HazeState?> { null }
val LocalFloatingChromePadding = compositionLocalOf { PaddingValues(0.dp) }

@Composable
fun mergeFloatingContentPadding(
    chromePadding: PaddingValues = LocalFloatingChromePadding.current,
    horizontal: Dp = 16.dp,
    topExtra: Dp = 14.dp,
    bottomExtra: Dp = 16.dp
): PaddingValues {
    val layoutDirection = LocalLayoutDirection.current
    return PaddingValues(
        start = chromePadding.calculateStartPadding(layoutDirection) + horizontal,
        top = chromePadding.calculateTopPadding() + topExtra,
        end = chromePadding.calculateEndPadding(layoutDirection) + horizontal,
        bottom = chromePadding.calculateBottomPadding() + bottomExtra
    )
}

@Composable
fun translucentCardSurfaceColor(): Color {
    return if (LocalIsDarkTheme.current) GlassCardSurfaceDark else GlassCardSurfaceLight
}

@Composable
fun translucentCardBorder(): Brush {
    val isDark = LocalIsDarkTheme.current
    val topHighlight = if (isDark) GlassHighlightDark else GlassHighlightLight
    val bottomOutline = if (isDark) DarkOutline.copy(alpha = 0.72f) else CoolSlateBorder.copy(alpha = 0.75f)
    return Brush.verticalGradient(listOf(topHighlight, bottomOutline))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RentFlowFrostedTabRow(
    selectedTabIndex: Int,
    modifier: Modifier = Modifier,
    tabs: @Composable () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val dividerColor = if (isDark) DarkOutline.copy(alpha = 0.55f) else CoolSlateBorder.copy(alpha = 0.55f)
    Column(modifier = modifier.fillMaxWidth()) {
        SecondaryTabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = translucentCardSurfaceColor(),
            contentColor = MaterialTheme.colorScheme.secondary,
            indicator = {
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(selectedTabIndex, matchContentSize = false),
                    color = MaterialTheme.colorScheme.secondary
                )
            },
            divider = {
                HorizontalDivider(thickness = 0.75.dp, color = dividerColor)
            },
            tabs = tabs
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RentFlowFrostedScrollableTabRow(
    selectedTabIndex: Int,
    modifier: Modifier = Modifier,
    edgePadding: Dp = 12.dp,
    tabs: @Composable () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val dividerColor = if (isDark) DarkOutline.copy(alpha = 0.55f) else CoolSlateBorder.copy(alpha = 0.55f)
    Column(modifier = modifier.fillMaxWidth()) {
        SecondaryScrollableTabRow(
            selectedTabIndex = selectedTabIndex,
            edgePadding = edgePadding,
            containerColor = translucentCardSurfaceColor(),
            contentColor = MaterialTheme.colorScheme.secondary,
            indicator = {
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(selectedTabIndex, matchContentSize = false),
                    color = MaterialTheme.colorScheme.secondary
                )
            },
            divider = {
                HorizontalDivider(thickness = 0.75.dp, color = dividerColor)
            },
            tabs = tabs
        )
    }
}

internal fun supportsHardwareGlassBlur(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

fun Modifier.airyFrostedGlass(
    hazeState: HazeState?,
    shape: Shape,
    isDark: Boolean,
    blurRadius: Dp = 16.dp,
    borderWidth: Dp = 1.dp
): Modifier {
    val surfaceBase = if (isDark) DarkSurface else IceCardSurface
    val glassTint = if (isDark) GlassSurfaceDark else GlassSurfaceLight
    val borderBrush = Brush.verticalGradient(
        if (isDark) {
            listOf(GlassHighlightDark, DarkOutline.copy(alpha = 0.68f))
        } else {
            listOf(GlassHighlightLight, CoolSlateBorder.copy(alpha = 0.65f))
        }
    )

    val clipped = this.clip(shape)
    val blurred = if (hazeState != null && supportsHardwareGlassBlur()) {
        clipped.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = surfaceBase,
                tint = HazeTint(glassTint),
                blurRadius = blurRadius,
                noiseFactor = 0.06f
            )
        )
    } else {
        clipped.background(glassTint)
    }

    return if (borderWidth > 0.dp) {
        blurred.border(width = borderWidth, brush = borderBrush, shape = shape)
    } else {
        blurred
    }
}

@Composable
fun RentFlowAtmosphereBackdrop(
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val baseBg = if (isDark) DarkBg else MistBlueBg
    val topGradientColors = if (isDark) {
        listOf(TopAuraDarkStart, TopAuraDarkMid, baseBg.copy(alpha = 0f))
    } else {
        listOf(TopAuraLightStart, TopAuraLightMid, baseBg.copy(alpha = 0f))
    }
    val glowPrimary = if (isDark) TopAuraDarkGlow else TopAuraLightGlow

    Box(modifier = modifier.background(baseBg)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .background(Brush.verticalGradient(topGradientColors))
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
        ) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowPrimary.copy(alpha = if (isDark) 0.30f else 0.28f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.84f, size.height * 0.14f),
                    radius = size.width * 0.65f
                ),
                radius = size.width * 0.65f,
                center = Offset(size.width * 0.84f, size.height * 0.14f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowPrimary.copy(alpha = if (isDark) 0.22f else 0.18f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.14f, size.height * 0.26f),
                    radius = size.width * 0.55f
                ),
                radius = size.width * 0.55f,
                center = Offset(size.width * 0.14f, size.height * 0.26f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RentFlowFrostedTopBar(
    title: String,
    activeRole: UserRole,
    activeOrganization: Organization?,
    availableRoles: List<UserRole>,
    pendingInviteCount: Int,
    unreadNotificationCount: Int,
    roleMenuExpanded: Boolean,
    onRoleMenuExpandedChange: (Boolean) -> Unit,
    onSelectRole: (UserRole) -> Unit,
    onOpenPendingInvites: () -> Unit,
    onToggleNotifications: () -> Unit,
    hazeState: HazeState?,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val bottomEdgeColor = if (isDark) {
        DarkOutline.copy(alpha = 0.55f)
    } else {
        CoolSlateBorder.copy(alpha = 0.60f)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .airyFrostedGlass(
                hazeState = hazeState,
                shape = RectangleShape,
                isDark = isDark,
                blurRadius = 16.dp,
                borderWidth = 0.dp
            )
    ) {
        TopAppBar(
            windowInsets = WindowInsets.statusBars,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (isDark) 0.55f else 0.68f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "${activeRole.label}${activeOrganization?.let { " • ${it.name}" } ?: ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent
            ),
            actions = {
                Box {
                    TextButton(
                        onClick = { onRoleMenuExpandedChange(true) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("switch_role_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (pendingInviteCount > 0) {
                                    Badge { Text(pendingInviteCount.toString()) }
                                }
                            }
                        ) {
                            Text("Switch Role", maxLines = 1)
                        }
                    }
                    DropdownMenu(
                        expanded = roleMenuExpanded,
                        onDismissRequest = { onRoleMenuExpandedChange(false) }
                    ) {
                        availableRoles.forEach { role ->
                            DropdownMenuItem(
                                text = {
                                    Text(if (role == activeRole) "${role.label} (Active)" else role.label)
                                },
                                onClick = {
                                    onRoleMenuExpandedChange(false)
                                    onSelectRole(role)
                                }
                            )
                        }
                        if (availableRoles.size <= 1) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "New roles require an invite or Admin grant",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                enabled = false,
                                onClick = {}
                            )
                        }
                        if (pendingInviteCount > 0) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Review $pendingInviteCount pending invite(s) in Profile",
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                },
                                onClick = {
                                    onRoleMenuExpandedChange(false)
                                    onOpenPendingInvites()
                                }
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onToggleNotifications,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("notifications_bell_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadNotificationCount > 0) {
                                Badge { Text(unreadNotificationCount.toString()) }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Notifications,
                            contentDescription = "Notifications"
                        )
                    }
                }
            }
        )
        HorizontalDivider(thickness = 0.75.dp, color = bottomEdgeColor)
    }
}

@Composable
fun RentFlowFloatingPillDock(
    items: List<NavItemData>,
    currentRoute: String,
    onSelectRoute: (String) -> Unit,
    hazeState: HazeState?,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val dockShape = RoundedCornerShape(32.dp)
    val shadowColor = if (isDark) GlassDockShadowDark else GlassDockShadowLight

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .shadow(
                    elevation = 10.dp,
                    shape = dockShape,
                    ambientColor = shadowColor,
                    spotColor = shadowColor
                )
                .airyFrostedGlass(
                    hazeState = hazeState,
                    shape = dockShape,
                    isDark = isDark,
                    blurRadius = 18.dp,
                    borderWidth = 1.dp
                )
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag("floating_nav_pill_dock")
        ) {
            items.forEach { item ->
                val selected = currentRoute == item.route
                val itemBg by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (isDark) 0.78f else 0.88f)
                    } else {
                        Color.Transparent
                    },
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "dock_pill_bg"
                )
                val iconTint by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    label = "dock_icon_tint"
                )
                val labelColor by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    label = "dock_label_color"
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(itemBg)
                        .clickable(role = Role.Tab) { onSelectRoute(item.route) }
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                        .testTag("nav_item_${item.route}")
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = iconTint,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = labelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun RentFlowFrostedNavigationRail(
    items: List<NavItemData>,
    currentRoute: String,
    onSelectRoute: (String) -> Unit,
    hazeState: HazeState?,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val railShape = RoundedCornerShape(24.dp)

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(start = 12.dp, top = 8.dp, bottom = 12.dp)
    ) {
        NavigationRail(
            containerColor = Color.Transparent,
            modifier = Modifier
                .fillMaxHeight()
                .airyFrostedGlass(
                    hazeState = hazeState,
                    shape = railShape,
                    isDark = isDark,
                    blurRadius = 18.dp,
                    borderWidth = 1.dp
                )
                .testTag("frosted_navigation_rail")
        ) {
            Spacer(Modifier.height(8.dp))
            items.forEach { item ->
                NavigationRailItem(
                    selected = currentRoute == item.route,
                    onClick = { onSelectRoute(item.route) },
                    icon = { Icon(item.icon, contentDescription = item.label) },
                    label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.secondary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.82f),
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.testTag("nav_item_${item.route}")
                )
            }
        }
    }
}

data class DashboardFabAction(
    val id: String,
    val label: String,
    val subtitle: String,
    val icon: ImageVector,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

@Composable
fun DashboardFrostedFabMenu(
    roleLabel: String,
    actions: List<DashboardFabAction>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    hazeState: HazeState?,
    bottomClearance: Dp,
    modifier: Modifier = Modifier
) {
    if (actions.isEmpty()) return
    val isDark = LocalIsDarkTheme.current
    val fabShape = RoundedCornerShape(999.dp)
    val popupShape = RoundedCornerShape(24.dp)
    val shadowColor = if (isDark) GlassDockShadowDark else GlassDockShadowLight
    val iconRotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "fab_icon_rotation"
    )

    if (expanded) {
        BackHandler(enabled = true) { onExpandedChange(false) }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(animationSpec = tween(180)),
            exit = fadeOut(animationSpec = tween(160))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (isDark) 0.42f else 0.16f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onExpandedChange(false) }
                    .testTag("dashboard_fab_scrim")
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = bottomClearance + 10.dp)
        ) {
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(180)) +
                    scaleIn(
                        initialScale = 0.88f,
                        transformOrigin = TransformOrigin(1f, 1f),
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    ) +
                    slideInVertically(initialOffsetY = { it / 6 }),
                exit = fadeOut(tween(140)) +
                    scaleOut(
                        targetScale = 0.90f,
                        transformOrigin = TransformOrigin(1f, 1f)
                    ) +
                    slideOutVertically(targetOffsetY = { it / 6 })
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .widthIn(min = 252.dp, max = 308.dp)
                        .shadow(
                            elevation = 12.dp,
                            shape = popupShape,
                            ambientColor = shadowColor,
                            spotColor = shadowColor
                        )
                        .airyFrostedGlass(
                            hazeState = hazeState,
                            shape = popupShape,
                            isDark = isDark,
                            blurRadius = 20.dp,
                            borderWidth = 1.dp
                        )
                        .padding(12.dp)
                        .testTag("dashboard_fab_popup")
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Quick Actions",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = roleLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                    actions.forEach { action ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .alpha(if (action.enabled) 1f else 0.48f)
                                .clickable(enabled = action.enabled) {
                                    onExpandedChange(false)
                                    action.onClick()
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("fab_action_${action.id}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f))
                            ) {
                                Icon(
                                    imageVector = action.icon,
                                    contentDescription = action.label,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = action.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = action.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            val cobaltBase = if (isDark) DarkPrimaryContainer else MutedCobalt
            val cobaltTint = if (isDark) CobaltLight.copy(alpha = 0.24f) else MutedCobalt.copy(alpha = 0.84f)
            val cobaltBorder = Brush.verticalGradient(
                if (isDark) {
                    listOf(CobaltLight.copy(alpha = 0.62f), DarkOutline.copy(alpha = 0.72f))
                } else {
                    listOf(GlassHighlightLight, Color.White.copy(alpha = 0.35f))
                }
            )
            val cobaltContentColor = if (isDark) DarkTextPrimary else Color.White

            val fabGlassModifier = if (hazeState != null && supportsHardwareGlassBlur()) {
                Modifier
                    .clip(fabShape)
                    .hazeEffect(
                        state = hazeState,
                        style = HazeStyle(
                            backgroundColor = cobaltBase,
                            tint = HazeTint(cobaltTint),
                            blurRadius = 16.dp,
                            noiseFactor = 0.06f
                        )
                    )
            } else {
                Modifier
                    .clip(fabShape)
                    .background(cobaltTint)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .heightIn(min = 50.dp)
                    .shadow(
                        elevation = 10.dp,
                        shape = fabShape,
                        ambientColor = shadowColor,
                        spotColor = shadowColor
                    )
                    .then(fabGlassModifier)
                    .border(width = 1.dp, brush = cobaltBorder, shape = fabShape)
                    .clickable(role = Role.Button) { onExpandedChange(!expanded) }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("dashboard_fab_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = if (expanded) "Close quick actions" else "Open quick actions",
                    tint = cobaltContentColor,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(iconRotation)
                )
                Text(
                    text = if (expanded) "Close" else "Quick Actions",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = cobaltContentColor,
                    maxLines = 1
                )
            }
        }
    }
}

