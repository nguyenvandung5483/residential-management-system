package com.bluemoon.modules.invoice.dto;

import com.bluemoon.modules.invoice.entity.*;
import com.bluemoon.modules.utility.dto.UtilityTierBreakdown;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.List;

/** Financial values are decimal strings, avoiding loss of VND precision in browser JSON parsing. */
public record InvoiceResponse(String id,String invoiceNo,String feePeriodId,String feePeriodName,
        String apartmentId,String householdId,String responsibleUserId,String apartmentCodeSnapshot,
        String apartmentAreaSnapshot,String payerNameSnapshot,String totalAmount,InvoiceStatus status,
        LocalDate dueDate,boolean overdue,String issuedBy,Instant issuedAt,List<Item> items,String serviceMonth) {
    private static final ObjectMapper TIER_MAPPER = new ObjectMapper();
    public record Item(String id,String feeTypeId,String feeNameSnapshot,String unitSnapshot,
                       String areaSnapshot,String unitPriceSnapshot,String amount,
                       String calculationMethodSnapshot,String quantitySnapshot,List<VehicleChargeSnapshot> vehiclesSnapshot,
                       UtilityTierBreakdown tierBreakdown) {
        public static Item from(InvoiceItem x) {
            return new Item(x.getId().toString(),x.getFeeType().getId().toString(),x.getFeeNameSnapshot(),
                    x.getUnitSnapshot(),x.getAreaSnapshot().toPlainString(),x.getUnitPriceSnapshot().toPlainString(),x.getAmount().toPlainString(),
                    x.getCalculationMethodSnapshot().name(),x.getQuantitySnapshot().toPlainString(),x.getVehiclesSnapshot(),
                    parseTierBreakdown(x.getTierBreakdownJson()));
        }
    }
    private static UtilityTierBreakdown parseTierBreakdown(String json) {
        if (json == null || json.isBlank()) return null;
        try { return TIER_MAPPER.readValue(json, UtilityTierBreakdown.class); }
        catch (Exception ex) { return null; }
    }
    public static InvoiceResponse from(Invoice i,List<InvoiceItem> lines,LocalDate today) {
        var p=i.getFeePeriod();
        return new InvoiceResponse(i.getId().toString(),i.getInvoiceNo(),p.getId().toString(),p.getName(),
                i.getApartment().getId().toString(),i.getHousehold().getId().toString(),i.getResponsibleUser().getId().toString(),
                i.getApartmentCodeSnapshot(),i.getApartmentAreaSnapshot().toPlainString(),i.getPayerNameSnapshot(),
                i.getTotalAmount().toPlainString(),i.getStatus(),p.getDueDate(),
                i.getStatus()==InvoiceStatus.UNPAID && p.getDueDate()!=null && p.getDueDate().isBefore(today),
                i.getIssuedBy().getId().toString(),i.getIssuedAt(),lines.stream().map(Item::from).toList(),YearMonth.of(p.getYear(),p.getMonth()).toString());
    }
}
