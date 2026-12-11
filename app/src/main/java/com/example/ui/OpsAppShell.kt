package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firebase.signOut
import com.example.data.model.Product
import com.example.data.model.UiState
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.InventoryStockFilter
import com.example.ui.screens.NewOrderSheet
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ProductEditorSheet
import com.example.ui.screens.TeamScreen
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverText
import com.example.ui.theme.SlateSurface
import com.example.ui.viewmodel.OpsViewModel
import kotlinx.coroutines.launch

enum class OpsTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    DASHBOARD("Resumen", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    ORDERS("Pedidos", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong),
    INVENTORY("Inventario", Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
    TEAM("Equipo", Icons.Filled.Group, Icons.Outlined.Group),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpsAppShell(
    viewModel: OpsViewModel,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val workspacesState by viewModel.workspacesState.collectAsStateWithLifecycle()
    val activeWorkspace by viewModel.activeWorkspace.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val ownerInvitesState by viewModel.ownerInvitesState.collectAsStateWithLifecycle()
    val incomingInvitesState by viewModel.incomingInvitesState.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(OpsTab.DASHBOARD) }
    var inventoryInitialFilter by remember { mutableStateOf(InventoryStockFilter.ALL) }
    var showProductEditor by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showNewOrderSheet by remember { mutableStateOf(false) }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearActionMessage()
        }
    }

    // Regresar al Resumen al presionar Atrás en pestañas secundarias
    BackHandler(enabled = currentTab != OpsTab.DASHBOARD) {
        currentTab = OpsTab.DASHBOARD
    }

    val allProducts = (productsState as? UiState.Success)?.data.orEmpty()
    val lowStockCount = metrics.lowStockProducts.size

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = SlateSurface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    title = {
                        Column {
                            Text(
                                text = activeWorkspace?.name ?: "OpsPulse",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Back-Office Privado · USD",
                                style = MaterialTheme.typography.labelMedium,
                                color = SilverText,
                            )
                        }
                    },
                    actions = {
                        if (lowStockCount > 0) {
                            Surface(
                                onClick = {
                                    inventoryInitialFilter = InventoryStockFilter.LOW_STOCK
                                    currentTab = OpsTab.INVENTORY
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = AmberContainer,
                                border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.6f)),
                                modifier = Modifier.padding(end = 12.dp),
                            ) {
                                Text(
                                    text = "$lowStockCount alertas",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberOnContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    },
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = SlateSurface,
                    ) {
                        OpsTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (tab == OpsTab.INVENTORY) {
                                        inventoryInitialFilter = InventoryStockFilter.ALL
                                    }
                                    currentTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EmeraldOnContainer,
                                    selectedTextColor = EmeraldPrimary,
                                    indicatorColor = EmeraldContainer,
                                    unselectedIconColor = SilverText,
                                    unselectedTextColor = SilverText,
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (currentTab == OpsTab.DASHBOARD || currentTab == OpsTab.ORDERS) {
                    ExtendedFloatingActionButton(
                        onClick = { showNewOrderSheet = true },
                        containerColor = EmeraldPrimary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                            )
                        },
                        text = {
                            Text(
                                text = "Nuevo Pedido",
                                fontWeight = FontWeight.Bold,
                            )
                        },
                        modifier = Modifier.testTag("fab_new_order"),
                    )
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = SlateSurface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Spacer(modifier = Modifier.size(12.dp))
                        OpsTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (tab == OpsTab.INVENTORY) {
                                        inventoryInitialFilter = InventoryStockFilter.ALL
                                    }
                                    currentTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = EmeraldOnContainer,
                                    selectedTextColor = EmeraldPrimary,
                                    indicatorColor = EmeraldContainer,
                                    unselectedIconColor = SilverText,
                                    unselectedTextColor = SilverText,
                                ),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    when (currentTab) {
                        OpsTab.DASHBOARD -> DashboardScreen(
                            metrics = metrics,
                            onNavigateToInventoryAlerts = {
                                inventoryInitialFilter = InventoryStockFilter.LOW_STOCK
                                currentTab = OpsTab.INVENTORY
                            },
                            onNavigateToOrders = {
                                currentTab = OpsTab.ORDERS
                            },
                        )

                        OpsTab.ORDERS -> OrdersScreen(
                            ordersState = ordersState,
                            onNewOrderClick = { showNewOrderSheet = true },
                            onChangeOrderStatus = { order, newStatus ->
                                viewModel.updateOrderStatus(order, newStatus)
                            },
                        )

                        OpsTab.INVENTORY -> InventoryScreen(
                            productsState = productsState,
                            initialFilter = inventoryInitialFilter,
                            onAddProductClick = {
                                editingProduct = null
                                showProductEditor = true
                            },
                            onEditProductClick = { product ->
                                editingProduct = product
                                showProductEditor = true
                            },
                            onDeleteProductClick = { product ->
                                viewModel.deleteProduct(product)
                            },
                        )

                        OpsTab.TEAM -> TeamScreen(
                            currentUserId = viewModel.currentUserId,
                            currentUserEmail = viewModel.currentUserEmail,
                            currentUserName = viewModel.currentUserName,
                            workspacesState = workspacesState,
                            activeWorkspace = activeWorkspace,
                            ownerInvitesState = ownerInvitesState,
                            incomingInvitesState = incomingInvitesState,
                            isBusy = isBusy,
                            onSelectWorkspace = { viewModel.selectWorkspace(it) },
                            onRenameWorkspace = { viewModel.renameWorkspace(it) },
                            onInviteMember = { email, onSuccess ->
                                viewModel.inviteMember(email, onSuccess)
                            },
                            onAcceptIncomingInvite = { viewModel.acceptIncomingInvite(it) },
                            onApproveAcceptedInvite = { viewModel.approveAcceptedInvite(it) },
                            onRevokeInvite = { viewModel.revokeInvite(it) },
                            onSignOutClick = {
                                scope.launch {
                                    signOut(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onSignOutComplete = onSignedOut,
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showProductEditor) {
        ProductEditorSheet(
            existingProduct = editingProduct,
            isBusy = isBusy,
            onDismiss = { showProductEditor = false },
            onSave = { name, desc, cat, cost, price, stock, threshold ->
                viewModel.saveProduct(
                    editingProductId = editingProduct?.id,
                    name = name,
                    description = desc,
                    category = cat,
                    unitCost = cost,
                    salePrice = price,
                    stockQuantity = stock,
                    lowStockThreshold = threshold,
                    onSuccess = { showProductEditor = false },
                )
            },
        )
    }

    if (showNewOrderSheet) {
        NewOrderSheet(
            products = allProducts,
            isBusy = isBusy,
            onDismiss = { showNewOrderSheet = false },
            onConfirmOrder = { customerName, customerContact, channel, notes, lines ->
                viewModel.createOrder(
                    customerName = customerName,
                    customerContact = customerContact,
                    channel = channel,
                    notes = notes,
                    lines = lines,
                    onSuccess = { showNewOrderSheet = false },
                )
            },
        )
    }
}
