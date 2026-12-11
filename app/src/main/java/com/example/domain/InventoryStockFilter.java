package com.example.domain;

public enum InventoryStockFilter {
    ALL("Todos"),
    LOW_STOCK("Stock bajo"),
    OUT_OF_STOCK("Agotados");

    private final String label;

    InventoryStockFilter(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
