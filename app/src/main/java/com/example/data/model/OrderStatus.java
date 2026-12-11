package com.example.data.model;

public enum OrderStatus {
    PENDING("Pendiente"),
    PREPARING("En preparación"),
    SHIPPED("Enviado"),
    DELIVERED("Entregado"),
    CANCELLED("Cancelado");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static OrderStatus fromRaw(String raw) {
        if (raw == null) {
            return PENDING;
        }
        for (OrderStatus status : values()) {
            if (status.name().equals(raw)) {
                return status;
            }
        }
        return PENDING;
    }
}
