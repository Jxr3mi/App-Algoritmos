package com.example.data.model;

import java.util.Collections;
import java.util.List;

public class DashboardMetrics {
    private final double todayRevenue;
    private final double todayNetProfit;
    private final int todayOrdersCount;
    private final double monthRevenue;
    private final double monthNetProfit;
    private final int monthOrdersCount;
    private final double monthMarginPercent;
    private final int pendingOrdersCount;
    private final List<Product> lowStockProducts;
    private final int outOfStockCount;
    private final List<DailyMetric> dailyTrend;
    private final List<Order> recentOrders;

    public DashboardMetrics() {
        this(
                0.0,
                0.0,
                0,
                0.0,
                0.0,
                0,
                0.0,
                0,
                Collections.emptyList(),
                0,
                Collections.emptyList(),
                Collections.emptyList()
        );
    }

    public DashboardMetrics(
            double todayRevenue,
            double todayNetProfit,
            int todayOrdersCount,
            double monthRevenue,
            double monthNetProfit,
            int monthOrdersCount,
            double monthMarginPercent,
            int pendingOrdersCount,
            List<Product> lowStockProducts,
            int outOfStockCount,
            List<DailyMetric> dailyTrend,
            List<Order> recentOrders
    ) {
        this.todayRevenue = todayRevenue;
        this.todayNetProfit = todayNetProfit;
        this.todayOrdersCount = todayOrdersCount;
        this.monthRevenue = monthRevenue;
        this.monthNetProfit = monthNetProfit;
        this.monthOrdersCount = monthOrdersCount;
        this.monthMarginPercent = monthMarginPercent;
        this.pendingOrdersCount = pendingOrdersCount;
        this.lowStockProducts = lowStockProducts != null ? lowStockProducts : Collections.emptyList();
        this.outOfStockCount = outOfStockCount;
        this.dailyTrend = dailyTrend != null ? dailyTrend : Collections.emptyList();
        this.recentOrders = recentOrders != null ? recentOrders : Collections.emptyList();
    }

    public double getTodayRevenue() {
        return todayRevenue;
    }

    public double getTodayNetProfit() {
        return todayNetProfit;
    }

    public int getTodayOrdersCount() {
        return todayOrdersCount;
    }

    public double getMonthRevenue() {
        return monthRevenue;
    }

    public double getMonthNetProfit() {
        return monthNetProfit;
    }

    public int getMonthOrdersCount() {
        return monthOrdersCount;
    }

    public double getMonthMarginPercent() {
        return monthMarginPercent;
    }

    public int getPendingOrdersCount() {
        return pendingOrdersCount;
    }

    public List<Product> getLowStockProducts() {
        return lowStockProducts;
    }

    public int getOutOfStockCount() {
        return outOfStockCount;
    }

    public List<DailyMetric> getDailyTrend() {
        return dailyTrend;
    }

    public List<Order> getRecentOrders() {
        return recentOrders;
    }
}
