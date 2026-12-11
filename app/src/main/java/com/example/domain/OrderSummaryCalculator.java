package com.example.domain;

import com.example.data.model.Product;
import com.example.data.repository.OpsRepository.OrderLineRequest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class OrderSummaryCalculator {

    public static final class OrderPreviewTotals {
        private final double totalRevenue;
        private final double totalCost;
        private final double netProfit;
        private final long totalUnits;
        private final int lineCount;

        public OrderPreviewTotals(
                double totalRevenue,
                double totalCost,
                double netProfit,
                long totalUnits,
                int lineCount
        ) {
            this.totalRevenue = totalRevenue;
            this.totalCost = totalCost;
            this.netProfit = netProfit;
            this.totalUnits = totalUnits;
            this.lineCount = lineCount;
        }

        public double getTotalRevenue() {
            return totalRevenue;
        }

        public double getTotalCost() {
            return totalCost;
        }

        public double getNetProfit() {
            return netProfit;
        }

        public long getTotalUnits() {
            return totalUnits;
        }

        public int getLineCount() {
            return lineCount;
        }
    }

    private OrderSummaryCalculator() {
    }

    public static List<Product> filterAvailableProducts(List<Product> products, String searchQuery) {
        if (products == null || products.isEmpty()) {
            return Collections.emptyList();
        }
        String query = searchQuery != null ? searchQuery.trim().toLowerCase(Locale.getDefault()) : "";
        List<Product> result = new ArrayList<>();
        for (Product product : products) {
            if (product.getStockQuantity() <= 0L) {
                continue;
            }
            if (query.isEmpty()
                    || product.getName().toLowerCase(Locale.getDefault()).contains(query)
                    || product.getCategory().toLowerCase(Locale.getDefault()).contains(query)
                    || product.getDescription().toLowerCase(Locale.getDefault()).contains(query)) {
                result.add(product);
            }
        }
        return result;
    }

    public static boolean hasAnyProductWithStock(List<Product> products) {
        if (products == null) {
            return false;
        }
        for (Product product : products) {
            if (product.getStockQuantity() > 0L) {
                return true;
            }
        }
        return false;
    }

    public static List<OrderLineRequest> buildSelectedLines(
            List<Product> products,
            Map<String, Long> quantities
    ) {
        if (products == null || quantities == null || quantities.isEmpty()) {
            return Collections.emptyList();
        }
        List<OrderLineRequest> selected = new ArrayList<>();
        for (Product product : products) {
            Long qtyObj = quantities.get(product.getId());
            long qty = qtyObj != null ? qtyObj : 0L;
            if (qty > 0L) {
                selected.add(new OrderLineRequest(product, qty));
            }
        }
        return selected;
    }

    public static OrderPreviewTotals calculateOrderTotals(List<OrderLineRequest> lines) {
        if (lines == null || lines.isEmpty()) {
            return new OrderPreviewTotals(0.0, 0.0, 0.0, 0L, 0);
        }
        double totalRevenue = 0.0;
        double totalCost = 0.0;
        long totalUnits = 0L;

        for (OrderLineRequest line : lines) {
            Product product = line.getProduct();
            long quantity = line.getQuantity();
            if (product != null && quantity > 0L) {
                totalRevenue += product.getSalePrice() * quantity;
                totalCost += product.getUnitCost() * quantity;
                totalUnits += quantity;
            }
        }

        double netProfit = totalRevenue - totalCost;
        return new OrderPreviewTotals(totalRevenue, totalCost, netProfit, totalUnits, lines.size());
    }

    public static boolean canIncrement(Product product, long currentQuantity) {
        return product != null && currentQuantity < product.getStockQuantity();
    }

    public static boolean canDecrement(long currentQuantity) {
        return currentQuantity > 0L;
    }

    public static String validateOrderForm(String customerName, List<OrderLineRequest> selectedLines) {
        String cleanName = customerName != null ? customerName.trim() : "";
        if (cleanName.isEmpty()) {
            return "Ingresa el nombre del cliente.";
        }
        if (selectedLines == null || selectedLines.isEmpty()) {
            return "Selecciona al menos un producto del inventario.";
        }
        if (selectedLines.size() > 30) {
            return "Máximo 30 líneas de producto por pedido.";
        }
        return null;
    }
}
