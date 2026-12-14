package com.bluemoon.modules.vehicle.entity;

import java.util.Locale;

public final class LicensePlate {
    private LicensePlate() {}
    public static String normalize(String value) {
        if (value == null) throw new IllegalArgumentException("License plate is required");
        String normalized = value.replaceAll("[\\s.\\-]", "").toUpperCase(Locale.ROOT);
        if (!normalized.matches("[A-Z0-9]{1,20}"))
            throw new IllegalArgumentException("License plate must contain 1-20 letters and digits");
        return normalized;
    }
}
