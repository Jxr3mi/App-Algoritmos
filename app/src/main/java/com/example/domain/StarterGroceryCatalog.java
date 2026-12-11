package com.example.domain;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class StarterGroceryCatalog {

    public static final class GrocerySeedItem {
        private final String name;
        private final String category;
        private final String description;
        private final double unitCost;
        private final double salePrice;
        private final long stockQuantity;
        private final long lowStockThreshold;

        public GrocerySeedItem(
                String name,
                String category,
                String description,
                double unitCost,
                double salePrice,
                long stockQuantity,
                long lowStockThreshold
        ) {
            this.name = name;
            this.category = category;
            this.description = description;
            this.unitCost = unitCost;
            this.salePrice = salePrice;
            this.stockQuantity = stockQuantity;
            this.lowStockThreshold = lowStockThreshold;
        }

        public String getName() {
            return name;
        }

        public String getCategory() {
            return category;
        }

        public String getDescription() {
            return description;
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

    private static final List<GrocerySeedItem> ITEMS = Collections.unmodifiableList(Arrays.asList(
            new GrocerySeedItem("Leche Entera 1L", "Lácteos", "Leche fresca pasteurizada caja 1 litro", 0.95, 1.50, 24L, 6L),
            new GrocerySeedItem("Arroz Extra 1 kg", "Granos y Cereales", "Arroz blanco grano largo bolsa 1 kg", 1.10, 1.75, 30L, 8L),
            new GrocerySeedItem("Azúcar Blanca 1 kg", "Endulzantes", "Azúcar refinada bolsa 1 kg", 0.90, 1.45, 25L, 6L),
            new GrocerySeedItem("Gaseosa 1.5L", "Bebidas", "Bebida gaseosa sabor cola botella 1.5L", 1.20, 2.00, 18L, 5L),
            new GrocerySeedItem("Piqueo Surtido", "Snacks", "Botana salada mixta para compartir", 0.75, 1.35, 20L, 5L),
            new GrocerySeedItem("Agua Mineral 600ml", "Bebidas", "Agua purificada sin gas botella personal", 0.30, 0.75, 40L, 10L),
            new GrocerySeedItem("Harina de Trigo 1 kg", "Harinas", "Harina multiuso para cocina y repostería (arina)", 0.85, 1.40, 22L, 6L),
            new GrocerySeedItem("Mermelada de Fresa 300g", "Desayunos", "Mermelada tradicional frasco de vidrio", 1.35, 2.25, 14L, 4L),
            new GrocerySeedItem("Mantequilla con Sal 200g", "Lácteos", "Mantequilla cremosa barra 200g", 1.40, 2.30, 15L, 4L),
            new GrocerySeedItem("Aceite Vegetal 1L", "Despensa", "Aceite comestible vegetal botella 1 litro", 1.85, 2.85, 16L, 5L),
            new GrocerySeedItem("Fideos Spaghetti 500g", "Pastas", "Pasta seca de trigo paquete 500g", 0.65, 1.15, 28L, 6L),
            new GrocerySeedItem("Atún en Lata 170g", "Enlatados", "Lomitos de atún en aceite vegetal", 1.05, 1.75, 20L, 5L),
            new GrocerySeedItem("Café Instantáneo 100g", "Desayunos", "Café soluble clásico frasco 100g", 2.10, 3.50, 12L, 4L),
            new GrocerySeedItem("Huevos Cubeta x12", "Frescos", "Docena de huevos frescos seleccionados", 1.90, 2.95, 10L, 3L),
            new GrocerySeedItem("Sal de Mesa 1 kg", "Despensa", "Sal yodada fina bolsa 1 kg", 0.40, 0.80, 24L, 5L),
            new GrocerySeedItem("Galletas Saladas Pack", "Snacks", "Paquete familiar de galletas crocantes", 0.60, 1.10, 4L, 5L)
    ));

    private StarterGroceryCatalog() {
    }

    public static List<GrocerySeedItem> getItems() {
        return ITEMS;
    }
}
