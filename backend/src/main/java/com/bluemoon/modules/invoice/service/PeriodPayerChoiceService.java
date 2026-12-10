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
    @jakarta.persistence.PersistenceContext private jakarta.persistence.EntityManager em;
    @org.springframework.beans.factory.annotation.Autowired private com.bluemoon.security.AdminWriteGuard guard;
    private com.bluemoon.modules.fee.entity.FeePeriod period(Long id) {
        var p=em.find(com.bluemoon.modules.fee.entity.FeePeriod.class,id);
        if(p==null)throw new BusinessException(HttpStatus.NOT_FOUND,"FEE_PERIOD_NOT_FOUND","Không tìm thấy đợt thu",Map.of());
        return p;
    }
    public List<InvoiceResponsibility> monthly(SessionUser actor,Long periodId,Long apartmentId) {
        var p=period(periodId);
        return responsibility.monthly(actor,apartmentId,YearMonth.of(p.getYear(),p.getMonth()));
    }
    @Transactional(readOnly=true)
    public InvoiceResponsibilityService.CutoffCheck check(SessionUser actor,Long id) {
        guard.authorizeManagementRead(actor,"Không có quyền đối chiếu hộ chịu phí");
        var p=period(id);
        if(p.getPeriodType()==com.bluemoon.modules.fee.entity.FeePeriodType.UTILITY) {
            var existing=em.createQuery("select i from Invoice i where i.feePeriod.id=:pid order by i.apartmentCodeSnapshot",com.bluemoon.modules.invoice.entity.Invoice.class)
                    .setParameter("pid",id).getResultList().stream()
                    .map(i->new InvoiceResponsibilityService.PayerPreview(i.getApartmentCodeSnapshot(),i.getHousehold().getId().toString(),i.getPayerNameSnapshot())).toList();
            return new InvoiceResponsibilityService.CutoffCheck(Instant.now(),List.of(),existing);
        }
        if(!p.isHouseholdMonthlyBilling())return responsibility.check(actor);
        var issues=new ArrayList<InvoiceResponsibilityService.CutoffIssue>();
        var payers=new ArrayList<InvoiceResponsibilityService.PayerPreview>();
        for(var apartment:em.createQuery("select a from Apartment a order by a.id",com.bluemoon.modules.apartment.entity.Apartment.class).getResultList()) {
            try {
                var options=monthly(actor,id,apartment.getId());
                for(var o:options)payers.add(new InvoiceResponsibilityService.PayerPreview(apartment.getCode(),o.householdId().toString(),"Hộ #"+o.householdId()));
                if(options.size()>1)issues.add(new InvoiceResponsibilityService.CutoffIssue(apartment.getId().toString(),apartment.getCode(),"MONTHLY_COMMON_PAYER_REQUIRED","Chọn một hộ chịu phí dịch vụ/quản lý; phí xe luôn thuộc từng hộ",List.of(),options.stream().map(o->new InvoiceResponsibilityService.PayerOption(o.householdId()+":"+o.responsibleUserId(),o.householdId(),o.responsibleUserId(),o.representativeResidentId(),"Hộ #"+o.householdId()+" · "+em.find(com.bluemoon.modules.resident.entity.Resident.class,o.representativeResidentId()).getFullName())).toList()));
            } catch(BusinessException error) {
                issues.add(new InvoiceResponsibilityService.CutoffIssue(apartment.getId().toString(),apartment.getCode(),error.code(),error.getMessage(),List.of(),List.of()));
            }
        }
        return new InvoiceResponsibilityService.CutoffCheck(Instant.now(),List.copyOf(issues),List.copyOf(payers));
    }
    public Optional<InvoiceResponsibility> commonPayer(SessionUser actor,Long id,Long apartmentId) {
        var options=monthly(actor,id,apartmentId);
        if(options.size()<2)return options.stream().findFirst();
        var rows=jdbc.queryForList("SELECT household_id FROM fee_period_payer_choices WHERE fee_period_id=? AND apartment_id=?",id,apartmentId);
        if(rows.size()!=1)throw new BusinessException(HttpStatus.CONFLICT,"MONTHLY_COMMON_PAYER_REQUIRED","Cần xác nhận hộ chịu phí dịch vụ/quản lý trong tháng sử dụng",Map.of("apartmentId",apartmentId.toString()));
        long household=((Number)rows.get(0).get("household_id")).longValue();
        return Optional.of(options.stream().filter(o->o.householdId()==household).findFirst().orElseThrow(()->new BusinessException(HttpStatus.CONFLICT,"PAYER_CHOICE_CHANGED","Lịch sử cư trú đã thay đổi; hãy đối chiếu lại",Map.of())));
    }
    @Transactional(propagation=Propagation.MANDATORY)
    public void save(SessionUser actor,Long periodId,List<PayerChoice> choices) {
        if(choices==null)return;
        var p=period(periodId);
        Instant cutoff=Instant.now();var seen=new HashSet<Long>();
        for(var choice:choices) {
            if(choice==null || choice.apartmentId()==null || !seen.add(choice.apartmentId()))throw QueryUtils.invalid("payerChoices","Mỗi căn hộ chỉ được chọn một hộ chịu phí");
            var available=p.isHouseholdMonthlyBilling()?monthly(actor,periodId,choice.apartmentId()).stream().map(o->new InvoiceResponsibilityService.PayerOption(o.householdId()+":"+o.responsibleUserId(),o.householdId(),o.responsibleUserId(),o.representativeResidentId(),"Hộ #"+o.householdId())).toList():responsibility.choices(actor,choice.apartmentId(),cutoff);
            var option=available.stream().filter(o->o.key().equals(choice.optionKey())).findFirst()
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
