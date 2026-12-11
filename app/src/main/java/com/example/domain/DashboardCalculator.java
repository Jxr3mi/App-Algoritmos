package com.example.domain;

import com.example.data.model.DailyMetric;
import com.example.data.model.DashboardMetrics;
import com.example.data.model.Order;
import com.example.data.model.OrderStatus;
import com.example.data.model.Product;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;

public final class DashboardCalculator {

    private DashboardCalculator() {
    }

    public static DashboardMetrics compute(List<Product> products, List<Order> orders) {
        return compute(products, orders, System.currentTimeMillis());
    }

    public static DashboardMetrics compute(List<Product> products, List<Order> orders, long nowMillis) {
        List<Product> safeProducts = products != null ? products : Collections.emptyList();
        List<Order> safeOrders = orders != null ? orders : Collections.emptyList();

        Calendar nowCal = Calendar.getInstance();
        nowCal.setTimeInMillis(nowMillis);
        int currentYear = nowCal.get(Calendar.YEAR);
        int currentMonth = nowCal.get(Calendar.MONTH);
        int currentDay = nowCal.get(Calendar.DAY_OF_MONTH);
        int daysInMonth = nowCal.getActualMaximum(Calendar.DAY_OF_MONTH);

        double todayRevenue = 0.0;
        double todayProfit = 0.0;
        int todayCount = 0;
        double monthRevenue = 0.0;
        double monthProfit = 0.0;
        int monthCount = 0;
        int pendingCount = 0;

        double[] dailyRevMap = new double[daysInMonth + 1];
        double[] dailyProfMap = new double[daysInMonth + 1];

        Calendar orderCal = Calendar.getInstance();
        for (Order order : safeOrders) {
            OrderStatus status = order.statusEnum();
            if (status == OrderStatus.PENDING || status == OrderStatus.PREPARING) {
                pendingCount++;
            }
            if (status == OrderStatus.CANCELLED) {
                continue;
            }

            Date orderDate = order.getCreatedAt() != null ? order.getCreatedAt().toDate() : new Date(nowMillis);
            orderCal.setTime(orderDate);
            int y = orderCal.get(Calendar.YEAR);
            int m = orderCal.get(Calendar.MONTH);
            int d = orderCal.get(Calendar.DAY_OF_MONTH);

            if (y == currentYear && m == currentMonth) {
                monthRevenue += order.getTotalRevenue();
                monthProfit += order.getNetProfit();
                monthCount++;
                if (d >= 1 && d <= daysInMonth) {
                    dailyRevMap[d] += order.getTotalRevenue();
                    dailyProfMap[d] += order.getNetProfit();
                }
                if (d == currentDay) {
                    todayRevenue += order.getTotalRevenue();
                    todayProfit += order.getNetProfit();
                    todayCount++;
                }
            }
        }

        double monthMargin = monthRevenue > 0.0 ? (monthProfit / monthRevenue) * 100.0 : 0.0;

        List<Product> attentionProducts = new ArrayList<>();
        int outOfStockCount = 0;
        for (Product product : safeProducts) {
            if (product.hasNoStock()) {
                outOfStockCount++;
            }
            if (product.needsAttention()) {
                attentionProducts.add(product);
            }
        }
        attentionProducts.sort(Comparator.comparingLong(Product::getStockQuantity));

        List<DailyMetric> trend = new ArrayList<>();
        for (int day = 1; day <= currentDay; day++) {
            trend.add(new DailyMetric(day, dailyRevMap[day], dailyProfMap[day]));
        }

        List<Order> recentOrders = safeOrders.size() > 5
                ? new ArrayList<>(safeOrders.subList(0, 5))
                : new ArrayList<>(safeOrders);

        return new DashboardMetrics(
                todayRevenue,
                todayProfit,
                todayCount,
                monthRevenue,
                monthProfit,
                monthCount,
                monthMargin,
                pendingCount,
                attentionProducts,
                outOfStockCount,
                trend,
                recentOrders
        );
    }
}
