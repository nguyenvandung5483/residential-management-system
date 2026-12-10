package com.bluemoon.modules.invoice.service;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.apartment.repository.ApartmentRepository;
import com.bluemoon.modules.fee.entity.FeePeriod;
import com.bluemoon.modules.fee.entity.CalculationMethod;
import com.bluemoon.modules.fee.entity.PeriodFeeItem;
import com.bluemoon.modules.fee.repository.FeePeriodRepository;
import com.bluemoon.modules.fee.repository.PeriodFeeItemRepository;
import com.bluemoon.modules.invoice.dto.*;
import com.bluemoon.modules.resident.entity.Resident;
import com.bluemoon.modules.resident.repository.ResidentRepository;
import com.bluemoon.security.AdminWriteGuard;
import com.bluemoon.security.SessionUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import java.math.*;
import java.time.Instant;
import java.util.*;

@Service
public class InvoiceCalculationService {
    public static final String AREA_UNIT = PeriodFeeItem.UNIT;
    private static final int MONEY_SCALE = 0;
    private final FeePeriodRepository periods;
    private final PeriodFeeItemRepository prices;
    private final ApartmentRepository apartments;
    private final ResidentRepository residents;
    private final PeriodPayerChoiceService responsibility;
    private final AdminWriteGuard guard;
    private final com.bluemoon.modules.vehicle.repository.ParkingRegistrationRepository parking;
    @jakarta.persistence.PersistenceContext private jakarta.persistence.EntityManager entities;
    private final com.bluemoon.modules.household.repository.HouseholdRepository households;

    public InvoiceCalculationService(FeePeriodRepository periods, PeriodFeeItemRepository prices,
            ApartmentRepository apartments, ResidentRepository residents,
            PeriodPayerChoiceService responsibility, AdminWriteGuard guard,
            com.bluemoon.modules.vehicle.repository.ParkingRegistrationRepository parking,
            com.bluemoon.modules.household.repository.HouseholdRepository households) {
        this.periods=periods;this.prices=prices;this.apartments=apartments;this.residents=residents;
        this.responsibility=responsibility;this.guard=guard;
        this.parking=parking;
        this.households=households;
    }

    /** Pure calculation/snapshot preparation. This method never saves invoices or invoice items. */
    @Transactional(readOnly=true)
    public InvoiceCalculationDraft calculate(SessionUser actor, Long periodId, Long apartmentId, Instant cutoff) {
        return calculateIfOccupied(actor, periodId, apartmentId, cutoff)
                .orElseThrow(() -> failure("INVOICE_APARTMENT_VACANT", "Căn hộ không có hộ cư trú tại thời điểm chốt"));
    }

    @Transactional(readOnly = true)
    public Optional<InvoiceCalculationDraft> calculateIfOccupied(SessionUser actor, Long periodId, Long apartmentId, Instant cutoff) {
        return calculateDraft(actor, periodId, apartmentId, cutoff, false, null);
    }

    /** Called after the period/pricing boundary; use current reads even with an older outer MySQL snapshot. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<InvoiceCalculationDraft> calculateForIssuance(SessionUser actor, Long periodId, Long apartmentId, Instant cutoff) {
        return calculateDraft(actor, periodId, apartmentId, cutoff, true, null);
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public List<InvoiceCalculationDraft> calculateHouseholdsForIssuance(SessionUser actor,Long periodId,Long apartmentId,Instant cutoff) {
        var apartment=apartments.findLockedById(apartmentId).orElseThrow(()->missing("Không tìm thấy căn hộ"));
        entities.refresh(apartment,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        var history=entities.createQuery("select h from Household h where h.apartment.id=:apartment order by h.id",com.bluemoon.modules.household.entity.Household.class)
                .setParameter("apartment",apartmentId).setLockMode(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE).getResultList();
        history.forEach(h->entities.refresh(h,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE));
        var result=new ArrayList<InvoiceCalculationDraft>();
        for(var household:responsibility.monthly(actor,periodId,apartmentId))
            calculateDraft(actor,periodId,apartmentId,cutoff,true,household).ifPresent(result::add);
        return List.copyOf(result);
    }
    private Optional<InvoiceCalculationDraft> calculateDraft(SessionUser actor, Long periodId, Long apartmentId, Instant cutoff, boolean currentPricing, InvoiceResponsibility target) {
        guard.authorizeManagementRead(actor,"Không có quyền tính dữ liệu hóa đơn");
        if(periodId==null || periodId<=0) throw QueryUtils.invalid("periodId","Đợt thu không hợp lệ");
        if(apartmentId==null || apartmentId<=0) throw QueryUtils.invalid("apartmentId","Căn hộ không hợp lệ");
        if(cutoff==null) throw QueryUtils.invalid("cutoff","Thiếu thời điểm chốt");
        FeePeriod period=periods.findById(periodId).orElseThrow(()->failure("FEE_PERIOD_NOT_FOUND","Không tìm thấy đợt thu"));
        Apartment apartment=apartments.findById(apartmentId).orElseThrow(()->failure("APARTMENT_NOT_FOUND","Không tìm thấy căn hộ"));
        var responsible = period.isHouseholdMonthlyBilling()
                ? (target==null?responsibility.commonPayer(actor,periodId,apartmentId):Optional.of(target))
                : responsibility.resolve(actor, periodId, apartmentId, cutoff);
        if (responsible.isEmpty()) return Optional.empty();
        var selected = responsible.orElseThrow();
        if (currentPricing) households.findByIdForUpdate(selected.householdId()).orElseThrow(() -> missing("Không tìm thấy hộ chịu phí"));
        BigDecimal area=scaleArea(apartment.getArea());
        if(!selected.apartmentId().equals(apartmentId)) throw invalid("Kết quả xác định hộ không khớp căn hộ");
        Resident head=residents.findById(selected.representativeResidentId())
                .orElseThrow(()->missing("Không tìm thấy chủ hộ trong dữ liệu lịch sử"));
        String payer=head.getFullName()==null?"":head.getFullName().strip();
        if(payer.isEmpty() || payer.length()>120) throw missing("Tên chủ hộ trong dữ liệu lịch sử không hợp lệ");
        var configured=currentPricing ? prices.findLockedItems(periodId) : prices.findItems(periodId);
        if(configured.isEmpty()) throw failure("INVOICE_PRICING_EMPTY","Đợt thu chưa có khoản phí áp dụng");
        boolean common=!period.isHouseholdMonthlyBilling() || responsibility.commonPayer(actor,periodId,apartmentId).map(o->o.householdId().equals(selected.householdId())).orElse(false);
        var serviceMonth=java.time.YearMonth.of(period.getYear(),period.getMonth());
        java.util.List<com.bluemoon.modules.vehicle.entity.ParkingRegistration> monthly=java.util.List.of();
        if(period.isHouseholdMonthlyBilling()) {
            monthly=currentPricing?parking.lockMonthlyHistory(selected.householdId(),serviceMonth.atDay(1),serviceMonth.atEndOfMonth()):parking.findMonthlyHistory(selected.householdId(),serviceMonth.atDay(1),serviceMonth.atEndOfMonth());
            if(currentPricing)monthly.forEach(p->entities.refresh(p,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE));
            // Re-registration or plate edits cannot charge the same vehicle twice.
            var byVehicle=new LinkedHashMap<Long,com.bluemoon.modules.vehicle.entity.ParkingRegistration>();
            monthly.stream().sorted(Comparator.comparing(com.bluemoon.modules.vehicle.entity.ParkingRegistration::getStartDate).thenComparing(com.bluemoon.modules.vehicle.entity.ParkingRegistration::getId)).forEach(p->byVehicle.put(p.getVehicle().getId(),p));
            var byPlate=new LinkedHashMap<String,com.bluemoon.modules.vehicle.entity.ParkingRegistration>();
            byVehicle.values().forEach(p->byPlate.put(p.getLicensePlate(),p));
            monthly=List.copyOf(byPlate.values());
        }
        var lines=new ArrayList<InvoiceLineDraft>();
        BigDecimal total=BigDecimal.ZERO;
        for(PeriodFeeItem item:configured) {
            if(item.getFeeType()==null || item.getFeeType().getId()==null || !item.getFeeType().isActive())
                throw failure("INVOICE_FEE_TYPE_INVALID","Khoản phí áp dụng không còn hợp lệ");
            String unit=requiredText(item.getUnit(),"Đơn vị khoản phí không hợp lệ");
            var method=item.getFeeType().getCalculationMethod();
            if (method == CalculationMethod.BY_METER) continue;
            BigDecimal quantity=area;
            if(method==CalculationMethod.BY_AREA && !common)continue;
            List<VehicleChargeSnapshot> vehicleSnapshots=List.of();
            if (method==CalculationMethod.BY_VEHICLE && PeriodFeeItem.VEHICLE_UNIT.equals(unit)) {
                var type=switch(item.getFeeType().getCode()) {
                    case "PARKING_MOTORBIKE" -> com.bluemoon.modules.vehicle.entity.VehicleType.MOTORBIKE;
                    case "PARKING_CAR" -> com.bluemoon.modules.vehicle.entity.VehicleType.CAR;
                    default -> throw failure("INVOICE_FEE_TYPE_INVALID","Loại phí phương tiện không hợp lệ");
                };
                long count;
                if(period.isHouseholdMonthlyBilling()) {
                    vehicleSnapshots=monthly.stream().filter(p->p.getVehicleType()==type).map(p->new VehicleChargeSnapshot(p.getVehicle().getId(),p.getId(),p.getLicensePlate(),p.getVehicleType().name(),p.getStartDate(),p.getEndDate())).toList();
                    count=vehicleSnapshots.size();
                } else
                if (currentPricing) {
                    var records=parking.findMonthlyForUpdate(selected.householdId(),type,serviceMonth.atDay(1),serviceMonth.atEndOfMonth());
                    records.forEach(p -> entities.refresh(p,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE));
                    count=records.stream().map(com.bluemoon.modules.vehicle.entity.ParkingRegistration::getLicensePlate).distinct().count();
                } else count=parking.countMonthlyVehicles(selected.householdId(),type,serviceMonth.atDay(1),serviceMonth.atEndOfMonth());
                quantity=BigDecimal.valueOf(count).setScale(2);
                if (quantity.signum()==0) continue;
            } else if (method==CalculationMethod.BY_HOUSEHOLD && PeriodFeeItem.HOUSEHOLD_UNIT.equals(unit)) {
                if(!common)continue;
                quantity=BigDecimal.ONE.setScale(2);
            } else if (method!=CalculationMethod.BY_AREA || !AREA_UNIT.equals(unit))
                throw failure("INVOICE_UNIT_UNSUPPORTED","Cách tính hoặc đơn vị khoản phí chưa được hỗ trợ");
            BigDecimal price=scalePrice(item.getUnitPrice());
            BigDecimal amount=quantity.multiply(price).setScale(MONEY_SCALE,RoundingMode.HALF_UP);
            if(amount.signum()<=0) throw failure("INVOICE_AMOUNT_INVALID","Thành tiền khoản phí phải lớn hơn 0");
            if(amount.precision()>18) throw invalid("Thành tiền vượt giới hạn lưu trữ VND");
            var line=new InvoiceLineDraft(item.getFeeType().getId(),requiredText(item.getFeeType().getName(),"Tên khoản phí không hợp lệ"),unit,area,price,amount,method,quantity,vehicleSnapshots);
            lines.add(line);total=total.add(amount);
        }
        if(lines.isEmpty())return Optional.empty();
        if(total.precision()>18) throw invalid("Tổng tiền vượt giới hạn lưu trữ VND");
        return Optional.of(new InvoiceCalculationDraft(period.getId(),apartmentId,selected.householdId(),selected.responsibleUserId(),
                selected.representativeResidentId(),requiredText(apartment.getCode(),"Mã căn hộ không hợp lệ"),area,payer,cutoff,lines,total.setScale(0)));
    }
    private static BigDecimal scaleArea(BigDecimal value){
        if(value==null || value.signum()<=0 || value.scale()>2 || value.precision()-value.scale()>8)throw invalid("Diện tích căn hộ không hợp lệ");
        return value.setScale(2,RoundingMode.UNNECESSARY);
    }
    private static BigDecimal scalePrice(BigDecimal value){
        if(value==null || value.signum()<=0 || value.scale()>2 || value.precision()-value.scale()>13)throw invalid("Đơn giá khoản phí không hợp lệ");
        return value.setScale(2,RoundingMode.UNNECESSARY);
    }
    private static String requiredText(String value,String message){if(value==null || value.strip().isEmpty())throw invalid(message);return value.strip();}
    private static BusinessException failure(String code,String message){return new BusinessException(HttpStatus.CONFLICT,code,message,Map.of());}
    private static BusinessException invalid(String message){return new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY,"INVOICE_CALCULATION_INVALID",message,Map.of());}
    private static BusinessException missing(String message){return new BusinessException(HttpStatus.CONFLICT,"INVOICE_SNAPSHOT_MISSING",message,Map.of());}
}
