package com.bluemoon.modules.invoice.statistics;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.security.*;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.util.Map;

@Service
public class InvoiceStatisticsService {
    private final InvoiceStatisticsRepository repository;
    private final AdminWriteGuard guard;
    public InvoiceStatisticsService(InvoiceStatisticsRepository repository,AdminWriteGuard guard){this.repository=repository;this.guard=guard;}
    @Transactional(readOnly=true)
    public InvoiceStatisticsResponse summary(SessionUser actor,Long periodId) {
        guard.authorizeManagementRead(actor,"Không có quyền xem thống kê thu phí toàn chung cư");
        if(periodId!=null && periodId<=0)throw QueryUtils.invalid("feePeriodId","ID đợt thu phải lớn hơn 0");
        var today=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        var rows=repository.aggregate(periodId,today);
        if(periodId!=null && rows.isEmpty())throw new BusinessException(HttpStatus.NOT_FOUND,"FEE_PERIOD_NOT_FOUND","Không tìm thấy đợt thu",Map.of());
        BigDecimal total=BigDecimal.ZERO,paid=BigDecimal.ZERO,unpaid=BigDecimal.ZERO,overdue=BigDecimal.ZERO;
        long count=0,paidCount=0,unpaidCount=0,overdueCount=0;
        for(var row:rows) {
            var t=row.totals();total=total.add(new BigDecimal(t.totalAmount()));paid=paid.add(new BigDecimal(t.paidAmount()));
            unpaid=unpaid.add(new BigDecimal(t.unpaidAmount()));overdue=overdue.add(new BigDecimal(t.overdueAmount()));
            count+=t.invoiceCount();paidCount+=t.paidCount();unpaidCount+=t.unpaidCount();overdueCount+=t.overdueCount();
        }
        return new InvoiceStatisticsResponse(today,InvoiceStatisticsResponse.Totals.of(total,paid,unpaid,overdue,count,paidCount,unpaidCount,overdueCount),rows);
    }

    @Transactional(readOnly = true)
    public CashFlowReportResponse cashFlow(SessionUser actor, LocalDate fromDate, LocalDate toDate) {
        guard.authorizeManagementRead(actor, "Không có quyền xem dòng tiền thu phí toàn chung cư");
        ZoneId vn = ZoneId.of("Asia/Ho_Chi_Minh");
        LocalDate today = LocalDate.now(vn);
        LocalDate resolvedTo = toDate != null ? toDate : (fromDate != null && fromDate.isAfter(today) ? fromDate : today);
        LocalDate resolvedFrom = fromDate != null ? fromDate : resolvedTo.withDayOfMonth(1);
        if (resolvedFrom.isAfter(resolvedTo)) {
            throw QueryUtils.invalid("toDate", "Đến ngày phải lớn hơn hoặc bằng từ ngày");
        }
        Instant paidFrom = resolvedFrom.atStartOfDay(vn).toInstant();
        Instant paidToExclusive = resolvedTo.plusDays(1).atStartOfDay(vn).toInstant();
        return repository.cashFlow(resolvedFrom, resolvedTo, paidFrom, paidToExclusive);
    }
}
