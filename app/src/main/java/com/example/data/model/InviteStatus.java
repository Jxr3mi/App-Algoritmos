package com.example.data.model;

public enum InviteStatus {
    PENDING,
    ACCEPTED,
    COMPLETED;

    public static InviteStatus fromRaw(String raw) {
        if (raw == null) {
            return PENDING;
        }
        for (InviteStatus status : values()) {
            if (status.name().equals(raw)) {
                return status;
            }
        }
        return PENDING;
    }
}
