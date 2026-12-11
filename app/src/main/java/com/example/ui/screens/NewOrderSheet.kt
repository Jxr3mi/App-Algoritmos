package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.OrderChannel
import com.example.data.model.Product
import com.example.data.repository.OpsRepository.OrderLineRequest
import com.example.ui.components.StockStatusBadge
import com.example.ui.components.formatUsd
import com.example.ui.components.tabular
import com.example.ui.theme.CobaltSecondary
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.SilverText
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceVariant
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewOrderSheet(
    products: List<Product>,
    isBusy: Boolean,
    onLoadStarterCatalog: () -> Unit,
    onDismiss: () -> Unit,
    onConfirmOrder: (
        customerName: String,
        customerContact: String,
        channel: OrderChannel,
        notes: String,
        lines: List<OrderLineRequest>,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var customerName by remember { mutableStateOf("") }
    var customerContact by remember { mutableStateOf("") }
    var selectedChannel by remember { mutableStateOf(OrderChannel.WHATSAPP) }
    var notes by remember { mutableStateOf("") }
    var productSearch by remember { mutableStateOf("") }
    val quantities = remember { mutableStateMapOf<String, Long>() }
    var validationError by remember { mutableStateOf<String?>(null) }

    val availableProducts = remember(products, productSearch) {
        val q = productSearch.trim().lowercase(Locale.getDefault())
        products.filter { p ->
            p.stockQuantity > 0L &&
                (q.isBlank() ||
                    p.name.lowercase(Locale.getDefault()).contains(q) ||
                    p.category.lowercase(Locale.getDefault()).contains(q) ||
                    p.description.lowercase(Locale.getDefault()).contains(q))
        }
    }

    val selectedLines = remember(products, quantities.toMap()) {
        products.mapNotNull { product ->
            val qty = quantities[product.id] ?: 0L
            if (qty > 0L) OrderLineRequest(product, qty) else null
        }
    }

    val totalRevenue = selectedLines.sumOf { line -> line.product.salePrice * line.quantity }
    val totalCost = selectedLines.sumOf { line -> line.product.unitCost * line.quantity }
    val netProfit = totalRevenue - totalCost
    val totalUnits = selectedLines.sumOf { line -> line.quantity }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Registrar Pedido Manual",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "El stock del inventario se descontará automáticamente al confirmar.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverText,
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Canal de ingreso",
                        style = MaterialTheme.typography.labelLarge,
                        color = SilverText,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OrderChannel.entries.forEach { channel ->
                            FilterChip(
                                selected = selectedChannel == channel,
                                onClick = { selectedChannel = channel },
                                label = { Text(channel.label) },
                            )
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { if (it.length <= 100) customerName = it },
                    label = { Text("Nombre del cliente *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_customer_input"),
                )
            }

            item {
                OutlinedTextField(
                    value = customerContact,
                    onValueChange = { if (it.length <= 80) customerContact = it },
                    label = { Text("Teléfono / Usuario / Dirección (opcional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_contact_input"),
                )
            }

            item {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { if (it.length <= 400) notes = it },
                    label = { Text("Notas internas de entrega (opcional)") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_notes_input"),
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Seleccionar productos (${availableProducts.size} disponibles)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedTextField(
                        value = productSearch,
                        onValueChange = { productSearch = it },
                        placeholder = { Text("Buscar leche, arroz, azúcar, gaseosa, harina...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Buscar productos para el pedido",
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("order_product_search_input"),
                    )
                }
            }

            if (availableProducts.isEmpty()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = SlateSurfaceVariant,
                        border = BorderStroke(1.dp, SlateOutline),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = if (products.none { it.stockQuantity > 0L }) {
                                    "No hay productos con stock disponible en este momento."
                                } else {
                                    "Ningún producto disponible coincide con tu búsqueda."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = SilverText,
                            )
                            if (products.isEmpty()) {
                                OutlinedButton(
                                    onClick = onLoadStarterCatalog,
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("load_starter_catalog_button"),
                                ) {
                                    Text("Cargar catálogo de abarrotes ahora")
                                }
                            }
                        }
                    }
                }
            } else {
                items(availableProducts, key = { it.id }) { product ->
                    val currentQty = quantities[product.id] ?: 0L
                    OrderProductSelectorRow(
                        product = product,
                        quantity = currentQty,
                        onDecrement = {
                            if (currentQty > 0L) {
                                quantities[product.id] = currentQty - 1L
                            }
                        },
                        onIncrement = {
                            if (currentQty < product.stockQuantity) {
                                quantities[product.id] = currentQty + 1L
                            }
                        },
                    )
                }
            }

            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = SlateSurfaceVariant,
                    border = BorderStroke(1.dp, SlateOutline),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Total Venta ($totalUnits u.)", color = SilverText)
                            Text(
                                text = formatUsd(totalRevenue),
                                style = MaterialTheme.typography.titleMedium.tabular(),
                                fontWeight = FontWeight.Bold,
                                color = CobaltSecondary,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Costo Productos", color = SilverText)
                            Text(
                                text = formatUsd(totalCost),
                                style = MaterialTheme.typography.bodyMedium.tabular(),
                                color = SilverText,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Ganancia Neta Estimada", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = formatUsd(netProfit),
                                style = MaterialTheme.typography.titleMedium.tabular(),
                                fontWeight = FontWeight.Bold,
                                color = if (netProfit >= 0) EmeraldPrimary else CrimsonDanger,
                            )
                        }
                    }
                }
            }

            if (validationError != null) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = CrimsonContainer,
                        border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = validationError ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CrimsonOnContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Text("Cancelar")
                    }
                    Button(
                        onClick = {
                            when {
                                customerName.trim().isBlank() ->
                                    validationError = "Ingresa el nombre del cliente."
                                selectedLines.isEmpty() ->
                                    validationError = "Selecciona al menos un producto del inventario."
                                selectedLines.size > 30 ->
                                    validationError = "Máximo 30 líneas de producto por pedido."
                                else -> {
                                    validationError = null
                                    onConfirmOrder(
                                        customerName.trim(),
                                        customerContact.trim(),
                                        selectedChannel,
                                        notes.trim(),
                                        selectedLines,
                                    )
                                }
                            }
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldPrimary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .weight(2f)
                            .height(48.dp)
                            .testTag("confirm_order_button"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text("Confirmar Pedido", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun OrderProductSelectorRow(
    product: Product,
    quantity: Long,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (quantity > 0L) CobaltSecondary.copy(alpha = 0.08f) else SlateSurfaceVariant,
        border = BorderStroke(
            1.dp,
            if (quantity > 0L) CobaltSecondary.copy(alpha = 0.5f) else SlateOutline,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = product.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatUsd(product.salePrice),
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        color = CobaltSecondary,
                    )
                    StockStatusBadge(product = product)
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(
                    onClick = onDecrement,
                    enabled = quantity > 0L,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = "Quitar unidad de ${product.name}",
                    )
                }
                Text(
                    text = quantity.toString(),
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(
                    onClick = onIncrement,
                    enabled = quantity < product.stockQuantity,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Agregar unidad de ${product.name}",
                    )
                }
            }
        }
    }
}
