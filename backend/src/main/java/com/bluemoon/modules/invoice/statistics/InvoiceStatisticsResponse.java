package com.bluemoon.modules.invoice.statistics;

import java.math.*;
import java.time.LocalDate;
import java.util.List;

public record InvoiceStatisticsResponse(LocalDate asOfDate,Totals totals,List<Period> periods) {
    public record Totals(String totalAmount,String paidAmount,String unpaidAmount,String overdueAmount,
                         long invoiceCount,long paidCount,long unpaidCount,long overdueCount,String collectionRate) {
        public static Totals of(BigDecimal total,BigDecimal paid,BigDecimal unpaid,BigDecimal overdue,
                long count,long paidCount,long unpaidCount,long overdueCount) {
            String rate=total.signum()==0?"0.00":paid.multiply(BigDecimal.valueOf(100)).divide(total,2,RoundingMode.HALF_UP).toPlainString();
            return new Totals(total.toPlainString(),paid.toPlainString(),unpaid.toPlainString(),overdue.toPlainString(),count,paidCount,unpaidCount,overdueCount,rate);
        }
    }
    public record Period(String feePeriodId,String name,int year,int month,LocalDate dueDate,Totals totals) {}
}
