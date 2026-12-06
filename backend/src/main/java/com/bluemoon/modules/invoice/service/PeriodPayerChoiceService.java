package com.bluemoon.modules.invoice.service;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.fee.dto.StartFeePeriodRequest.PayerChoice;
import com.bluemoon.modules.invoice.dto.InvoiceResponsibility;
import com.bluemoon.modules.resident.service.ResidentValidator;
import com.bluemoon.security.SessionUser;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.*;
import java.util.*;

@Service
public class PeriodPayerChoiceService {
    private final JdbcTemplate jdbc;
    private final InvoiceResponsibilityService responsibility;
    public PeriodPayerChoiceService(JdbcTemplate jdbc,InvoiceResponsibilityService responsibility) {
        this.jdbc=jdbc;this.responsibility=responsibility;
    }
    @Transactional(propagation=Propagation.MANDATORY)
    public void save(SessionUser actor,Long periodId,List<PayerChoice> choices) {
        if(choices==null)return;
        Instant cutoff=Instant.now();var seen=new HashSet<Long>();
        for(var choice:choices) {
            if(choice==null || choice.apartmentId()==null || !seen.add(choice.apartmentId()))throw QueryUtils.invalid("payerChoices","Mỗi căn hộ chỉ được chọn một hộ chịu phí");
            var option=responsibility.choices(actor,choice.apartmentId(),cutoff).stream().filter(o->o.key().equals(choice.optionKey())).findFirst()
                    .orElseThrow(()->QueryUtils.invalid("payerChoices","Lựa chọn hộ chịu phí đã thay đổi. Hãy kiểm tra lại."));
            jdbc.update("INSERT INTO fee_period_payer_choices(fee_period_id,apartment_id,option_key,household_id,responsible_user_id,representative_resident_id,cutoff_date,confirmed_by) VALUES(?,?,?,?,?,?,?,?)",
                    periodId,choice.apartmentId(),option.key(),option.householdId(),option.userId(),option.residentId(),cutoff.atZone(ResidentValidator.VIETNAM_ZONE).toLocalDate(),actor.id());
        }
    }
    @Transactional(readOnly=true)
    public Optional<InvoiceResponsibility> resolve(SessionUser actor,Long periodId,Long apartmentId,Instant cutoff) {
        var rows=jdbc.queryForList("SELECT * FROM fee_period_payer_choices WHERE fee_period_id=? AND apartment_id=?",periodId,apartmentId);
        if(rows.isEmpty())return responsibility.resolve(actor,apartmentId,cutoff);
        var row=rows.get(0);
        if(!((java.sql.Date)row.get("cutoff_date")).toLocalDate().equals(cutoff.atZone(ResidentValidator.VIETNAM_ZONE).toLocalDate()))
            throw new BusinessException(HttpStatus.CONFLICT,"PAYER_CHOICE_EXPIRED","Ngày chốt đã thay đổi. Hãy chọn lại hộ chịu phí.",Map.of());
        if("VACANT".equals(row.get("option_key")))return Optional.empty();
        return Optional.of(new InvoiceResponsibility(apartmentId,((Number)row.get("household_id")).longValue(),
                ((Number)row.get("responsible_user_id")).longValue(),((Number)row.get("representative_resident_id")).longValue(),cutoff));
    }
}
