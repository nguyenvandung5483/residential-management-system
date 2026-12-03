package com.bluemoon.modules.fee.service;
import com.bluemoon.common.QueryUtils;
import java.time.*;

public final class FeePeriodDates {
    public static final ZoneId ZONE=ZoneId.of("Asia/Ho_Chi_Minh");
    private FeePeriodDates() {}
    public static void validate(LocalDate due,LocalDate end,Instant start) {
        if(due==null || due.getYear()<1 || due.getYear()>9999) throw QueryUtils.invalid("dueDate","Hạn thanh toán bắt buộc, năm từ 1 đến 9999");
        if(end==null || end.getYear()<1 || end.getYear()>9999) throw QueryUtils.invalid("expectedEndDate","Ngày kết thúc dự kiến bắt buộc, năm từ 1 đến 9999");
        if(end.isBefore(due)) throw QueryUtils.invalid("expectedEndDate","Ngày kết thúc dự kiến không trước hạn thanh toán");
        if(start!=null && end.isBefore(start.atZone(ZONE).toLocalDate())) throw QueryUtils.invalid("expectedEndDate","Ngày kết thúc dự kiến không trước ngày bắt đầu thu thực tế");
    }
}
