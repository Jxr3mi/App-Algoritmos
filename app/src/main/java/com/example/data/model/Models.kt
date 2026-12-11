package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class OrderChannel(val label: String) {
    WHATSAPP("WhatsApp"),
    SOCIAL("Redes Sociales"),
    PHONE("Llamada"),
    IN_PERSON("Presencial"),
}

enum class OrderStatus(val label: String) {
    PENDING("Pendiente"),
    PREPARING("En preparación"),
    SHIPPED("Enviado"),
    DELIVERED("Entregado"),
    CANCELLED("Cancelado"),
}

enum class InviteStatus {
    PENDING,
    ACCEPTED,
    COMPLETED,
}

fun safeOrderChannel(raw: String): OrderChannel =
    enumValues<OrderChannel>().firstOrNull { it.name == raw } ?: OrderChannel.WHATSAPP

fun safeOrderStatus(raw: String): OrderStatus =
    enumValues<OrderStatus>().firstOrNull { it.name == raw } ?: OrderStatus.PENDING

fun safeInviteStatus(raw: String): InviteStatus =
    enumValues<InviteStatus>().firstOrNull { it.name == raw } ?: InviteStatus.PENDING

@Keep
@IgnoreExtraProperties
data class Workspace(
    @DocumentId val id: String = "",
    val name: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val description: String = "",
    val category: String = "",
    val unitCost: Double = 0.0,
    val salePrice: Double = 0.0,
    val stockQuantity: Long = 0L,
    val lowStockThreshold: Long = 5L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun hasLowStock(): Boolean = stockQuantity in 1L..lowStockThreshold
    fun hasNoStock(): Boolean = stockQuantity <= 0L
    fun needsAttention(): Boolean = stockQuantity <= lowStockThreshold
    fun unitProfit(): Double = salePrice - unitCost
    fun marginPercent(): Double = if (salePrice > 0.0) ((salePrice - unitCost) / salePrice) * 100.0 else 0.0
}

@Keep
@IgnoreExtraProperties
data class OrderItem(
    val productId: String = "",
    val productName: String = "",
    val quantity: Long = 1L,
    val unitCost: Double = 0.0,
    val salePrice: Double = 0.0,
) {
    fun lineRevenue(): Double = salePrice * quantity
    fun lineCost(): Double = unitCost * quantity
    fun lineProfit(): Double = (salePrice - unitCost) * quantity
}

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val memberUids: List<String> = emptyList(),
    val createdByUid: String = "",
    val customerName: String = "",
    val customerContact: String = "",
    val channel: String = OrderChannel.WHATSAPP.name,
    val status: String = OrderStatus.PENDING.name,
    val notes: String = "",
    val items: List<OrderItem> = emptyList(),
    val totalRevenue: Double = 0.0,
    val totalCost: Double = 0.0,
    val netProfit: Double = 0.0,
    val stockDeducted: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun channelEnum(): OrderChannel = safeOrderChannel(channel)
    fun statusEnum(): OrderStatus = safeOrderStatus(status)
}

@Keep
@IgnoreExtraProperties
data class WorkspaceInvite(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val workspaceName: String = "",
    val ownerId: String = "",
    val invitedEmail: String = "",
    val acceptedUid: String = "",
    val status: String = InviteStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun statusEnum(): InviteStatus = safeInviteStatus(status)
}
