package com.example.domain;

public enum AppMenuOption {
    DASHBOARD("Resumen", "Resumen Ejecutivo"),
    ORDERS("Pedidos", "Gestión de Pedidos"),
    INVENTORY("Inventario", "Control de Inventario"),
    TEAM("Equipo", "Equipo y Cuenta");

    private final String label;
    private final String screenTitle;

    AppMenuOption(String label, String screenTitle) {
        this.label = label;
        this.screenTitle = screenTitle;
    }

    public String getLabel() {
        return label;
    }

    public String getScreenTitle() {
        return screenTitle;
    }

    public boolean showsNewOrderButton() {
        return this == DASHBOARD || this == ORDERS;
    }

    public boolean isSecondaryScreen() {
        return this != DASHBOARD;
    }

    public String getTestTag() {
        return "nav_tab_" + name().toLowerCase();
    }
}
