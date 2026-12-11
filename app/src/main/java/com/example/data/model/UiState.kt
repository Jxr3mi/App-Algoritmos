package com.example.data.model

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DailyMetric(
    val dayOfMonth: Int,
    val revenue: Double,
    val profit: Double,
)

data class DashboardMetrics(
    val todayRevenue: Double = 0.0,
    val todayNetProfit: Double = 0.0,
    val todayOrdersCount: Int = 0,
    val monthRevenue: Double = 0.0,
    val monthNetProfit: Double = 0.0,
    val monthOrdersCount: Int = 0,
    val monthMarginPercent: Double = 0.0,
    val pendingOrdersCount: Int = 0,
    val lowStockProducts: List<Product> = emptyList(),
    val outOfStockCount: Int = 0,
    val dailyTrend: List<DailyMetric> = emptyList(),
    val recentOrders: List<Order> = emptyList(),
)
