package com.bluemoon.modules.utility.entity;

public enum UtilityType {
    ELECTRICITY("ELECTRICITY", "VND/kWh", "Tiền điện sinh hoạt"),
    WATER("WATER", "VND/m3", "Tiền nước sạch sinh hoạt");

    private final String feeCode;
    private final String unit;
    private final String displayName;

    UtilityType(String feeCode, String unit, String displayName) {
        this.feeCode = feeCode;
        this.unit = unit;
        this.displayName = displayName;
    }

    public String feeCode() {
        return feeCode;
    }

    public String unit() {
        return unit;
    }

    public String displayName() {
        return displayName;
    }
}
