package com.example.data.model;

public enum OrderChannel {
    WHATSAPP("WhatsApp"),
    SOCIAL("Redes Sociales"),
    PHONE("Llamada"),
    IN_PERSON("Presencial");

    private final String label;

    OrderChannel(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static OrderChannel fromRaw(String raw) {
        if (raw == null) {
            return WHATSAPP;
        }
        for (OrderChannel channel : values()) {
            if (channel.name().equals(raw)) {
                return channel;
            }
        }
        return WHATSAPP;
    }
}
