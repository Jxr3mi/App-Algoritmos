package com.example.domain;

import com.example.data.model.Product;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

public final class InventoryLogic {

    public static final class ProductProfitPreview {
        private final double unitProfit;
        private final double marginPercent;

        public ProductProfitPreview(double unitProfit, double marginPercent) {
            this.unitProfit = unitProfit;
            this.marginPercent = marginPercent;
        }

        public double getUnitProfit() {
            return unitProfit;
        }

        public double getMarginPercent() {
            return marginPercent;
        }
    }

    public static final class ParsedProductInput {
        private final String errorMessage;
        private final String name;
        private final String description;
        private final String category;
        private final double unitCost;
        private final double salePrice;
        private final long stockQuantity;
        private final long lowStockThreshold;

        private ParsedProductInput(
                String errorMessage,
                String name,
                String description,
                String category,
                double unitCost,
                double salePrice,
                long stockQuantity,
                long lowStockThreshold
        ) {
            this.errorMessage = errorMessage;
            this.name = name;
            this.description = description;
            this.category = category;
            this.unitCost = unitCost;
            this.salePrice = salePrice;
            this.stockQuantity = stockQuantity;
            this.lowStockThreshold = lowStockThreshold;
        }

        public static ParsedProductInput error(String message) {
            return new ParsedProductInput(message, "", "", "", 0.0, 0.0, 0L, 0L);
        }

        public static ParsedProductInput valid(
                String name,
                String description,
                String category,
                double unitCost,
                double salePrice,
                long stockQuantity,
                long lowStockThreshold
        ) {
            return new ParsedProductInput(
                    null,
                    name,
                    description,
                    category,
                    unitCost,
                    salePrice,
                    stockQuantity,
                    lowStockThreshold
            );
        }

        public boolean isValid() {
            return errorMessage == null;
        }

        public String getErrorMessage() {
            return errorMessage;
        }

        public String getName() {
            return name;
        }

        public String getDescription() {
            return description;
        }

        public String getCategory() {
            return category;
        }

        public double getUnitCost() {
            return unitCost;
        }

        public double getSalePrice() {
            return salePrice;
        }

        public long getStockQuantity() {
            return stockQuantity;
        }

        public long getLowStockThreshold() {
            return lowStockThreshold;
        }
    }

    private InventoryLogic() {
    }

    public static List<String> extractCategories(List<Product> products) {
        List<String> categories = new ArrayList<>();
        categories.add("Todas");
        if (products == null || products.isEmpty()) {
            return categories;
        }
        Set<String> sortedUnique = new TreeSet<>();
        for (Product product : products) {
            String cat = product.getCategory().trim();
            if (!cat.isEmpty()) {
                sortedUnique.add(cat);
            }
        }
        categories.addAll(sortedUnique);
        return categories;
    }

    public static int countAttentionProducts(List<Product> products) {
        if (products == null || products.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (Product product : products) {
            if (product.needsAttention()) {
                count++;
            }
        }
        return count;
    }

    public static List<Product> filterProducts(
            List<Product> products,
            String searchQuery,
            InventoryStockFilter stockFilter,
            String selectedCategory
    ) {
        if (products == null || products.isEmpty()) {
            return Collections.emptyList();
        }
        String query = searchQuery != null ? searchQuery.trim().toLowerCase(Locale.getDefault()) : "";
        InventoryStockFilter safeFilter = stockFilter != null ? stockFilter : InventoryStockFilter.ALL;
        String safeCategory = selectedCategory != null ? selectedCategory : "Todas";

        List<Product> result = new ArrayList<>();
        for (Product product : products) {
            boolean matchesQuery = query.isEmpty()
                    || product.getName().toLowerCase(Locale.getDefault()).contains(query)
                    || product.getCategory().toLowerCase(Locale.getDefault()).contains(query)
                    || product.getDescription().toLowerCase(Locale.getDefault()).contains(query);

            boolean matchesCategory = "Todas".equals(safeCategory)
                    || product.getCategory().equalsIgnoreCase(safeCategory);

            boolean matchesStock;
            switch (safeFilter) {
                case LOW_STOCK:
                    matchesStock = product.needsAttention();
                    break;
                case OUT_OF_STOCK:
                    matchesStock = product.hasNoStock();
                    break;
                case ALL:
                default:
                    matchesStock = true;
                    break;
            }

            if (matchesQuery && matchesCategory && matchesStock) {
                result.add(product);
            }
        }
        return result;
    }

    public static ProductProfitPreview previewProfit(String unitCostText, String salePriceText) {
        double cost = parseDoubleOrZero(unitCostText);
        double price = parseDoubleOrZero(salePriceText);
        double profit = price - cost;
        double margin = price > 0.0 ? (profit / price) * 100.0 : 0.0;
        return new ProductProfitPreview(profit, margin);
    }

    public static ParsedProductInput validateProductForm(
            String name,
            String description,
            String category,
            String unitCostText,
            String salePriceText,
            String stockText,
            String thresholdText
    ) {
        String cleanName = name != null ? name.trim() : "";
        String cleanDesc = description != null ? description.trim() : "";
        String cleanCat = category != null ? category.trim() : "";

        if (cleanName.isEmpty()) {
            return ParsedProductInput.error("Ingresa el nombre del producto.");
        }
        if (cleanCat.isEmpty()) {
            return ParsedProductInput.error("Ingresa la categoría del producto.");
        }

        Double cost = parseDoubleOrNull(unitCostText);
        if (cost == null || cost < 0.0) {
            return ParsedProductInput.error("Ingresa un costo válido (>= 0).");
        }

        Double price = parseDoubleOrNull(salePriceText);
        if (price == null || price < 0.0) {
            return ParsedProductInput.error("Ingresa un precio válido (>= 0).");
        }

        Long stock = parseLongOrNull(stockText);
        if (stock == null || stock < 0L) {
            return ParsedProductInput.error("Ingresa una cantidad en stock válida.");
        }

        Long threshold = parseLongOrNull(thresholdText);
        if (threshold == null || threshold < 0L) {
            return ParsedProductInput.error("Ingresa un umbral de alerta válido.");
        }

        return ParsedProductInput.valid(cleanName, cleanDesc, cleanCat, cost, price, stock, threshold);
    }

    private static double parseDoubleOrZero(String text) {
        Double parsed = parseDoubleOrNull(text);
        return parsed != null ? parsed : 0.0;
    }

    private static Double parseDoubleOrNull(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        try {
            return Double.parseDouble(text.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Long parseLongOrNull(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
