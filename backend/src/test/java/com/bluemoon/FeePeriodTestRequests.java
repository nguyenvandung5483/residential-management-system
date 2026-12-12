package com.bluemoon;
import com.bluemoon.modules.fee.dto.CreateFeePeriodRequest;
import com.bluemoon.modules.fee.entity.FeePeriod;
import java.time.*;

/** Explicit dates for test fixtures only; production requests never get invented defaults. */
final class FeePeriodTestRequests {
    private FeePeriodTestRequests() {}
    static CreateFeePeriodRequest create(Integer year,Integer month) { return create(year,month,year==null||month==null?null:FeePeriod.defaultName(year,month),null); }
    static CreateFeePeriodRequest create(Integer year,Integer month,String name,String description) {
        var date=year!=null&&month!=null&&year>=1&&year<=9999&&month>=1&&month<=12?YearMonth.of(year,month):YearMonth.of(2027,1);
        return new CreateFeePeriodRequest(year,month,name,description,date.plusMonths(1).atDay(20),date.plusMonths(1).atEndOfMonth(),com.bluemoon.modules.fee.entity.FeePeriodType.MONTHLY_GENERAL,null,java.util.List.of());
    }
}
