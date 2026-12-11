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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.data.model.Product
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StockStatusBadge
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
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceVariant
import java.util.Locale

enum class InventoryStockFilter(val label: String) {
    ALL("Todos"),
    LOW_STOCK("Stock bajo"),
    OUT_OF_STOCK("Agotados"),
}

@Composable
fun InventoryScreen(
    productsState: UiState<List<Product>>,
    initialFilter: InventoryStockFilter,
    onAddProductClick: () -> Unit,
    onLoadStarterCatalog: () -> Unit,
    onEditProductClick: (Product) -> Unit,
    onDeleteProductClick: (Product) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var stockFilter by remember(initialFilter) { mutableStateOf(initialFilter) }
    var selectedCategory by remember { mutableStateOf("Todas") }
    var productToDelete by remember { mutableStateOf<Product?>(null) }

    when (productsState) {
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
                    title = "Error al cargar inventario",
                    description = productsState.message,
                )
            }
        }
        is UiState.Success -> {
            val allProducts = productsState.data
            val categories = remember(allProducts) {
                listOf("Todas") + allProducts.map { it.category.trim() }.filter { it.isNotBlank() }.distinct().sorted()
            }
            val attentionCount = remember(allProducts) { allProducts.count { it.needsAttention() } }

            val filteredProducts = remember(allProducts, searchQuery, stockFilter, selectedCategory) {
                val query = searchQuery.trim().lowercase(Locale.getDefault())
                allProducts.filter { p ->
                    val matchesQuery = query.isBlank() ||
                        p.name.lowercase(Locale.getDefault()).contains(query) ||
                        p.category.lowercase(Locale.getDefault()).contains(query) ||
                        p.description.lowercase(Locale.getDefault()).contains(query)
                    val matchesCategory = selectedCategory == "Todas" ||
                        p.category.equals(selectedCategory, ignoreCase = true)
                    val matchesStock = when (stockFilter) {
                        InventoryStockFilter.ALL -> true
                        InventoryStockFilter.LOW_STOCK -> p.needsAttention()
                        InventoryStockFilter.OUT_OF_STOCK -> p.hasNoStock()
                    }
                    matchesQuery && matchesCategory && matchesStock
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
                                text = "Inventario (${allProducts.size})",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "Costos, precios y umbral de alerta por producto",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SilverText,
                            )
                        }
                        Button(
                            onClick = onAddProductClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldPrimary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("add_product_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Producto", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (attentionCount > 0) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = AmberContainer.copy(alpha = 0.4f),
                            border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.5f)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WarningAmber,
                                    contentDescription = "Alerta de stock",
                                    tint = AmberWarning,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "$attentionCount producto(s) con poco stock o agotados.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AmberOnContainer,
                                )
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Buscar por nombre, categoría o descripción...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Buscar productos",
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("inventory_search_input"),
                    )
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InventoryStockFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = stockFilter == filter,
                                onClick = { stockFilter = filter },
                                label = { Text(filter.label) },
                            )
                        }
                    }
                }

                if (categories.size > 2) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            categories.forEach { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { selectedCategory = cat },
                                    label = { Text(cat) },
                                )
                            }
                        }
                    }
                }

                if (filteredProducts.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Default.Inventory2,
                            title = if (allProducts.isEmpty()) "Inventario vacío" else "Sin resultados",
                            description = if (allProducts.isEmpty()) {
                                "Agrega tu primer producto con costo, precio de venta y umbral de alerta para empezar a registrar pedidos."
                            } else {
                                "Ningún producto coincide con la búsqueda o el filtro actual."
                            },
                            action = if (allProducts.isEmpty()) {
                                {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Button(
                                            onClick = onAddProductClick,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = EmeraldPrimary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                            ),
                                        ) {
                                            Text("Agregar primer producto")
                                        }
                                        TextButton(onClick = onLoadStarterCatalog) {
                                            Text("Cargar catálogo de abarrotes")
                                        }
                                    }
                                }
                            } else null,
                        )
                    }
                } else {
                    items(filteredProducts, key = { it.id }) { product ->
                        ProductInventoryCard(
                            product = product,
                            onEdit = { onEditProductClick(product) },
                            onDelete = { productToDelete = product },
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
        else -> {}
    }

    val pendingDelete = productToDelete
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { productToDelete = null },
            containerColor = SlateSurface,
            title = { Text("Eliminar producto") },
            text = {
                Text(
                    "¿Seguro que deseas eliminar '${pendingDelete.name}' del inventario? Los pedidos anteriores conservarán su registro histórico."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProductClick(pendingDelete)
                        productToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonDanger),
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { productToDelete = null }) {
                    Text("Cancelar")
                }
            },
        )
    }
}

@Composable
private fun ProductInventoryCard(
    product: Product,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val borderColor = when {
        product.hasNoStock() -> CrimsonDanger.copy(alpha = 0.55f)
        product.hasLowStock() -> AmberWarning.copy(alpha = 0.55f)
        else -> SlateOutline
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = SlateSurface,
        border = BorderStroke(1.dp, borderColor),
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
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${product.category} · Alerta <= ${product.lowStockThreshold} u.",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = SilverText,
                    )
                }
                Spacer(modifier = Modifier.size(8.dp))
                StockStatusBadge(product = product)
            }

            if (product.description.isNotBlank()) {
                Text(
                    text = product.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SilverText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Surface(
                shape = MaterialTheme.shapes.small,
                color = SlateSurfaceVariant,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MetricMiniColumn(
                        label = "Costo",
                        value = formatUsd(product.unitCost),
                        valueColor = SilverText,
                    )
                    MetricMiniColumn(
                        label = "Precio Venta",
                        value = formatUsd(product.salePrice),
                        valueColor = CobaltSecondary,
                    )
                    MetricMiniColumn(
                        label = "Ganancia/u.",
                        value = formatUsd(product.unitProfit()),
                        valueColor = if (product.unitProfit() >= 0) EmeraldPrimary else CrimsonDanger,
                    )
                    MetricMiniColumn(
                        label = "Margen",
                        value = String.format(Locale.US, "%.0f%%", product.marginPercent()),
                        valueColor = EmeraldPrimary,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("edit_product_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Editar ${product.name}",
                        tint = CobaltSecondary,
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_product_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Eliminar ${product.name}",
                        tint = CrimsonDanger,
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricMiniColumn(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SilverText,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.tabular(),
            fontWeight = FontWeight.Bold,
            color = valueColor,
        )
    }
}
