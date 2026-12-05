package com.bluemoon.modules.receipt.dto;

public record ReceiptItemSnapshot(
        String name,
        String unit,
        String quantity,
        java.math.BigDecimal unitPrice,
        long amount) {
}
