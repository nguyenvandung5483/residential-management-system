package com.bluemoon.modules.fee.dto;
import com.bluemoon.modules.fee.entity.*;
import java.time.*;
import java.util.*;

public record FeePeriodResponse(String id,int year,int month,String displayName,FeePeriodStatus status,
    Instant pricingLockedAt,Instant closedAt,String createdBy,Instant createdAt,Instant collectionStartedAt,
    String name,String description,String displayState,LocalDate dueDate,LocalDate expectedEndDate,
    String managementUnitPrice,String serviceUnitPrice,String managementFeeState,String serviceFeeState,
    String motorbikeUnitPrice,String carUnitPrice,String motorbikeFeeState,String carFeeState,boolean householdMonthlyBilling,
    FeePeriodType periodType,int feeItemCount,int utilityReadingCount) {
    @com.fasterxml.jackson.annotation.JsonProperty public String serviceMonth() { return java.time.YearMonth.of(year,month).toString(); }
    public static FeePeriodResponse from(FeePeriod p) { return from(p,List.of(),0); }
    public static FeePeriodResponse from(FeePeriod p,List<PeriodFeeItem> items) { return from(p,items,0); }
    public static FeePeriodResponse from(FeePeriod p,List<PeriodFeeItem> items,int utilityReadingCount) {
        var applicable=items.stream().filter(PeriodFeeItem::isApplicable).toList();
        var management=items.stream().filter(i->i.getFeeType().getCode().equals("MANAGEMENT")).findFirst().orElse(null);
        var service=items.stream().filter(i->i.getFeeType().getCode().equals("SERVICE")).findFirst().orElse(null);
        var motorbike=items.stream().filter(i->i.getFeeType().getCode().equals("PARKING_MOTORBIKE")).findFirst().orElse(null);
        var car=items.stream().filter(i->i.getFeeType().getCode().equals("PARKING_CAR")).findFirst().orElse(null);
        return new FeePeriodResponse(p.getId().toString(),p.getYear(),p.getMonth(),String.format(Locale.ROOT,"%02d/%04d",p.getMonth(),p.getYear()),p.getStatus(),p.getPricingLockedAt(),p.getClosedAt(),p.getCreatedBy().getId().toString(),p.getCreatedAt(),p.getCollectionStartedAt(),p.getName(),p.getDescription(),
            p.getStatus()==FeePeriodStatus.CLOSED ? "ENDED" : p.isCollectionPaused() ? "PAUSED" : p.getPricingLockedAt()==null ? "NOT_STARTED" : "COLLECTING",
            p.getDueDate(),p.getExpectedEndDate(),price(management),price(service),state(management),state(service),
            price(motorbike),price(car),state(motorbike),state(car),p.isHouseholdMonthlyBilling(),
            p.getPeriodType(),applicable.size(),utilityReadingCount);
    }
    private static String price(PeriodFeeItem i) { return i==null || !i.isApplicable() || i.getUnitPrice()==null?null:i.getUnitPrice().toPlainString(); }
    private static String state(PeriodFeeItem i) { return i==null?"NOT_CONFIGURED":i.isApplicable()?"APPLIES":"NOT_APPLICABLE"; }
}
