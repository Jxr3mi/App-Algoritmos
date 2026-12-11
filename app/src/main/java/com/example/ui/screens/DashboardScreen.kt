package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DailyMetric
import com.example.data.model.DashboardMetrics
import com.example.data.model.Order
import com.example.data.model.Product
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ExecutiveKpiCard
import com.example.ui.components.OrderChannelBadge
import com.example.ui.components.OrderStatusBadge
import com.example.ui.components.StockStatusBadge
import com.example.ui.components.formatOrderDate
import com.example.ui.components.formatUsd
import com.example.ui.components.tabular
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CobaltSecondary
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.SilverText
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateOutlineSubtle
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceVariant
import java.util.Locale
import kotlin.math.max

@Composable
fun DashboardScreen(
    metrics: DashboardMetrics,
    onNavigateToInventoryAlerts: () -> Unit,
    onNavigateToOrders: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = "Pulso de Hoy",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ExecutiveKpiCard(
                    title = "Vendido Hoy",
                    value = formatUsd(metrics.todayRevenue),
                    subtitle = "${metrics.todayOrdersCount} pedido(s) válido(s)",
                    icon = Icons.Default.AttachMoney,
                    accentColor = CobaltSecondary,
                    modifier = Modifier.weight(1f),
                )
                ExecutiveKpiCard(
                    title = "Ganancia Neta Hoy",
                    value = formatUsd(metrics.todayNetProfit),
                    subtitle = if (metrics.todayRevenue > 0.0) {
                        String.format(
                            Locale.US,
                            "Margen %.1f%%",
                            (metrics.todayNetProfit / metrics.todayRevenue) * 100.0,
                        )
                    } else {
                        "Sin ventas aún hoy"
                    },
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    accentColor = EmeraldPrimary,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Text(
                text = "Acumulado del Mes en Curso",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ExecutiveKpiCard(
                    title = "Ventas del Mes",
                    value = formatUsd(metrics.monthRevenue),
                    subtitle = "${metrics.monthOrdersCount} pedido(s) · ${metrics.pendingOrdersCount} en curso",
                    icon = Icons.Default.CalendarMonth,
                    accentColor = CobaltSecondary,
                    modifier = Modifier.weight(1f),
                )
                ExecutiveKpiCard(
                    title = "Ganancia Neta Mes",
                    value = formatUsd(metrics.monthNetProfit),
                    subtitle = String.format(Locale.US, "Margen neto %.1f%%", metrics.monthMarginPercent),
                    icon = Icons.Default.AccountBalanceWallet,
                    accentColor = EmeraldPrimary,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            MonthlyTrendCard(dailyTrend = metrics.dailyTrend)
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = "Alertas de inventario",
                        tint = if (metrics.lowStockProducts.isNotEmpty()) AmberWarning else EmeraldPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Alertas de Inventario (${metrics.lowStockProducts.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                TextButton(
                    onClick = onNavigateToInventoryAlerts,
                    modifier = Modifier.testTag("dashboard_view_inventory_button"),
                ) {
                    Text("Ver inventario")
                }
            }
        }

        if (metrics.lowStockProducts.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = SlateSurface,
                    border = BorderStroke(1.dp, SlateOutline),
                ) {
                    Text(
                        text = "Todo tu inventario se encuentra por encima de su umbral mínimo de stock.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = EmeraldPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    )
                }
            }
        } else {
            items(metrics.lowStockProducts.take(4), key = { it.id }) { product ->
                LowStockAlertRow(
                    product = product,
                    onClick = onNavigateToInventoryAlerts,
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Últimos Pedidos",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                TextButton(
                    onClick = onNavigateToOrders,
                    modifier = Modifier.testTag("dashboard_view_orders_button"),
                ) {
                    Text("Ver todos")
                }
            }
        }

        if (metrics.recentOrders.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.ShoppingBag,
                    title = "Sin pedidos registrados",
                    description = "Usa el botón + Pedido para registrar ventas de WhatsApp, redes sociales o llamadas y descontar stock automáticamente.",
                )
            }
        } else {
            items(metrics.recentOrders, key = { it.id }) { order ->
                RecentOrderSummaryCard(
                    order = order,
                    onClick = onNavigateToOrders,
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(72.dp))
        }
    }
}

@Composable
private fun MonthlyTrendCard(dailyTrend: List<DailyMetric>) {
    val visibleDays = dailyTrend.takeLast(14)
    Surface(
        shape = MaterialTheme.shapes.large,
        color = SlateSurface,
        border = BorderStroke(1.dp, SlateOutline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Tendencia Diaria del Mes",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Últimos ${visibleDays.size} días activos · Ventas vs. Ganancia",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverText,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LegendDot(color = CobaltSecondary, label = "Venta")
                    LegendDot(color = EmeraldPrimary, label = "Ganancia")
                }
            }

            if (visibleDays.isEmpty() || visibleDays.all { it.revenue == 0.0 && it.profit == 0.0 }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Las barras de ventas y ganancias aparecerán aquí al registrar pedidos este mes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverText,
                    )
                }
            } else {
                val maxVal = max(
                    1.0,
                    visibleDays.maxOf { max(it.revenue, max(0.0, it.profit)) }
                )
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                ) {
                    val slotWidth = size.width / visibleDays.size.coerceAtLeast(1)
                    val barWidth = (slotWidth * 0.28f).coerceIn(4f, 18f)
                    val gap = (barWidth * 0.35f).coerceAtLeast(2f)

                    // Guías horizontales sutiles
                    for (step in 1..3) {
                        val y = size.height * (step / 4f)
                        drawLine(
                            color = SlateOutlineSubtle,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1f,
                        )
                    }

                    visibleDays.forEachIndexed { index, metric ->
                        val centerX = slotWidth * index + slotWidth / 2f
                        val revHeight = ((metric.revenue / maxVal) * (size.height - 8f)).toFloat()
                            .coerceAtLeast(if (metric.revenue > 0.0) 4f else 0f)
                        val profHeight = ((max(0.0, metric.profit) / maxVal) * (size.height - 8f)).toFloat()
                            .coerceAtLeast(if (metric.profit > 0.0) 4f else 0f)

                        if (revHeight > 0f) {
                            drawRoundRect(
                                color = CobaltSecondary,
                                topLeft = Offset(centerX - barWidth - gap / 2f, size.height - revHeight),
                                size = Size(barWidth, revHeight),
                                cornerRadius = CornerRadius(4f, 4f),
                            )
                        }
                        if (profHeight > 0f) {
                            drawRoundRect(
                                color = EmeraldPrimary,
                                topLeft = Offset(centerX + gap / 2f, size.height - profHeight),
                                size = Size(barWidth, profHeight),
                                cornerRadius = CornerRadius(4f, 4f),
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Día ${visibleDays.first().dayOfMonth}",
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = SilverText,
                    )
                    Text(
                        text = "Máximo diario: ${formatUsd(maxVal)}",
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = SilverText,
                    )
                    Text(
                        text = "Día ${visibleDays.last().dayOfMonth}",
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = SilverText,
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(
            modifier = Modifier.size(8.dp),
            shape = RoundedCornerShape(999.dp),
            color = color,
        ) {}
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SilverText,
        )
    }
}

@Composable
private fun LowStockAlertRow(
    product: Product,
    onClick: () -> Unit,
) {
    val borderColor = if (product.hasNoStock()) CrimsonDanger.copy(alpha = 0.5f) else AmberWarning.copy(alpha = 0.45f)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = if (product.hasNoStock()) SlateSurfaceVariant else AmberContainer.copy(alpha = 0.25f),
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${product.category} · Umbral mínimo: ${product.lowStockThreshold} u.",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = AmberOnContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.size(10.dp))
            StockStatusBadge(product = product)
        }
    }
}

@Composable
private fun RecentOrderSummaryCard(
    order: Order,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = SlateSurface,
        border = BorderStroke(1.dp, SlateOutline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = order.customerName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    OrderChannelBadge(channel = order.channelEnum())
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OrderStatusBadge(status = order.statusEnum())
                    Text(
                        text = formatOrderDate(order.createdAt),
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = SilverText,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatUsd(order.totalRevenue),
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "+${formatUsd(order.netProfit)} neta",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = EmeraldPrimary,
                )
            }
        }
    }
}
