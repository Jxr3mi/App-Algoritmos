package com.example.domain;

import com.example.data.model.Order;
import com.example.data.model.OrderItem;
import com.example.data.model.OrderStatus;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class OrdersLogic {

    private OrdersLogic() {
    }

    public static List<Order> filterOrders(
            List<Order> orders,
            String searchQuery,
            OrderStatus statusFilter
    ) {
        if (orders == null || orders.isEmpty()) {
            return Collections.emptyList();
        }
        String query = searchQuery != null ? searchQuery.trim().toLowerCase(Locale.getDefault()) : "";
        List<Order> result = new ArrayList<>();

        for (Order order : orders) {
            if (statusFilter != null && order.statusEnum() != statusFilter) {
                continue;
            }
            if (query.isEmpty() || matchesOrderQuery(order, query)) {
                result.add(order);
            }
        }
        return result;
    }

    private static boolean matchesOrderQuery(Order order, String query) {
        if (order.getCustomerName().toLowerCase(Locale.getDefault()).contains(query)) {
            return true;
        }
        if (order.getCustomerContact().toLowerCase(Locale.getDefault()).contains(query)) {
            return true;
        }
        if (order.channelEnum().getLabel().toLowerCase(Locale.getDefault()).contains(query)) {
            return true;
        }
        for (OrderItem item : order.getItems()) {
            if (item.getProductName().toLowerCase(Locale.getDefault()).contains(query)) {
                return true;
            }
        }
        return false;
    }
}
