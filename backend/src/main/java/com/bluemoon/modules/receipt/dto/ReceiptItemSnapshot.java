package com.bluemoon.modules.receipt.dto;

public record ReceiptItemSnapshot(
        String name,
        String unit,
        String quantity,
        java.math.BigDecimal unitPrice,
        long amount) {
    public ReceiptItemSnapshot(String name, String unit, String quantity, long unitPrice, long amount) {
        this(name, unit, quantity, java.math.BigDecimal.valueOf(unitPrice), amount);
    }
}
