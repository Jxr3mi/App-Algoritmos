package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Product
import com.example.ui.components.formatUsd
import com.example.ui.components.tabular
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
fun ProductEditorSheet(
    existingProduct: Product?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        description: String,
        category: String,
        unitCost: Double,
        salePrice: Double,
        stockQuantity: Long,
        lowStockThreshold: Long,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(existingProduct) { mutableStateOf(existingProduct?.name ?: "") }
    var category by remember(existingProduct) { mutableStateOf(existingProduct?.category ?: "") }
    var description by remember(existingProduct) { mutableStateOf(existingProduct?.description ?: "") }
    var unitCostText by remember(existingProduct) {
        mutableStateOf(existingProduct?.unitCost?.toString() ?: "")
    }
    var salePriceText by remember(existingProduct) {
        mutableStateOf(existingProduct?.salePrice?.toString() ?: "")
    }
    var stockText by remember(existingProduct) {
        mutableStateOf(existingProduct?.stockQuantity?.toString() ?: "")
    }
    var thresholdText by remember(existingProduct) {
        mutableStateOf(existingProduct?.lowStockThreshold?.toString() ?: "5")
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val parsedCost = unitCostText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val parsedPrice = salePriceText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val previewProfit = parsedPrice - parsedCost
    val previewMargin = if (parsedPrice > 0.0) (previewProfit / parsedPrice) * 100.0 else 0.0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (existingProduct == null) "Nuevo Producto" else "Editar Producto",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 100) name = it },
                label = { Text("Nombre del producto *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_name_input"),
            )

            OutlinedTextField(
                value = category,
                onValueChange = { if (it.length <= 50) category = it },
                label = { Text("Categoría * (ej. Accesorios, Ropa, Bebidas)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_category_input"),
            )

            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= 400) description = it },
                label = { Text("Descripción o variante (opcional)") },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_description_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = unitCostText,
                    onValueChange = { unitCostText = it },
                    label = { Text("Costo USD *") },
                    prefix = { Text("$") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_cost_input"),
                )
                OutlinedTextField(
                    value = salePriceText,
                    onValueChange = { salePriceText = it },
                    label = { Text("Precio Venta USD *") },
                    prefix = { Text("$") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_price_input"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = stockText,
                    onValueChange = { stockText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Stock actual *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_stock_input"),
                )
                OutlinedTextField(
                    value = thresholdText,
                    onValueChange = { thresholdText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Alerta stock bajo *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_threshold_input"),
                )
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = SlateSurfaceVariant,
                border = BorderStroke(1.dp, SlateOutline),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Ganancia neta por unidad",
                            style = MaterialTheme.typography.labelLarge,
                            color = SilverText,
                        )
                        Text(
                            text = String.format(Locale.US, "Margen estimado: %.1f%%", previewMargin),
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                            color = SilverText,
                        )
                    }
                    Text(
                        text = formatUsd(previewProfit),
                        style = MaterialTheme.typography.titleLarge.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = if (previewProfit >= 0) EmeraldPrimary else CrimsonDanger,
                    )
                }
            }

            if (validationError != null) {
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
                        val cleanName = name.trim()
                        val cleanCat = category.trim()
                        val cost = unitCostText.replace(",", ".").toDoubleOrNull()
                        val price = salePriceText.replace(",", ".").toDoubleOrNull()
                        val stock = stockText.toLongOrNull()
                        val threshold = thresholdText.toLongOrNull()

                        when {
                            cleanName.isBlank() -> validationError = "Ingresa el nombre del producto."
                            cleanCat.isBlank() -> validationError = "Ingresa la categoría del producto."
                            cost == null || cost < 0.0 -> validationError = "Ingresa un costo válido (>= 0)."
                            price == null || price < 0.0 -> validationError = "Ingresa un precio válido (>= 0)."
                            stock == null || stock < 0L -> validationError = "Ingresa una cantidad en stock válida."
                            threshold == null || threshold < 0L -> validationError = "Ingresa un umbral de alerta válido."
                            else -> {
                                validationError = null
                                onSave(
                                    cleanName,
                                    description.trim(),
                                    cleanCat,
                                    cost,
                                    price,
                                    stock,
                                    threshold,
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
                        .testTag("save_product_button"),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(
                            text = if (existingProduct == null) "Guardar Producto" else "Actualizar",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
