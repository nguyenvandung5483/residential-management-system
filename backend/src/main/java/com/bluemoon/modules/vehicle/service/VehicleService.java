package com.bluemoon.modules.vehicle.service;

import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.household.repository.HouseholdRepository;
import com.bluemoon.modules.resident.entity.Resident;
import com.bluemoon.modules.resident.repository.ResidentRepository;
import com.bluemoon.modules.vehicle.dto.*;
import com.bluemoon.modules.vehicle.entity.*;
import com.bluemoon.modules.vehicle.repository.*;
import com.bluemoon.security.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class VehicleService {
    private final VehicleRepository vehicles;
    private final ParkingRegistrationRepository registrations;
    private final HouseholdRepository households;
    private final ResidentRepository residents;
    private final AdminWriteGuard guard;
    private final com.bluemoon.modules.user.repository.UserRepository users;
    @PersistenceContext
    private EntityManager em;
    public VehicleService(VehicleRepository vehicles, ParkingRegistrationRepository registrations,
            HouseholdRepository households, ResidentRepository residents, AdminWriteGuard guard,
            com.bluemoon.modules.user.repository.UserRepository users) {
        this.vehicles = vehicles; this.registrations = registrations; this.households = households;
        this.residents = residents; this.guard = guard;
        this.users = users;
    }
    private void read(SessionUser actor) { guard.authorizeManagementRead(actor, "Không có quyền quản lý phương tiện"); }
    private void write(SessionUser actor) { guard.authorizeManagement(actor, "Không có quyền quản lý phương tiện"); }
    private BusinessException error(HttpStatus status, String code, String message) {
        return new BusinessException(status, code, message, Map.of());
    }
    private BusinessException invalid(String field, String message) {
        return new BusinessException(HttpStatus.BAD_REQUEST, "VEHICLE_INVALID", message, Map.of(field, message));
    }
    private Vehicle get(Long id, boolean lock) {
        return (lock ? vehicles.findByIdForUpdate(id) : vehicles.findById(id))
            .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "VEHICLE_NOT_FOUND", "Không tìm thấy phương tiện"));
    }
    private String plate(String value) {
        try { return LicensePlate.normalize(value); }
        catch (IllegalArgumentException e) { throw invalid("licensePlate", "Biển số chỉ gồm chữ, số, dấu chấm, gạch nối và khoảng trắng; tối đa 20 ký tự sau chuẩn hóa"); }
    }
    private <E extends Enum<E>> E filter(String value, Class<E> type) {
        if (value == null || value.isBlank()) return null;
        try { return Enum.valueOf(type, value); }
        catch (IllegalArgumentException e) { throw invalid("filter", "Bộ lọc không hợp lệ"); }
    }
    private String pattern(String value) {
        return "%" + value.toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }
    @Transactional
    public VehicleStatisticsResponse statistics(SessionUser actor) {
        guard.authorizeManagement(actor, "Chỉ quản trị viên hoặc nhân viên được xem thống kê phương tiện");
        long motorbike = 0;
        long car = 0;
        for (Object[] row : vehicles.countActiveByType()) {
            VehicleType type = (VehicleType) row[0];
            long count = ((Number) row[1]).longValue();
            if (type == VehicleType.MOTORBIKE) motorbike = count;
            else if (type == VehicleType.CAR) car = count;
        }
        Object[] feeRow = (Object[]) em.createNativeQuery("""
            SELECT
                COALESCE(SUM(ii.amount), 0),
                COALESCE(SUM(CASE WHEN i.status = 'PAID' THEN ii.amount ELSE 0 END), 0),
                COALESCE(SUM(CASE WHEN i.status <> 'PAID' THEN ii.amount ELSE 0 END), 0)
            FROM invoice_items ii
            JOIN invoices i ON i.id = ii.invoice_id
            WHERE LOWER(ii.fee_name_snapshot) LIKE '%gửi xe%' OR LOWER(ii.fee_name_snapshot) LIKE '%gui xe%'
            """).getSingleResult();
        BigDecimal totalFee = new BigDecimal(String.valueOf(feeRow[0]));
        BigDecimal paidFee = new BigDecimal(String.valueOf(feeRow[1]));
        BigDecimal unpaidFee = new BigDecimal(String.valueOf(feeRow[2]));
        return new VehicleStatisticsResponse(motorbike + car, motorbike, car, totalFee, paidFee, unpaidFee);
    }

    public PageResponse<VehicleResponse> list(SessionUser actor, String q, String type, String status, Long householdId, int page, int size) {
        read(actor);
        return listData(q, type, status, householdId, page, size);
    }
    private PageResponse<VehicleResponse> listData(String q, String type, String status, Long householdId, int page, int size) {
        if (page < 0 || size < 1 || size > 100 || q.length() > 120) throw invalid("page", "Tham số tìm kiếm không hợp lệ");
        if (householdId != null && households.findById(householdId).isEmpty())
            throw error(HttpStatus.NOT_FOUND, "HOUSEHOLD_NOT_FOUND", "Không tìm thấy hộ gia đình");
        String query = q.trim();
        String normalizedSearch = query.replaceAll("[\\s.\\-]", "");
        // A separator-only search must not turn into a wildcard matching every plate.
        String plateQuery = normalizedSearch.isEmpty() ? query : normalizedSearch;
        var result = vehicles.search(query.isEmpty() ? null : pattern(query), pattern(plateQuery),
            filter(type, VehicleType.class), filter(status, ParkingStatus.class), householdId,
            PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")));
        if (result.isEmpty()) return new PageResponse<>(List.of(), page, size, result.getTotalElements(), result.getTotalPages());
        var latest = registrations.findLatestByVehicleIds(result.getContent().stream().map(Vehicle::getId).toList())
            .stream().collect(Collectors.toMap(p -> p.getVehicle().getId(), p -> p));
        var heads = heads(result.getContent().stream().map(v -> v.getHousehold().getId()).toList());
        return PageResponse.from(result.map(v -> response(v, latest.get(v.getId()), heads.get(v.getHousehold().getId()))));
    }
    private Map<Long, String> heads(Collection<Long> ids) {
        Map<Long, String> result = new HashMap<>();
        if (ids.isEmpty()) return result;
        for (Resident r : residents.findByHouseholdIdInOrderByIdAsc(ids))
            if (r.isHead() && (r.isActive() || !r.getHousehold().isResiding()))
                result.put(r.getHousehold().getId(), r.getFullName());
        return result;
    }
    private VehicleResponse response(Vehicle v, ParkingRegistration p, String head) {
        return new VehicleResponse(v.getId().toString(), v.getHousehold().getId().toString(),
            v.getHousehold().getApartment().getCode(), head, v.getLicensePlate(), v.getVehicleType(),
            p == null ? ParkingStatus.INACTIVE : p.getStatus(), p == null ? null : p.getStartDate(), p == null ? null : p.getEndDate());
    }
    private VehicleResponse response(Vehicle v) {
        return response(v, registrations.findFirstByVehicleIdOrderByIdDesc(v.getId()).orElse(null),
            heads(List.of(v.getHousehold().getId())).get(v.getHousehold().getId()));
    }
    public VehicleResponse detail(SessionUser actor, Long id) { read(actor); return response(get(id, false)); }
    private Household ownHousehold(SessionUser actor) {
        var account = users.findById(actor.id()).orElseThrow(() -> error(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Vui lòng đăng nhập lại"));
        if (!account.isActive() || account.getAuthVersion() != actor.authVersion())
            throw error(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Vui lòng đăng nhập lại");
        if (account.getRole() != com.bluemoon.modules.user.entity.Role.RESIDENT)
            throw error(HttpStatus.FORBIDDEN, "FORBIDDEN", "Chỉ chủ hộ được xem phương tiện của hộ");
        return households.findActiveByUserId(actor.id()).orElseThrow(() ->
            error(HttpStatus.NOT_FOUND, "VEHICLE_HOUSEHOLD_NOT_FOUND", "Tài khoản chưa được liên kết với hộ gia đình đang cư trú"));
    }
    @Transactional(readOnly = true)
    public PageResponse<VehicleResponse> ownList(SessionUser actor, String q, String type, String status, int page, int size) {
        var household = ownHousehold(actor);
        return listData(q, type, status, household.getId(), page, size);
    }
    @Transactional(readOnly = true)
    public VehicleResponse ownDetail(SessionUser actor, Long id) {
        var household = ownHousehold(actor);
        var vehicle = get(id, false);
        if (!vehicle.getHousehold().getId().equals(household.getId())) throw error(HttpStatus.NOT_FOUND, "VEHICLE_NOT_FOUND", "Không tìm thấy phương tiện trong hộ của bạn");
        return response(vehicle);
    }
    public List<ParkingHistoryResponse> history(SessionUser actor, Long id) {
        read(actor); get(id, false);
        return registrations.findByVehicleIdOrderByStartDateDescIdDesc(id).stream().map(p ->
            new ParkingHistoryResponse(p.getId().toString(), p.getHousehold().getId().toString(),
                p.getHousehold().getApartment().getCode(), p.getLicensePlate(), p.getVehicleType(),
                p.getStatus(), p.getStartDate(), p.getEndDate())).toList();
    }
    private Household household(Long id, LocalDate start) {
        var h = households.findByIdForUpdate(id).orElseThrow(() -> error(HttpStatus.NOT_FOUND, "HOUSEHOLD_NOT_FOUND", "Không tìm thấy hộ gia đình"));
        if (!h.isResiding()) throw invalid("householdId", "Hộ đã chuyển đi không được đăng ký gửi xe");
        if (start == null || start.isBefore(h.getMoveInDate()) || start.isAfter(today()) || start.getYear() < 1 || start.getYear() > 9999)
            throw invalid("startDate", "Ngày bắt đầu phải từ ngày hộ chuyển đến đến hôm nay");
        return h;
    }
    private void requireSameHousehold(Vehicle vehicle, Household household) {
        if (!vehicle.getHousehold().getId().equals(household.getId()))
            throw error(HttpStatus.CONFLICT, "VEHICLE_HOUSEHOLD_IMMUTABLE", "Phương tiện thuộc hộ ban đầu. Hãy tạo đăng ký mới cho hộ khác sau khi kết thúc lần gửi cũ");
    }
    private LocalDate today() { return LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")); }
    private void unique(String plate, Long id) {
        if (registrations.existsByLicensePlateAndStatusAndVehicleIdNot(plate, ParkingStatus.ACTIVE, id))
            throw error(HttpStatus.CONFLICT, "VEHICLE_PLATE_ACTIVE", "Biển số đang được đăng ký gửi xe");
    }
    @Transactional
    public VehicleResponse create(SessionUser actor, VehicleRequest body) {
        write(actor);
        var h = household(body.householdId(), body.startDate());
        String normalized = plate(body.licensePlate()); unique(normalized, -1L);
        var v = vehicles.save(new Vehicle(h, normalized, body.vehicleType()));
        registrations.save(new ParkingRegistration(v, body.startDate()));
        return response(v);
    }
    @Transactional
    public VehicleResponse update(SessionUser actor, Long id, VehicleRequest body) {
        write(actor);
        // Household lock first, matching registration/intake lifecycle lock order.
        var h = household(body.householdId(), body.startDate());
        var v = get(id, true);
        requireSameHousehold(v, h);
        var p = registrations.findFirstByVehicleIdOrderByIdDesc(id).orElseThrow();
        if (p.getStatus() != ParkingStatus.ACTIVE)
            throw error(HttpStatus.CONFLICT, "VEHICLE_INACTIVE", "Đăng ký đã kết thúc; đăng ký lại để thay đổi thông tin");
        boolean overlapsHistory = registrations.findByVehicleIdOrderByStartDateDescIdDesc(id).stream()
            .anyMatch(previous -> previous.getStatus() == ParkingStatus.INACTIVE && !body.startDate().isAfter(previous.getEndDate()));
        if (overlapsHistory) throw invalid("startDate", "Ngày bắt đầu phải sau ngày kết thúc các lần đăng ký trước");
        String normalized = plate(body.licensePlate()); unique(normalized, id);
        v.update(h, normalized, body.vehicleType());
        p.updateActive(body.startDate());
        return response(v);
    }
    @Transactional
    public VehicleResponse stop(SessionUser actor, Long id, LocalDate date) {
        write(actor); var v = get(id, true);
        var p = registrations.findFirstByVehicleIdOrderByIdDesc(id).orElseThrow();
        if (p.getStatus() != ParkingStatus.ACTIVE) throw error(HttpStatus.CONFLICT, "VEHICLE_INACTIVE", "Phương tiện đã ngừng gửi xe");
        if (date == null || date.isBefore(p.getStartDate()) || date.isAfter(today()) || date.getYear() < 1 || date.getYear() > 9999)
            throw invalid("endDate", "Ngày kết thúc phải từ ngày bắt đầu đến hôm nay");
        p.end(date); return response(v);
    }
    @Transactional
    public VehicleResponse registerAgain(SessionUser actor, Long id, VehicleRequest body) {
        write(actor); var h = household(body.householdId(), body.startDate()); var v = get(id, true);
        requireSameHousehold(v, h);
        var old = registrations.findFirstByVehicleIdOrderByIdDesc(id).orElseThrow();
        if (old.getStatus() == ParkingStatus.ACTIVE) throw error(HttpStatus.CONFLICT, "VEHICLE_ACTIVE", "Phương tiện đang gửi xe");
        if (!body.startDate().isAfter(old.getEndDate())) throw invalid("startDate", "Lần đăng ký mới phải sau ngày kết thúc lần trước");
        String normalized = plate(body.licensePlate()); unique(normalized, id);
        v.update(h, normalized, body.vehicleType());
        registrations.save(new ParkingRegistration(v, body.startDate()));
        return response(v);
    }
}
