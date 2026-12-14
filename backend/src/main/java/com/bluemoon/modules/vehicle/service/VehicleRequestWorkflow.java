package com.bluemoon.modules.vehicle.service;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.household.service.HouseholdContactService;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.modules.vehicle.dto.VehicleRequest;
import com.bluemoon.modules.vehicle.entity.*;
import com.bluemoon.modules.vehicle.repository.*;
import com.bluemoon.security.SessionUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validator;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Typed vehicle payloads plug into the existing request review/cancellation transaction. */
@Service
public class VehicleRequestWorkflow {
    public record Registration(@NotBlank @Size(max=40) String licensePlate, @NotNull VehicleType vehicleType,
        @NotNull LocalDate startDate, @NotBlank @Size(max=500) String reason) {
        @com.fasterxml.jackson.annotation.JsonAnySetter
        public void reject(String field, Object value) { throw new IllegalArgumentException("Unsupported vehicle request field: " + field); }
    }
    public record Stop(@NotNull @Positive Long vehicleId, @NotNull LocalDate endDate,
        @NotBlank @Size(max=500) String reason) {
        @com.fasterxml.jackson.annotation.JsonAnySetter
        public void reject(String field, Object value) { throw new IllegalArgumentException("Unsupported stop request field: " + field); }
    }
    public record Snapshot(Long registrationId, String licensePlate, VehicleType vehicleType, LocalDate startDate, Long householdId) {}
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final Validator validator;
    private final HouseholdContactService contacts;
    private final VehicleService service;
    private final VehicleRepository vehicles;
    private final ParkingRegistrationRepository registrations;
    private final UserRepository users;
    public VehicleRequestWorkflow(JdbcTemplate jdbc, ObjectMapper mapper, Validator validator, HouseholdContactService contacts,
        VehicleService service, VehicleRepository vehicles, ParkingRegistrationRepository registrations, UserRepository users) {
        this.jdbc=jdbc; this.mapper=mapper; this.validator=validator; this.contacts=contacts;
        this.service=service; this.vehicles=vehicles; this.registrations=registrations; this.users=users;
    }
    private BusinessException invalid(String message) { return new BusinessException(HttpStatus.BAD_REQUEST,"VEHICLE_REQUEST_INVALID",message,Map.of()); }
    private BusinessException conflict(String message) { return new BusinessException(HttpStatus.CONFLICT,"VEHICLE_REQUEST_CONFLICT",message,Map.of()); }
    private BusinessException notFound() { return new BusinessException(HttpStatus.NOT_FOUND,"VEHICLE_NOT_FOUND","Không tìm thấy phương tiện trong hộ của bạn",Map.of()); }
    private String plate(String raw) {
        try { return LicensePlate.normalize(raw); }
        catch (IllegalArgumentException e) { throw invalid("Biển số không hợp lệ"); }
    }
    private void validate(Object body) {
        if (body == null || !validator.validate(body).isEmpty()) throw invalid("Dữ liệu yêu cầu không hợp lệ");
    }
    private void date(LocalDate date, LocalDate min) {
        date(date, min, false);
    }
    private void date(LocalDate date, LocalDate min, boolean allowFuture) {
        if (date == null || date.getYear()<1 || date.getYear()>9999 || date.isBefore(min)
            || (!allowFuture && date.isAfter(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")))))
            throw invalid(allowFuture ? "Ngày bắt đầu phải hợp lệ và không trước ngày hộ chuyển đến" : "Ngày yêu cầu phải từ ngày bắt đầu đến hôm nay");
    }
    private void available(String plate) {
        if (registrations.existsActiveByLicensePlate(plate)) throw conflict("Biển số đang được đăng ký gửi xe");
    }
    private Snapshot snapshot(ParkingRegistration p) {
        return new Snapshot(p.getId(),p.getLicensePlate(),p.getVehicleType(),p.getStartDate(),p.getHousehold().getId());
    }
    private ParkingRegistration expected(Household household, Long vehicleId) {
        var v = vehicles.findByIdForUpdate(vehicleId).orElseThrow(this::notFound);
        if (!v.getHousehold().getId().equals(household.getId())) throw notFound();
        var p=registrations.findFirstByVehicleIdOrderByIdDesc(vehicleId).orElseThrow(this::notFound);
        if (p.getStatus()!=ParkingStatus.ACTIVE || !p.getHousehold().getId().equals(household.getId())) throw conflict("Phương tiện không còn đang gửi xe tại hộ này");
        return p;
    }
    @Transactional
    public Map<String,String> register(SessionUser actor, Registration body) throws Exception {
        var h=contacts.lockOwnHousehold(actor); validate(body); date(body.startDate(),h.getMoveInDate(),true);
        String normalized=plate(body.licensePlate()); available(normalized);
        Long pending=jdbc.queryForObject("select count(*) from residence_requests where household_id=? and request_type='REGISTER_VEHICLE' and status='PENDING' and JSON_UNQUOTE(JSON_EXTRACT(request_data,'$.licensePlate'))=?",Long.class,h.getId(),normalized);
        if (pending != null && pending>0) throw conflict("Đã có yêu cầu đăng ký biển số này đang chờ duyệt");
        var data=new Registration(normalized,body.vehicleType(),body.startDate(),body.reason().strip());
        jdbc.update("insert into residence_requests(household_id,request_type,request_data,before_snapshot,reason,requested_by) values(?,'REGISTER_VEHICLE',?,'{}',?,?)",
            h.getId(),mapper.writeValueAsString(data),data.reason(),actor.id());
        return Map.of("status","PENDING");
    }
    @Transactional
    public Map<String,String> stop(SessionUser actor, Stop body) throws Exception {
        var h=contacts.lockOwnHousehold(actor); validate(body);
        var p=expected(h,body.vehicleId()); date(body.endDate(),p.getStartDate());
        Long pending=jdbc.queryForObject("select count(*) from residence_requests where household_id=? and parking_registration_id=? and request_type='STOP_VEHICLE' and status='PENDING'",Long.class,h.getId(),p.getId());
        if (pending!=null && pending>0) throw conflict("Đã có yêu cầu ngừng gửi xe đang chờ duyệt");
        jdbc.update("insert into residence_requests(household_id,request_type,vehicle_id,parking_registration_id,request_data,before_snapshot,reason,requested_by) values(?,'STOP_VEHICLE',?,?,?,?,?,?)",
            h.getId(),body.vehicleId(),p.getId(),mapper.writeValueAsString(body),mapper.writeValueAsString(snapshot(p)),body.reason().strip(),actor.id());
        return Map.of("status","PENDING");
    }
    @Transactional(propagation=org.springframework.transaction.annotation.Propagation.MANDATORY)
    public void approve(SessionUser actor, Household household, Map<String,Object> request) throws Exception {
        var owner=users.findById(((Number)request.get("requested_by")).longValue()).orElseThrow(this::notFound);
        if (!owner.isActive() || owner.getRole()!=Role.RESIDENT) throw conflict("Tài khoản chủ hộ không còn hoạt động");
        contacts.head(household);
        String data=String.valueOf(request.get("request_data"));
        if ("REGISTER_VEHICLE".equals(request.get("request_type"))) {
            var body=mapper.readValue(data,Registration.class); validate(body); date(body.startDate(),household.getMoveInDate(),true);
            String normalized=plate(body.licensePlate()); available(normalized);
            var created=service.create(actor,new VehicleRequest(household.getId(),normalized,body.vehicleType(),body.startDate()));
            Long registrationId=registrations.findFirstByVehicleIdOrderByIdDesc(Long.valueOf(created.id())).orElseThrow().getId();
            jdbc.update("update residence_requests set vehicle_id=?,parking_registration_id=? where id=?",created.id(),registrationId,request.get("id"));
        } else {
            var body=mapper.readValue(data,Stop.class); validate(body);
            if (request.get("vehicle_id")==null || !body.vehicleId().equals(((Number)request.get("vehicle_id")).longValue())) throw conflict("Phương tiện yêu cầu không khớp");
            var p=expected(household,body.vehicleId());
            var before=mapper.readValue(String.valueOf(request.get("before_snapshot")),Snapshot.class);
            if (!snapshot(p).equals(before) || !p.getId().equals(((Number)request.get("parking_registration_id")).longValue()))
                throw conflict("Thông tin hoặc lần đăng ký đã thay đổi sau khi gửi. Vui lòng gửi yêu cầu mới");
            date(body.endDate(),p.getStartDate());
            service.stop(actor,body.vehicleId(),body.endDate());
        }
    }
    @Transactional(propagation=org.springframework.transaction.annotation.Propagation.MANDATORY)
    public void notifyResult(Long requestId, Map<String,Object> request, String status, String note) {
        if (!Set.of("REGISTER_VEHICLE","STOP_VEHICLE").contains(String.valueOf(request.get("request_type")))) return;
        String title="REGISTER_VEHICLE".equals(request.get("request_type")) ? "đăng ký gửi xe" : "ngừng gửi xe";
        String message="Yêu cầu "+title+" #"+requestId+" đã "+("APPROVED".equals(status)?"được chấp thuận":"bị từ chối")+". "+(note==null?"":note);
        jdbc.update("insert into request_result_notifications(request_id,recipient_user_id,message) values(?,?,?)",
            requestId,request.get("requested_by"),message);
    }
}
