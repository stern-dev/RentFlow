package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BrushedSilver
import com.example.ui.theme.CobaltLight
import com.example.ui.theme.DarkOutline
import com.example.ui.theme.DarkPrimaryContainer
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MidnightInk
import com.example.ui.theme.MidnightSlate

enum class DashboardSkeletonVariant {
    PROPERTY_LISTING,
    UNIT_CARD,
    APPLICATION_CARD,
    LEASE_CARD,
    LEDGER_CARD,
    EXPENSE_CARD,
    OPERATIONS_CARD,
    ANNOUNCEMENT_CARD,
    CONVERSATION_CARD,
    NOTIFICATION_CARD,
    PAYMENT_METHOD_CARD,
    TENANT_DASHBOARD_CARD,
    ADMIN_USER_CARD,
    ADMIN_ORG_CARD,
    AUDIT_LOG_CARD
}

@Composable
fun Modifier.rentFlowShimmer(
    shape: Shape = MaterialTheme.shapes.small,
    onMidnightSurface: Boolean = false
): Modifier = composed {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val animEnabled = remember(context) { isSystemAnimatorEnabled(context) }

    val baseColor: Color
    val highlightColor: Color
    if (onMidnightSurface) {
        baseColor = DarkOutline.copy(alpha = if (isDark) 0.55f else 0.42f)
        highlightColor = BrushedSilver.copy(alpha = if (isDark) 0.28f else 0.34f)
    } else if (isDark) {
        baseColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.50f)
        highlightColor = CobaltLight.copy(alpha = 0.22f)
    } else {
        baseColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f)
        highlightColor = BrushedSilver.copy(alpha = 0.58f)
    }

    var size by remember { mutableStateOf(IntSize.Zero) }
    val clipped = this
        .clip(shape)
        .onSizeChanged { size = it }

    if (!animEnabled) {
        clipped.background(baseColor, shape)
    } else {
        val transition = rememberInfiniteTransition(label = "rentflow_shimmer")
        val progress by transition.animateFloat(
            initialValue = -1f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "rentflow_shimmer_sweep"
        )
        val widthPx = size.width.toFloat().coerceAtLeast(180f)
        val heightPx = size.height.toFloat().coerceAtLeast(48f)
        val startX = progress * widthPx
        val brush = Brush.linearGradient(
            colors = listOf(baseColor, highlightColor, baseColor),
            start = Offset(startX, 0f),
            end = Offset(startX + widthPx * 0.65f, heightPx * 0.65f)
        )
        clipped.background(brush, shape)
    }
}

@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.small,
    onMidnightSurface: Boolean = false
) {
    Box(
        modifier = modifier.rentFlowShimmer(
            shape = shape,
            onMidnightSurface = onMidnightSurface
        )
    )
}

@Composable
fun SkeletonLine(
    modifier: Modifier = Modifier,
    widthFraction: Float = 1f,
    height: Dp = 14.dp,
    onMidnightSurface: Boolean = false
) {
    SkeletonBox(
        shape = RoundedCornerShape(999.dp),
        onMidnightSurface = onMidnightSurface,
        modifier = modifier
            .fillMaxWidth(widthFraction)
            .height(height)
    )
}

@Composable
fun SkeletonPill(
    width: Dp = 76.dp,
    height: Dp = 24.dp,
    onMidnightSurface: Boolean = false,
    modifier: Modifier = Modifier
) {
    SkeletonBox(
        shape = RoundedCornerShape(999.dp),
        onMidnightSurface = onMidnightSurface,
        modifier = modifier.size(width = width, height = height)
    )
}

@Composable
fun SkeletonCircle(
    size: Dp = 36.dp,
    onMidnightSurface: Boolean = false,
    modifier: Modifier = Modifier
) {
    SkeletonBox(
        shape = CircleShape,
        onMidnightSurface = onMidnightSurface,
        modifier = modifier.size(size)
    )
}

@Composable
fun HeroSummaryCardSkeleton(
    modifier: Modifier = Modifier,
    testTag: String = "hero_summary_skeleton"
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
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
                shape = MaterialTheme.shapes.extraLarge
            )
            .semantics { contentDescription = "Loading summary metrics" }
            .testTag(testTag)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(20.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                SkeletonPill(width = 112.dp, height = 24.dp, onMidnightSurface = true)
                SkeletonPill(width = 92.dp, height = 24.dp, onMidnightSurface = true)
            }
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    SkeletonLine(widthFraction = 0.42f, height = 11.dp, onMidnightSurface = true)
                    SkeletonLine(widthFraction = 0.72f, height = 26.dp, onMidnightSurface = true)
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SkeletonLine(widthFraction = 0.24f, height = 11.dp, onMidnightSurface = true)
                    SkeletonLine(widthFraction = 0.34f, height = 20.dp, onMidnightSurface = true)
                }
            }
            SkeletonLine(widthFraction = 1f, height = 7.dp, onMidnightSurface = true)
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                SkeletonLine(widthFraction = 0.48f, height = 11.dp, onMidnightSurface = true)
                SkeletonLine(widthFraction = 0.30f, height = 11.dp, onMidnightSurface = true)
            }
        }
    }
}

@Composable
fun KpiCardSkeleton(modifier: Modifier = Modifier) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = translucentCardSurfaceColor()),
        border = BorderStroke(1.dp, translucentCardBorder()),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                SkeletonLine(widthFraction = 0.56f, height = 12.dp, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                SkeletonCircle(size = 34.dp)
            }
            SkeletonLine(widthFraction = 0.64f, height = 22.dp)
            SkeletonLine(widthFraction = 0.78f, height = 12.dp)
        }
    }
}

@Composable
fun KpiRowSkeleton(
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        KpiCardSkeleton(modifier = Modifier.weight(1f))
        KpiCardSkeleton(modifier = Modifier.weight(1f))
    }
}

@Composable
fun DonutChartSkeleton(
    modifier: Modifier = Modifier,
    testTag: String = "occupancy_donut_skeleton"
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = translucentCardSurfaceColor()),
        border = BorderStroke(1.dp, translucentCardBorder()),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Loading occupancy chart" }
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(96.dp)) {
                SkeletonCircle(size = 96.dp)
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.size(62.dp)
                ) {}
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                SkeletonLine(widthFraction = 0.54f, height = 15.dp)
                SkeletonLine(widthFraction = 0.88f, height = 12.dp)
                SkeletonLine(widthFraction = 0.80f, height = 12.dp)
                SkeletonLine(widthFraction = 0.74f, height = 12.dp)
            }
        }
    }
}

@Composable
fun BarChartSkeleton(
    modifier: Modifier = Modifier,
    testTag: String = "bar_chart_skeleton"
) {
    val heights = remember { listOf(64.dp, 92.dp, 54.dp, 108.dp, 78.dp, 88.dp) }
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = translucentCardSurfaceColor()),
        border = BorderStroke(1.dp, translucentCardBorder()),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Loading financial chart" }
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                SkeletonLine(widthFraction = 0.48f, height = 15.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonPill(width = 48.dp, height = 14.dp)
                    SkeletonPill(width = 54.dp, height = 14.dp)
                }
            }
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
            ) {
                heights.forEach { barHeight ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        SkeletonBox(
                            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp),
                            modifier = Modifier
                                .width(12.dp)
                                .height(barHeight)
                        )
                        SkeletonBox(
                            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp),
                            modifier = Modifier
                                .width(12.dp)
                                .height((barHeight * 0.65f).coerceAtLeast(24.dp))
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth()
            ) {
                repeat(heights.size) {
                    SkeletonLine(widthFraction = 0.08f, height = 10.dp)
                }
            }
        }
    }
}

@Composable
fun AiInsightSkeletonContent(modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("ai_insight_skeleton")
    ) {
        SkeletonLine(widthFraction = 0.94f, height = 12.dp)
        SkeletonLine(widthFraction = 0.86f, height = 12.dp)
        SkeletonLine(widthFraction = 0.62f, height = 12.dp)
    }
}

@Composable
fun DashboardCardSkeleton(
    variant: DashboardSkeletonVariant,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = translucentCardSurfaceColor()),
        border = BorderStroke(1.dp, translucentCardBorder()),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (variant) {
                DashboardSkeletonVariant.PROPERTY_LISTING -> {
                    SkeletonBox(
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp)
                    )
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            SkeletonLine(widthFraction = 0.72f, height = 16.dp)
                            SkeletonLine(widthFraction = 0.54f, height = 12.dp)
                        }
                        Spacer(Modifier.width(12.dp))
                        SkeletonPill(width = 84.dp, height = 24.dp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SkeletonPill(width = 74.dp, height = 22.dp)
                        SkeletonPill(width = 104.dp, height = 22.dp)
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SkeletonBox(
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f).height(40.dp)
                        )
                        SkeletonBox(
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f).height(40.dp)
                        )
                    }
                }

                DashboardSkeletonVariant.UNIT_CARD -> {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            SkeletonLine(widthFraction = 0.58f, height = 16.dp)
                            SkeletonLine(widthFraction = 0.44f, height = 12.dp)
                        }
                        SkeletonPill(width = 78.dp, height = 24.dp)
                    }
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SkeletonLine(widthFraction = 0.34f, height = 16.dp)
                        SkeletonLine(widthFraction = 0.30f, height = 12.dp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        SkeletonBox(modifier = Modifier.weight(1f).height(40.dp))
                        SkeletonBox(modifier = Modifier.weight(1f).height(40.dp))
                    }
                }

                DashboardSkeletonVariant.APPLICATION_CARD,
                DashboardSkeletonVariant.LEASE_CARD,
                DashboardSkeletonVariant.TENANT_DASHBOARD_CARD -> {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            SkeletonLine(widthFraction = 0.68f, height = 16.dp)
                            SkeletonLine(widthFraction = 0.52f, height = 12.dp)
                        }
                        Spacer(Modifier.width(8.dp))
                        SkeletonPill(width = 76.dp, height = 24.dp)
                    }
                    SkeletonLine(widthFraction = 0.84f, height = 12.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        SkeletonBox(
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f).height(40.dp)
                        )
                        SkeletonBox(
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f).height(40.dp)
                        )
                    }
                }

                DashboardSkeletonVariant.LEDGER_CARD,
                DashboardSkeletonVariant.EXPENSE_CARD -> {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            SkeletonLine(widthFraction = 0.64f, height = 15.dp)
                            SkeletonLine(widthFraction = 0.48f, height = 12.dp)
                        }
                        Spacer(Modifier.width(8.dp))
                        SkeletonPill(width = 74.dp, height = 24.dp)
                    }
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SkeletonLine(widthFraction = 0.28f, height = 13.dp)
                        SkeletonLine(widthFraction = 0.26f, height = 13.dp)
                        SkeletonLine(widthFraction = 0.28f, height = 13.dp)
                    }
                }

                DashboardSkeletonVariant.OPERATIONS_CARD -> {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            SkeletonLine(widthFraction = 0.66f, height = 16.dp)
                            SkeletonLine(widthFraction = 0.50f, height = 12.dp)
                        }
                        Spacer(Modifier.width(8.dp))
                        SkeletonPill(width = 82.dp, height = 24.dp)
                    }
                    SkeletonLine(widthFraction = 0.92f, height = 12.dp)
                    SkeletonLine(widthFraction = 0.72f, height = 12.dp)
                    SkeletonBox(
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                    )
                }

                DashboardSkeletonVariant.ANNOUNCEMENT_CARD -> {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SkeletonLine(widthFraction = 0.58f, height = 15.dp, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        SkeletonPill(width = 92.dp, height = 22.dp)
                    }
                    SkeletonLine(widthFraction = 0.95f, height = 12.dp)
                    SkeletonLine(widthFraction = 0.46f, height = 11.dp)
                }

                DashboardSkeletonVariant.CONVERSATION_CARD -> {
                    SkeletonLine(widthFraction = 0.62f, height = 15.dp)
                    SkeletonLine(widthFraction = 0.44f, height = 11.dp)
                    SkeletonLine(widthFraction = 0.88f, height = 12.dp)
                }

                DashboardSkeletonVariant.NOTIFICATION_CARD -> {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SkeletonCircle(size = 28.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SkeletonLine(widthFraction = 0.58f, height = 14.dp)
                                SkeletonCircle(size = 10.dp)
                            }
                            SkeletonLine(widthFraction = 0.92f, height = 12.dp)
                            SkeletonLine(widthFraction = 0.36f, height = 10.dp)
                        }
                    }
                }

                DashboardSkeletonVariant.PAYMENT_METHOD_CARD -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SkeletonCircle(size = 24.dp)
                        SkeletonCircle(size = 24.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            SkeletonLine(widthFraction = 0.56f, height = 15.dp)
                            SkeletonLine(widthFraction = 0.72f, height = 12.dp)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SkeletonPill(width = 68.dp, height = 22.dp)
                        SkeletonPill(width = 88.dp, height = 22.dp)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.20f))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        SkeletonBox(modifier = Modifier.weight(1f).height(40.dp))
                        SkeletonBox(modifier = Modifier.width(88.dp).height(40.dp))
                    }
                }

                DashboardSkeletonVariant.ADMIN_USER_CARD,
                DashboardSkeletonVariant.ADMIN_ORG_CARD -> {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            SkeletonLine(widthFraction = 0.56f, height = 15.dp)
                            SkeletonLine(widthFraction = 0.74f, height = 12.dp)
                            SkeletonLine(widthFraction = 0.44f, height = 11.dp)
                        }
                        Spacer(Modifier.width(8.dp))
                        SkeletonPill(width = 76.dp, height = 22.dp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        SkeletonBox(modifier = Modifier.weight(1f).height(40.dp))
                        SkeletonBox(modifier = Modifier.weight(1f).height(40.dp))
                    }
                }

                DashboardSkeletonVariant.AUDIT_LOG_CARD -> {
                    SkeletonLine(widthFraction = 0.62f, height = 15.dp)
                    SkeletonLine(widthFraction = 0.90f, height = 12.dp)
                    SkeletonLine(widthFraction = 0.42f, height = 11.dp)
                }
            }
        }
    }
}

@Composable
fun DashboardCardListSkeleton(
    count: Int = 3,
    variant: DashboardSkeletonVariant,
    modifier: Modifier = Modifier,
    testTag: String = "dashboard_card_list_skeleton"
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Loading dashboard items" }
            .testTag(testTag)
    ) {
        repeat(count) {
            DashboardCardSkeleton(variant = variant)
        }
    }
}

@Composable
fun ChecklistOverviewSkeleton(
    modifier: Modifier = Modifier,
    testTag: String = "checklist_overview_skeleton"
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = "Loading move-in checklists" }
            .testTag(testTag)
    ) {
        item(key = "checklist_health_skeleton") {
            HeroSummaryCardSkeleton(testTag = "checklist_health_skeleton")
        }
        item(key = "checklist_kpi_strip_skeleton") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                repeat(3) {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = translucentCardSurfaceColor()),
                        border = BorderStroke(1.dp, translucentCardBorder()),
                        modifier = Modifier
                            .weight(1f)
                            .height(88.dp)
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SkeletonCircle(size = 18.dp)
                                SkeletonLine(widthFraction = 0.35f, height = 18.dp)
                            }
                            SkeletonLine(widthFraction = 0.72f, height = 12.dp)
                            SkeletonLine(widthFraction = 0.85f, height = 10.dp)
                        }
                    }
                }
            }
        }
        item(key = "checklist_search_skeleton") {
            SkeletonBox(
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            )
        }
        item(key = "checklist_cards_skeleton") {
            DashboardCardListSkeleton(
                count = 3,
                variant = DashboardSkeletonVariant.LEASE_CARD,
                testTag = "checklist_cards_skeleton"
            )
        }
    }
}

@Composable
fun PaymentHistorySkeleton(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    testTag: String = "tenant_payment_history_skeleton"
) {
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .semantics { contentDescription = "Loading payment history" }
                .testTag(testTag)
        ) {
            item(key = "history_summary_skeleton") {
                HeroSummaryCardSkeleton(testTag = "payment_history_summary_skeleton")
            }
            item(key = "history_chips_skeleton") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonPill(width = 96.dp, height = 36.dp)
                    SkeletonPill(width = 76.dp, height = 36.dp)
                    SkeletonPill(width = 76.dp, height = 36.dp)
                }
            }
            item(key = "history_cards_skeleton") {
                DashboardCardListSkeleton(
                    count = 3,
                    variant = DashboardSkeletonVariant.LEDGER_CARD,
                    testTag = "payment_history_cards_skeleton"
                )
            }
        }
    }
}

@Composable
fun DiscoveryMapSkeleton(
    modifier: Modifier = Modifier,
    testTag: String = "discovery_map_skeleton"
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Loading rental map" }
            .testTag(testTag)
    ) {
        SkeletonBox(
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
        DashboardCardSkeleton(variant = DashboardSkeletonVariant.UNIT_CARD)
    }
}

@Composable
fun ChatMessagesSkeleton(
    modifier: Modifier = Modifier,
    testTag: String = "chat_messages_skeleton"
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Loading conversation messages" }
            .testTag(testTag)
    ) {
        listOf(false, true, false, true).forEach { isMine ->
            Row(
                horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = translucentCardSurfaceColor(),
                    border = BorderStroke(1.dp, translucentCardBorder()),
                    modifier = Modifier.fillMaxWidth(0.76f)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        SkeletonLine(widthFraction = 0.36f, height = 10.dp)
                        SkeletonLine(widthFraction = 0.92f, height = 12.dp)
                        SkeletonLine(widthFraction = 0.68f, height = 12.dp)
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileBootstrapSkeletonScreen(
    modifier: Modifier = Modifier,
    testTag: String = "profile_bootstrap_skeleton"
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = "Loading your RentFlow workspace" }
            .testTag(testTag)
    ) {
        RentFlowAtmosphereBackdrop(modifier = Modifier.fillMaxSize())
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Frosted top app bar placeholder
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = translucentCardSurfaceColor(),
                border = BorderStroke(1.dp, translucentCardBorder()),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SkeletonCircle(size = 30.dp)
                        SkeletonLine(widthFraction = 0.34f, height = 15.dp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SkeletonPill(width = 88.dp, height = 30.dp)
                        SkeletonCircle(size = 32.dp)
                    }
                }
            }

            HeroSummaryCardSkeleton(testTag = "profile_bootstrap_hero_skeleton")
            KpiRowSkeleton(testTag = "profile_bootstrap_kpi_skeleton")
            DonutChartSkeleton(testTag = "profile_bootstrap_chart_skeleton")
            DashboardCardListSkeleton(
                count = 2,
                variant = DashboardSkeletonVariant.LEDGER_CARD,
                testTag = "profile_bootstrap_list_skeleton"
            )
            Spacer(Modifier.weight(1f))
            // Bottom floating dock placeholder
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = translucentCardSurfaceColor(),
                border = BorderStroke(1.dp, translucentCardBorder()),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                ) {
                    repeat(4) {
                        SkeletonPill(width = 56.dp, height = 28.dp)
                    }
                }
            }
        }
    }
}

@Composable
fun QuickActionsRowSkeleton(
    modifier: Modifier = Modifier,
    testTag: String = "tenant_quick_actions_skeleton"
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Loading quick actions" }
            .testTag(testTag)
    ) {
        repeat(3) {
            SkeletonBox(
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            )
        }
    }
}

