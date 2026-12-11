package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.friendlyFirestoreErrorMessage
import com.example.data.model.DailyMetric
import com.example.data.model.DashboardMetrics
import com.example.data.model.InviteStatus
import com.example.data.model.Order
import com.example.data.model.OrderChannel
import com.example.data.model.OrderStatus
import com.example.data.model.Product
import com.example.data.model.UiState
import com.example.data.model.Workspace
import com.example.data.model.WorkspaceInvite
import com.example.data.repository.OpsRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Date

@OptIn(ExperimentalCoroutinesApi::class)
class OpsViewModel(
    private val repository: OpsRepository,
    val currentUserId: String,
    val currentUserEmail: String?,
    val currentUserName: String?,
) : ViewModel() {

    private var bootstrapAttempted = false

    private val _selectedWorkspaceId = MutableStateFlow<String?>(null)
    val selectedWorkspaceId: StateFlow<String?> = _selectedWorkspaceId.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val workspacesState: StateFlow<UiState<List<Workspace>>> = repository
        .observeWorkspaces(currentUserId)
        .map<List<Workspace>, UiState<List<Workspace>>> { list ->
            if (list.isEmpty() && !bootstrapAttempted) {
                bootstrapAttempted = true
                viewModelScope.launch {
                    repository.ensureDefaultWorkspace(currentUserName)
                }
            }
            val currentSelection = _selectedWorkspaceId.value
            if (list.isNotEmpty() && (currentSelection == null || list.none { it.id == currentSelection })) {
                _selectedWorkspaceId.value = list.first().id
            }
            UiState.Success(list)
        }
        .catchFirestoreError("No se pudieron cargar los espacios de trabajo")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val activeWorkspace: StateFlow<Workspace?> = combine(
        workspacesState,
        _selectedWorkspaceId,
    ) { state, selectedId ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == selectedId } ?: list.firstOrNull()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
    )

    val productsState: StateFlow<UiState<List<Product>>> = activeWorkspace
        .flatMapLatest { workspace ->
            if (workspace == null) {
                flowOf<UiState<List<Product>>>(UiState.Success(emptyList()))
            } else {
                repository.observeProducts(workspace.id, currentUserId)
                    .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
                    .catchFirestoreError("No se pudo cargar el inventario")
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val ordersState: StateFlow<UiState<List<Order>>> = activeWorkspace
        .flatMapLatest { workspace ->
            if (workspace == null) {
                flowOf<UiState<List<Order>>>(UiState.Success(emptyList()))
            } else {
                repository.observeOrders(workspace.id, currentUserId)
                    .map<List<Order>, UiState<List<Order>>> { UiState.Success(it) }
                    .catchFirestoreError("No se pudieron cargar los pedidos")
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val ownerInvitesState: StateFlow<UiState<List<WorkspaceInvite>>> = repository
        .observeInvitesForOwner(currentUserId)
        .map<List<WorkspaceInvite>, UiState<List<WorkspaceInvite>>> { UiState.Success(it) }
        .catchFirestoreError("No se pudieron cargar las invitaciones enviadas")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val incomingInvitesState: StateFlow<UiState<List<WorkspaceInvite>>> = repository
        .observeIncomingInvites(currentUserId, currentUserEmail)
        .map<List<WorkspaceInvite>, UiState<List<WorkspaceInvite>>> { UiState.Success(it) }
        .catchFirestoreError("No se pudieron cargar las invitaciones recibidas")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        productsState,
        ordersState,
    ) { prodUi, orderUi ->
        val products = (prodUi as? UiState.Success)?.data.orEmpty()
        val orders = (orderUi as? UiState.Success)?.data.orEmpty()
        computeDashboardMetrics(products, orders)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DashboardMetrics(),
    )

    fun selectWorkspace(workspaceId: String) {
        _selectedWorkspaceId.value = workspaceId
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun showMessage(msg: String) {
        _actionMessage.value = msg
    }

    // --- Acciones de Inventario ---

    fun saveProduct(
        editingProductId: String?,
        name: String,
        description: String,
        category: String,
        unitCost: Double,
        salePrice: Double,
        stockQuantity: Long,
        lowStockThreshold: Long,
        onSuccess: () -> Unit,
    ) {
        val workspace = activeWorkspace.value ?: run {
            _actionMessage.value = "Aún se está inicializando el espacio de trabajo."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = if (editingProductId == null) {
                repository.createProduct(
                    workspaceId = workspace.id,
                    memberUids = workspace.memberUids,
                    name = name,
                    description = description,
                    category = category,
                    unitCost = unitCost,
                    salePrice = salePrice,
                    stockQuantity = stockQuantity,
                    lowStockThreshold = lowStockThreshold,
                )
            } else {
                repository.updateProduct(
                    workspaceId = workspace.id,
                    productId = editingProductId,
                    name = name,
                    description = description,
                    category = category,
                    unitCost = unitCost,
                    salePrice = salePrice,
                    stockQuantity = stockQuantity,
                    lowStockThreshold = lowStockThreshold,
                )
            }
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = if (editingProductId == null) {
                    "Producto registrado en el inventario."
                } else {
                    "Producto actualizado correctamente."
                }
                onSuccess()
            }.onFailure { err ->
                _actionMessage.value = friendlyFirestoreErrorMessage(err, "No se pudo guardar el producto.")
            }
        }
    }

    fun deleteProduct(product: Product) {
        val workspace = activeWorkspace.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteProduct(workspace.id, product.id)
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = "Producto '${product.name}' eliminado."
            }.onFailure { err ->
                _actionMessage.value = friendlyFirestoreErrorMessage(err, "No se pudo eliminar el producto.")
            }
        }
    }

    // --- Acciones de Pedidos ---

    fun createOrder(
        customerName: String,
        customerContact: String,
        channel: OrderChannel,
        notes: String,
        lines: List<Pair<Product, Long>>,
        onSuccess: () -> Unit,
    ) {
        val workspace = activeWorkspace.value ?: run {
            _actionMessage.value = "Aún se está inicializando el espacio de trabajo."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createOrderWithStockDeduction(
                workspaceId = workspace.id,
                memberUids = workspace.memberUids,
                customerName = customerName,
                customerContact = customerContact,
                channel = channel,
                notes = notes,
                requestedLines = lines,
            )
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = "Pedido registrado y stock actualizado automáticamente."
                onSuccess()
            }.onFailure { err ->
                _actionMessage.value = friendlyFirestoreErrorMessage(err, "No se pudo registrar el pedido.")
            }
        }
    }

    fun updateOrderStatus(order: Order, newStatus: OrderStatus) {
        val workspace = activeWorkspace.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateOrderStatus(workspace.id, order, newStatus)
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = if (newStatus == OrderStatus.CANCELLED) {
                    "Pedido cancelado y stock restaurado al inventario."
                } else {
                    "Estado actualizado a ${newStatus.label}."
                }
            }.onFailure { err ->
                _actionMessage.value = friendlyFirestoreErrorMessage(err, "No se pudo actualizar el pedido.")
            }
        }
    }

    // --- Acciones de Equipo ---

    fun renameWorkspace(newName: String) {
        val workspace = activeWorkspace.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateWorkspaceName(workspace.id, newName)
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = "Nombre del negocio actualizado."
            }.onFailure { err ->
                _actionMessage.value = friendlyFirestoreErrorMessage(err, "No se pudo renombrar el negocio.")
            }
        }
    }

    fun inviteMember(email: String, onSuccess: () -> Unit) {
        val workspace = activeWorkspace.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.inviteMemberByEmail(workspace.id, workspace.name, email)
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = "Invitación enviada a $email."
                onSuccess()
            }.onFailure { err ->
                _actionMessage.value = friendlyFirestoreErrorMessage(err, "No se pudo enviar la invitación.")
            }
        }
    }

    fun acceptIncomingInvite(invite: WorkspaceInvite) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.acceptInvite(invite.id)
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = "Invitación aceptada. El administrador finalizará tu acceso al equipo."
            }.onFailure { err ->
                _actionMessage.value = friendlyFirestoreErrorMessage(err, "No se pudo aceptar la invitación.")
            }
        }
    }

    fun approveAcceptedInvite(invite: WorkspaceInvite) {
        if (invite.statusEnum() != InviteStatus.ACCEPTED) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.completeInviteAndSyncMember(invite)
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = "Operador incorporado y sincronizado con el inventario y pedidos."
            }.onFailure { err ->
                _actionMessage.value = friendlyFirestoreErrorMessage(err, "No se pudo completar la incorporación.")
            }
        }
    }

    fun revokeInvite(invite: WorkspaceInvite) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.revokeInvite(invite.id)
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = "Invitación eliminada."
            }.onFailure { err ->
                _actionMessage.value = friendlyFirestoreErrorMessage(err, "No se pudo eliminar la invitación.")
            }
        }
    }

    private fun <T> Flow<UiState<T>>.catchFirestoreError(fallbackMessage: String): Flow<UiState<T>> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, fallbackMessage, rootError)
            emit(UiState.Error(friendlyFirestoreErrorMessage(rootError, fallbackMessage)))
        }

    private companion object {
        const val TAG = "OpsViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}

internal fun computeDashboardMetrics(
    products: List<Product>,
    orders: List<Order>,
    nowMillis: Long = System.currentTimeMillis(),
): DashboardMetrics {
    val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val currentYear = nowCal.get(Calendar.YEAR)
    val currentMonth = nowCal.get(Calendar.MONTH)
    val currentDay = nowCal.get(Calendar.DAY_OF_MONTH)
    val daysInMonth = nowCal.getActualMaximum(Calendar.DAY_OF_MONTH)

    val validOrders = orders.filter { it.statusEnum() != OrderStatus.CANCELLED }

    var todayRevenue = 0.0
    var todayProfit = 0.0
    var todayCount = 0
    var monthRevenue = 0.0
    var monthProfit = 0.0
    var monthCount = 0

    val dailyRevMap = DoubleArray(daysInMonth + 1)
    val dailyProfMap = DoubleArray(daysInMonth + 1)

    val orderCal = Calendar.getInstance()
    validOrders.forEach { order ->
        val orderDate: Date = order.createdAt?.toDate() ?: Date(nowMillis)
        orderCal.time = orderDate
        val y = orderCal.get(Calendar.YEAR)
        val m = orderCal.get(Calendar.MONTH)
        val d = orderCal.get(Calendar.DAY_OF_MONTH)
        if (y == currentYear && m == currentMonth) {
            monthRevenue += order.totalRevenue
            monthProfit += order.netProfit
            monthCount += 1
            if (d in 1..daysInMonth) {
                dailyRevMap[d] += order.totalRevenue
                dailyProfMap[d] += order.netProfit
            }
            if (d == currentDay) {
                todayRevenue += order.totalRevenue
                todayProfit += order.netProfit
                todayCount += 1
            }
        }
    }

    val monthMargin = if (monthRevenue > 0.0) (monthProfit / monthRevenue) * 100.0 else 0.0
    val pendingCount = orders.count {
        val st = it.statusEnum()
        st == OrderStatus.PENDING || st == OrderStatus.PREPARING
    }
    val attentionProducts = products
        .filter { it.needsAttention() }
        .sortedBy { it.stockQuantity }
    val outOfStockCount = products.count { it.hasNoStock() }

    val trend = (1..currentDay).map { day ->
        DailyMetric(
            dayOfMonth = day,
            revenue = dailyRevMap[day],
            profit = dailyProfMap[day],
        )
    }

    return DashboardMetrics(
        todayRevenue = todayRevenue,
        todayNetProfit = todayProfit,
        todayOrdersCount = todayCount,
        monthRevenue = monthRevenue,
        monthNetProfit = monthProfit,
        monthOrdersCount = monthCount,
        monthMarginPercent = monthMargin,
        pendingOrdersCount = pendingCount,
        lowStockProducts = attentionProducts,
        outOfStockCount = outOfStockCount,
        dailyTrend = trend,
        recentOrders = orders.take(5),
    )
}
