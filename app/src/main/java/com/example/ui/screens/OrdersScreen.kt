package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.OrderChannelBadge
import com.example.ui.components.OrderStatusBadge
import com.example.ui.components.formatOrderDate
import com.example.ui.components.formatUsd
import com.example.ui.components.tabular
import com.example.ui.theme.CobaltSecondary
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.SilverText
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceVariant
import java.util.Locale

@Composable
fun OrdersScreen(
    ordersState: UiState<List<Order>>,
    onNewOrderClick: () -> Unit,
    onChangeOrderStatus: (Order, OrderStatus) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf<OrderStatus?>(null) }
    var orderPendingCancel by remember { mutableStateOf<Order?>(null) }

    when (ordersState) {
        is UiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = EmeraldPrimary)
            }
        }
        is UiState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                EmptyStatePanel(
                    icon = Icons.Default.WarningAmber,
                    title = "Error al cargar pedidos",
                    description = ordersState.message,
                )
            }
        }
        is UiState.Success -> {
            val allOrders = ordersState.data
            val filteredOrders = remember(allOrders, searchQuery, selectedStatus) {
                val query = searchQuery.trim().lowercase(Locale.getDefault())
                allOrders.filter { order ->
                    val matchesStatus = selectedStatus == null || order.statusEnum() == selectedStatus
                    val matchesQuery = query.isBlank() ||
                        order.customerName.lowercase(Locale.getDefault()).contains(query) ||
                        order.customerContact.lowercase(Locale.getDefault()).contains(query) ||
                        order.channelEnum().label.lowercase(Locale.getDefault()).contains(query) ||
                        order.items.any { it.productName.lowercase(Locale.getDefault()).contains(query) }
                    matchesStatus && matchesQuery
                }
            }

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Pedidos (${allOrders.size})",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "Seguimiento operativo y cambios de estado",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SilverText,
                            )
                        }
                        Button(
                            onClick = onNewOrderClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldPrimary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("orders_new_order_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Pedido", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Buscar por cliente, canal o producto...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Buscar pedidos",
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("orders_search_input"),
                    )
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = selectedStatus == null,
                            onClick = { selectedStatus = null },
                            label = { Text("Todos") },
                        )
                        OrderStatus.entries.forEach { status ->
                            FilterChip(
                                selected = selectedStatus == status,
                                onClick = { selectedStatus = status },
                                label = { Text(status.label) },
                            )
                        }
                    }
                }

                if (filteredOrders.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            title = if (allOrders.isEmpty()) "Sin pedidos aún" else "Sin resultados",
                            description = if (allOrders.isEmpty()) {
                                "Registra manualmente los pedidos de WhatsApp, redes sociales o llamadas para llevar control y descontar stock al instante."
                            } else {
                                "No hay pedidos que coincidan con el filtro aplicado."
                            },
                            action = if (allOrders.isEmpty()) {
                                {
                                    Button(
                                        onClick = onNewOrderClick,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = EmeraldPrimary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                        ),
                                    ) {
                                        Text("Registrar primer pedido")
                                    }
                                }
                            } else null,
                        )
                    }
                } else {
                    items(filteredOrders, key = { it.id }) { order ->
                        OrderTrackingCard(
                            order = order,
                            onSelectStatus = { newStatus ->
                                if (newStatus == OrderStatus.CANCELLED) {
                                    orderPendingCancel = order
                                } else {
                                    onChangeOrderStatus(order, newStatus)
                                }
                            },
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
        else -> {}
    }

    val cancelTarget = orderPendingCancel
    if (cancelTarget != null) {
        AlertDialog(
            onDismissRequest = { orderPendingCancel = null },
            containerColor = SlateSurface,
            title = { Text("Cancelar pedido") },
            text = {
                Text(
                    "Al cancelar el pedido de '${cancelTarget.customerName}', las unidades vendidas se restaurarán automáticamente al inventario y el pedido dejará de contar en las ventas del día y del mes."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onChangeOrderStatus(cancelTarget, OrderStatus.CANCELLED)
                        orderPendingCancel = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonDanger),
                ) {
                    Text("Cancelar y restaurar stock")
                }
            },
            dismissButton = {
                TextButton(onClick = { orderPendingCancel = null }) {
                    Text("Volver")
                }
            },
        )
    }
}

@Composable
private fun OrderTrackingCard(
    order: Order,
    onSelectStatus: (OrderStatus) -> Unit,
) {
    var statusMenuExpanded by remember { mutableStateOf(false) }
    val currentStatus = order.statusEnum()

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = SlateSurface,
        border = BorderStroke(
            1.dp,
            if (currentStatus == OrderStatus.CANCELLED) CrimsonDanger.copy(alpha = 0.35f) else SlateOutline,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = order.customerName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (order.customerContact.isNotBlank()) {
                        Text(
                            text = order.customerContact,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = formatOrderDate(order.createdAt),
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = SilverText,
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OrderChannelBadge(channel = order.channelEnum())
                    OrderStatusBadge(status = currentStatus)
                }
            }

            Surface(
                shape = MaterialTheme.shapes.small,
                color = SlateSurfaceVariant,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    order.items.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${item.quantity}x ${item.productName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = formatUsd(item.lineRevenue()),
                                style = MaterialTheme.typography.bodyMedium.tabular(),
                                color = SilverText,
                            )
                        }
                    }
                }
            }

            if (order.notes.isNotBlank()) {
                Text(
                    text = "Nota: ${order.notes}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SilverText,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Total: ${formatUsd(order.totalRevenue)}",
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = CobaltSecondary,
                    )
                    Text(
                        text = if (currentStatus == OrderStatus.CANCELLED) {
                            "Anulado · Stock restaurado"
                        } else {
                            "Ganancia neta: ${formatUsd(order.netProfit)}"
                        },
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = if (currentStatus == OrderStatus.CANCELLED) CrimsonDanger else EmeraldPrimary,
                    )
                }

                if (currentStatus != OrderStatus.CANCELLED) {
                    Box {
                        OutlinedButton(
                            onClick = { statusMenuExpanded = true },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("change_order_status_button"),
                        ) {
                            Text("Estado: ${currentStatus.label}")
                            Spacer(modifier = Modifier.size(4.dp))
                            Icon(
                                imageVector = Icons.Default.ExpandMore,
                                contentDescription = "Cambiar estado del pedido",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = statusMenuExpanded,
                            onDismissRequest = { statusMenuExpanded = false },
                        ) {
                            OrderStatus.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = option.label,
                                            color = if (option == OrderStatus.CANCELLED) {
                                                CrimsonDanger
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                        )
                                    },
                                    onClick = {
                                        statusMenuExpanded = false
                                        if (option != currentStatus) {
                                            onSelectStatus(option)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
