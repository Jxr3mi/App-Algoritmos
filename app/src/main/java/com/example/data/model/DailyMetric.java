package com.example.data.model;

public class DailyMetric {
    private final int dayOfMonth;
    private final double revenue;
    private final double profit;

    public DailyMetric(int dayOfMonth, double revenue, double profit) {
        this.dayOfMonth = dayOfMonth;
        this.revenue = revenue;
        this.profit = profit;
    }

    public int getDayOfMonth() {
        return dayOfMonth;
    }

    public double getRevenue() {
        return revenue;
    }

    public double getProfit() {
        return profit;
    }
}
