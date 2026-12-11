package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.InviteStatus
import com.example.data.model.Order
import com.example.data.model.OrderChannel
import com.example.data.model.OrderStatus
import com.example.data.model.Product
import com.example.data.model.Workspace
import com.example.data.model.WorkspaceInvite
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class OpsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        require(!uid.isNullOrBlank()) { "Debes iniciar sesión con Google antes de operar." }
        return uid
    }

    // --- Observación en tiempo real ---

    fun observeWorkspaces(uid: String): Flow<List<Workspace>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "workspaces"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Workspace::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeProducts(workspaceId: String, uid: String): Flow<List<Product>> = flow {
        if (workspaceId.isBlank() || uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "workspaces/$workspaceId/products"
        emitAll(
            db.collection("workspaces")
                .document(workspaceId)
                .collection("products")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Product::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.name.lowercase(Locale.getDefault()) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeOrders(workspaceId: String, uid: String): Flow<List<Order>> = flow {
        if (workspaceId.isBlank() || uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "workspaces/$workspaceId/orders"
        emitAll(
            db.collection("workspaces")
                .document(workspaceId)
                .collection("orders")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Order::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeInvitesForOwner(uid: String): Flow<List<WorkspaceInvite>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "workspace_invites"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WorkspaceInvite::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeIncomingInvites(uid: String, email: String?): Flow<List<WorkspaceInvite>> = flow {
        val normalizedEmail = email?.trim()?.lowercase(Locale.US).orEmpty()
        if (uid.isBlank() || normalizedEmail.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "workspace_invites"
        emitAll(
            db.collection(path)
                .whereEqualTo("invitedEmail", normalizedEmail)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WorkspaceInvite::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).filter { it.status == InviteStatus.PENDING.name || it.status == InviteStatus.ACCEPTED.name }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    private fun handleFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: error
        if (auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    // --- Espacio de trabajo ---

    suspend fun ensureDefaultWorkspace(displayName: String?): Result<String> {
        val path = "workspaces"
        return try {
            val uid = requireUserId()
            val existing = db.collection("workspaces")
                .whereArrayContains("memberUids", uid)
                .limit(1)
                .get()
                .await()
            if (!existing.isEmpty) {
                return Result.success(existing.documents.first().id)
            }
            val cleanName = displayName?.trim()?.take(40).orEmpty()
            val workspaceName = if (cleanName.isNotEmpty()) "Negocio de $cleanName" else "Mi Negocio"
            val docRef = db.collection("workspaces").document()
            val payload = mapOf(
                "name" to workspaceName.take(80),
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWorkspaceName(workspaceId: String, newName: String): Result<Unit> {
        val path = "workspaces/$workspaceId"
        return try {
            requireUserId()
            val trimmed = newName.trim()
            require(trimmed.length in 1..80) { "El nombre del negocio debe tener entre 1 y 80 caracteres." }
            db.collection("workspaces").document(workspaceId)
                .update(
                    mapOf(
                        "name" to trimmed,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CRUD Productos ---

    suspend fun createProduct(
        workspaceId: String,
        memberUids: List<String>,
        name: String,
        description: String,
        category: String,
        unitCost: Double,
        salePrice: Double,
        stockQuantity: Long,
        lowStockThreshold: Long,
    ): Result<Unit> {
        var path = "workspaces/$workspaceId/products"
        return try {
            val uid = requireUserId()
            require(workspaceId.isNotBlank()) { "Espacio de trabajo inválido." }
            val cleanName = name.trim()
            val cleanDesc = description.trim()
            val cleanCategory = category.trim()
            require(cleanName.length in 1..100) { "El nombre debe tener entre 1 y 100 caracteres." }
            require(cleanDesc.length <= 400) { "La descripción no puede superar 400 caracteres." }
            require(cleanCategory.length in 1..50) { "La categoría debe tener entre 1 y 50 caracteres." }
            require(unitCost in 0.0..1_000_000.0) { "El costo unitario es inválido." }
            require(salePrice in 0.0..1_000_000.0) { "El precio de venta es inválido." }
            require(stockQuantity in 0L..1_000_000L) { "El stock debe ser mayor o igual a 0." }
            require(lowStockThreshold in 0L..100_000L) { "El umbral de stock bajo es inválido." }

            val members = if (uid in memberUids) memberUids else (memberUids + uid).distinct()
            val docRef = db.collection("workspaces").document(workspaceId)
                .collection("products").document()
            path = docRef.path
            val payload = mapOf(
                "workspaceId" to workspaceId,
                "memberUids" to members,
                "name" to cleanName,
                "description" to cleanDesc,
                "category" to cleanCategory,
                "unitCost" to unitCost,
                "salePrice" to salePrice,
                "stockQuantity" to stockQuantity,
                "lowStockThreshold" to lowStockThreshold,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProduct(
        workspaceId: String,
        productId: String,
        name: String,
        description: String,
        category: String,
        unitCost: Double,
        salePrice: Double,
        stockQuantity: Long,
        lowStockThreshold: Long,
    ): Result<Unit> {
        val path = "workspaces/$workspaceId/products/$productId"
        return try {
            requireUserId()
            require(workspaceId.isNotBlank() && productId.isNotBlank()) { "Identificador de producto inválido." }
            val cleanName = name.trim()
            val cleanDesc = description.trim()
            val cleanCategory = category.trim()
            require(cleanName.length in 1..100) { "El nombre debe tener entre 1 y 100 caracteres." }
            require(cleanDesc.length <= 400) { "La descripción no puede superar 400 caracteres." }
            require(cleanCategory.length in 1..50) { "La categoría debe tener entre 1 y 50 caracteres." }
            require(unitCost in 0.0..1_000_000.0) { "El costo unitario es inválido." }
            require(salePrice in 0.0..1_000_000.0) { "El precio de venta es inválido." }
            require(stockQuantity in 0L..1_000_000L) { "El stock debe ser mayor o igual a 0." }
            require(lowStockThreshold in 0L..100_000L) { "El umbral de stock bajo es inválido." }

            db.collection("workspaces").document(workspaceId)
                .collection("products").document(productId)
                .update(
                    mapOf(
                        "name" to cleanName,
                        "description" to cleanDesc,
                        "category" to cleanCategory,
                        "unitCost" to unitCost,
                        "salePrice" to salePrice,
                        "stockQuantity" to stockQuantity,
                        "lowStockThreshold" to lowStockThreshold,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(workspaceId: String, productId: String): Result<Unit> {
        val path = "workspaces/$workspaceId/products/$productId"
        return try {
            requireUserId()
            require(workspaceId.isNotBlank() && productId.isNotBlank()) { "Producto inválido." }
            db.collection("workspaces").document(workspaceId)
                .collection("products").document(productId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Pedidos con descuento y restauración transaccional de stock ---

    suspend fun createOrderWithStockDeduction(
        workspaceId: String,
        memberUids: List<String>,
        customerName: String,
        customerContact: String,
        channel: OrderChannel,
        notes: String,
        requestedLines: List<Pair<Product, Long>>,
    ): Result<Unit> {
        var path = "workspaces/$workspaceId/orders"
        return try {
            val uid = requireUserId()
            val cleanCustomer = customerName.trim()
            val cleanContact = customerContact.trim()
            val cleanNotes = notes.trim()
            require(workspaceId.isNotBlank()) { "Espacio de trabajo inválido." }
            require(cleanCustomer.length in 1..100) { "Ingresa el nombre del cliente (1-100 caracteres)." }
            require(cleanContact.length <= 80) { "El contacto no puede superar 80 caracteres." }
            require(cleanNotes.length <= 400) { "Las notas no pueden superar 400 caracteres." }
            val validLines = requestedLines.filter { it.second > 0L }
            require(validLines.size in 1..30) { "Selecciona entre 1 y 30 productos para registrar el pedido." }

            val members = if (uid in memberUids) memberUids else (memberUids + uid).distinct()
            val orderDocRef = db.collection("workspaces").document(workspaceId)
                .collection("orders").document()
            path = orderDocRef.path

            db.runTransaction { transaction ->
                // 1. Todas las lecturas primero (requisito de transacciones Firestore)
                val productSnapshots = validLines.map { (product, qty) ->
                    val prodRef = db.collection("workspaces").document(workspaceId)
                        .collection("products").document(product.id)
                    val snap = transaction.get(prodRef)
                    if (!snap.exists()) {
                        throw IllegalStateException("El producto '${product.name}' ya no existe en el inventario.")
                    }
                    val currentStock = snap.getLong("stockQuantity") ?: 0L
                    if (currentStock < qty) {
                        throw IllegalStateException(
                            "Stock insuficiente para '${product.name}'. Disponible: $currentStock, solicitado: $qty."
                        )
                    }
                    val latestName = snap.getString("name") ?: product.name
                    val latestCost = snap.getDouble("unitCost") ?: product.unitCost
                    val latestPrice = snap.getDouble("salePrice") ?: product.salePrice
                    Triple(prodRef, currentStock - qty, mapOf(
                        "productId" to product.id,
                        "productName" to latestName.take(100),
                        "quantity" to qty,
                        "unitCost" to latestCost,
                        "salePrice" to latestPrice,
                    ))
                }

                // 2. Calcular totales financieros con snapshot exacto
                var totalRevenue = 0.0
                var totalCost = 0.0
                val itemPayloads = productSnapshots.map { (_, _, itemMap) ->
                    val qty = (itemMap["quantity"] as? Number)?.toLong() ?: 1L
                    val cost = (itemMap["unitCost"] as? Number)?.toDouble() ?: 0.0
                    val price = (itemMap["salePrice"] as? Number)?.toDouble() ?: 0.0
                    totalRevenue += price * qty
                    totalCost += cost * qty
                    itemMap
                }
                val netProfit = totalRevenue - totalCost

                // 3. Escrituras atómicas: descontar stock y crear pedido
                productSnapshots.forEach { (prodRef, newStock, _) ->
                    transaction.update(
                        prodRef,
                        mapOf(
                            "stockQuantity" to newStock,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }

                val orderPayload = mapOf(
                    "workspaceId" to workspaceId,
                    "memberUids" to members,
                    "createdByUid" to uid,
                    "customerName" to cleanCustomer,
                    "customerContact" to cleanContact,
                    "channel" to channel.name,
                    "status" to OrderStatus.PENDING.name,
                    "notes" to cleanNotes,
                    "items" to itemPayloads,
                    "totalRevenue" to totalRevenue,
                    "totalCost" to totalCost,
                    "netProfit" to netProfit,
                    "stockDeducted" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                transaction.set(orderDocRef, orderPayload)
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOrderStatus(
        workspaceId: String,
        order: Order,
        newStatus: OrderStatus,
    ): Result<Unit> {
        val path = "workspaces/$workspaceId/orders/${order.id}"
        return try {
            requireUserId()
            require(workspaceId.isNotBlank() && order.id.isNotBlank()) { "Pedido inválido." }
            if (order.statusEnum() == OrderStatus.CANCELLED) {
                throw IllegalStateException("Un pedido cancelado no puede cambiar de estado.")
            }
            if (order.statusEnum() == newStatus) {
                return Result.success(Unit)
            }

            val orderRef = db.collection("workspaces").document(workspaceId)
                .collection("orders").document(order.id)

            if (newStatus == OrderStatus.CANCELLED) {
                db.runTransaction { transaction ->
                    val orderSnap = transaction.get(orderRef)
                    if (!orderSnap.exists()) {
                        throw IllegalStateException("El pedido no existe.")
                    }
                    val currentStatus = orderSnap.getString("status") ?: OrderStatus.PENDING.name
                    if (currentStatus == OrderStatus.CANCELLED.name) {
                        throw IllegalStateException("El pedido ya fue cancelado.")
                    }
                    val wasDeducted = orderSnap.getBoolean("stockDeducted") ?: false

                    val productUpdates = if (wasDeducted) {
                        order.items.mapNotNull { item ->
                            if (item.productId.isBlank() || item.quantity <= 0L) return@mapNotNull null
                            val prodRef = db.collection("workspaces").document(workspaceId)
                                .collection("products").document(item.productId)
                            val prodSnap = transaction.get(prodRef)
                            if (prodSnap.exists()) {
                                val currentStock = prodSnap.getLong("stockQuantity") ?: 0L
                                prodRef to (currentStock + item.quantity)
                            } else {
                                null
                            }
                        }
                    } else {
                        emptyList()
                    }

                    productUpdates.forEach { (prodRef, restoredStock) ->
                        transaction.update(
                            prodRef,
                            mapOf(
                                "stockQuantity" to restoredStock,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }

                    transaction.update(
                        orderRef,
                        mapOf(
                            "status" to OrderStatus.CANCELLED.name,
                            "stockDeducted" to false,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }.await()
            } else {
                orderRef.update(
                    mapOf(
                        "status" to newStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Invitaciones y Equipo ---

    suspend fun inviteMemberByEmail(
        workspaceId: String,
        workspaceName: String,
        invitedEmail: String,
    ): Result<Unit> {
        var path = "workspace_invites"
        return try {
            val uid = requireUserId()
            val cleanEmail = invitedEmail.trim().lowercase(Locale.US)
            require(cleanEmail.length in 3..120 && cleanEmail.contains("@")) {
                "Ingresa un correo electrónico de Google válido."
            }
            val docRef = db.collection("workspace_invites").document()
            path = docRef.path
            val payload = mapOf(
                "workspaceId" to workspaceId,
                "workspaceName" to workspaceName.take(80),
                "ownerId" to uid,
                "invitedEmail" to cleanEmail,
                "acceptedUid" to "",
                "status" to InviteStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptInvite(inviteId: String): Result<Unit> {
        val path = "workspace_invites/$inviteId"
        return try {
            val uid = requireUserId()
            db.collection("workspace_invites").document(inviteId)
                .update(
                    mapOf(
                        "status" to InviteStatus.ACCEPTED.name,
                        "acceptedUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeInviteAndSyncMember(invite: WorkspaceInvite): Result<Unit> {
        val workspacePath = "workspaces/${invite.workspaceId}"
        return try {
            val uid = requireUserId()
            require(invite.acceptedUid.isNotBlank()) { "El operador aún no acepta la invitación." }
            val wsRef = db.collection("workspaces").document(invite.workspaceId)
            val wsSnap = wsRef.get().await()
            val workspace = wsSnap.toObject(Workspace::class.java)
                ?: throw IllegalStateException("No se encontró el espacio de trabajo.")
            require(workspace.ownerId == uid) { "Solo el propietario puede habilitar nuevos miembros." }

            val updatedMembers = (workspace.memberUids + invite.acceptedUid).distinct().take(25)

            // Actualizar workspace y marcar invitación como COMPLETED
            val batch = db.batch()
            batch.update(
                wsRef,
                mapOf(
                    "memberUids" to updatedMembers,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            val inviteRef = db.collection("workspace_invites").document(invite.id)
            batch.update(
                inviteRef,
                mapOf(
                    "status" to InviteStatus.COMPLETED.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()

            // Sincronizar memberUids en productos y pedidos existentes en lotes de 400
            val products = wsRef.collection("products")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            val orders = wsRef.collection("orders")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            val refsToSync = products.documents.map { it.reference } + orders.documents.map { it.reference }
            refsToSync.chunked(400).forEach { chunk ->
                val syncBatch = db.batch()
                chunk.forEach { ref ->
                    syncBatch.update(
                        ref,
                        mapOf(
                            "memberUids" to updatedMembers,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                syncBatch.commit().await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, workspacePath)
            Result.failure(e)
        }
    }

    suspend fun revokeInvite(inviteId: String): Result<Unit> {
        val path = "workspace_invites/$inviteId"
        return try {
            requireUserId()
            db.collection("workspace_invites").document(inviteId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
