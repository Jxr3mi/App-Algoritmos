package com.example

import com.example.data.model.Order
import com.example.data.model.OrderChannel
import com.example.data.model.OrderItem
import com.example.data.model.OrderStatus
import com.example.data.model.Product
import com.example.ui.viewmodel.computeDashboardMetrics
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date

class DashboardMetricsTest {

    @Test
    fun `computeDashboardMetrics calculates day and month totals excluding cancelled orders`() {
        val nowCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.DECEMBER)
            set(Calendar.DAY_OF_MONTH, 10)
            set(Calendar.HOUR_OF_DAY, 14)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayTs = Timestamp(Date(nowCal.timeInMillis))

        val earlierMonthCal = Calendar.getInstance().apply {
            timeInMillis = nowCal.timeInMillis
            set(Calendar.DAY_OF_MONTH, 3)
        }
        val earlierMonthTs = Timestamp(Date(earlierMonthCal.timeInMillis))

        val lastMonthCal = Calendar.getInstance().apply {
            timeInMillis = nowCal.timeInMillis
            add(Calendar.MONTH, -1)
        }
        val lastMonthTs = Timestamp(Date(lastMonthCal.timeInMillis))

        val products = listOf(
            Product(id = "p1", name = "A", stockQuantity = 2L, lowStockThreshold = 5L, unitCost = 10.0, salePrice = 25.0),
            Product(id = "p2", name = "B", stockQuantity = 0L, lowStockThreshold = 3L, unitCost = 5.0, salePrice = 15.0),
            Product(id = "p3", name = "C", stockQuantity = 20L, lowStockThreshold = 5L, unitCost = 8.0, salePrice = 20.0),
        )

        val orders = listOf(
            Order(
                id = "o1",
                status = OrderStatus.PENDING.name,
                channel = OrderChannel.WHATSAPP.name,
                items = listOf(OrderItem("p1", "A", 2L, 10.0, 25.0)),
                totalRevenue = 50.0,
                totalCost = 20.0,
                netProfit = 30.0,
                createdAt = todayTs,
            ),
            Order(
                id = "o2",
                status = OrderStatus.DELIVERED.name,
                channel = OrderChannel.SOCIAL.name,
                items = listOf(OrderItem("p3", "C", 1L, 8.0, 20.0)),
                totalRevenue = 20.0,
                totalCost = 8.0,
                netProfit = 12.0,
                createdAt = earlierMonthTs,
            ),
            Order(
                id = "o3",
                status = OrderStatus.CANCELLED.name,
                channel = OrderChannel.PHONE.name,
                items = listOf(OrderItem("p1", "A", 4L, 10.0, 25.0)),
                totalRevenue = 100.0,
                totalCost = 40.0,
                netProfit = 60.0,
                createdAt = todayTs,
            ),
            Order(
                id = "o4",
                status = OrderStatus.DELIVERED.name,
                channel = OrderChannel.IN_PERSON.name,
                items = listOf(OrderItem("p3", "C", 2L, 8.0, 20.0)),
                totalRevenue = 40.0,
                totalCost = 16.0,
                netProfit = 24.0,
                createdAt = lastMonthTs,
            ),
        )

        val metrics = computeDashboardMetrics(products, orders, nowCal.timeInMillis)

        assertEquals(50.0, metrics.todayRevenue, 0.001)
        assertEquals(30.0, metrics.todayNetProfit, 0.001)
        assertEquals(1, metrics.todayOrdersCount)

        assertEquals(70.0, metrics.monthRevenue, 0.001)
        assertEquals(42.0, metrics.monthNetProfit, 0.001)
        assertEquals(2, metrics.monthOrdersCount)
        assertEquals(60.0, metrics.monthMarginPercent, 0.001)

        assertEquals(2, metrics.lowStockProducts.size)
        assertEquals(1, metrics.outOfStockCount)
        assertTrue(products[0].hasLowStock())
        assertTrue(products[1].hasNoStock())
        assertFalse(products[2].needsAttention())
    }
}
