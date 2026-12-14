package com.bluemoon.modules.vehicle.repository;

import com.bluemoon.modules.vehicle.entity.Vehicle;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

// Deliberately exposes no delete operation: vehicle identity is historical.
public interface VehicleRepository extends Repository<Vehicle, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select v from Vehicle v where v.household.id = :householdId order by v.id")
    List<Vehicle> findHouseholdVehiclesForUpdate(@org.springframework.data.repository.query.Param("householdId") Long householdId);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select v from Vehicle v where v.id = :id")
    Optional<Vehicle> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") Long id);

    @org.springframework.data.jpa.repository.Query(value = """
        select v from Vehicle v join fetch v.household h join fetch h.apartment a join fetch h.user
        where (:householdId is null or h.id = :householdId)
        and (:type is null or v.vehicleType = :type)
        and (:status is null or exists (select p.id from ParkingRegistration p where p.vehicle = v
            and p.id = (select max(p2.id) from ParkingRegistration p2 where p2.vehicle = v) and p.status = :status))
        and (:pattern is null or lower(v.licensePlate) like :platePattern escape '!'
            or lower(a.code) like :pattern escape '!'
            or exists (select r.id from Resident r where r.household = h and r.relationship = 'HEAD' and (r.active = true or h.moveOutDate is not null)
                and lower(r.fullName) like :pattern escape '!'))
        """, countQuery = """
        select count(v) from Vehicle v join v.household h join h.apartment a
        where (:householdId is null or h.id = :householdId)
        and (:type is null or v.vehicleType = :type)
        and (:status is null or exists (select p.id from ParkingRegistration p where p.vehicle = v
            and p.id = (select max(p2.id) from ParkingRegistration p2 where p2.vehicle = v) and p.status = :status))
        and (:pattern is null or lower(v.licensePlate) like :platePattern escape '!'
            or lower(a.code) like :pattern escape '!'
            or exists (select r.id from Resident r where r.household = h and r.relationship = 'HEAD' and (r.active = true or h.moveOutDate is not null)
                and lower(r.fullName) like :pattern escape '!'))
        """)
    org.springframework.data.domain.Page<Vehicle> search(
        @org.springframework.data.repository.query.Param("pattern") String pattern,
        @org.springframework.data.repository.query.Param("platePattern") String platePattern,
        @org.springframework.data.repository.query.Param("type") com.bluemoon.modules.vehicle.entity.VehicleType type,
        @org.springframework.data.repository.query.Param("status") com.bluemoon.modules.vehicle.entity.ParkingStatus status,
        @org.springframework.data.repository.query.Param("householdId") Long householdId,
        org.springframework.data.domain.Pageable pageable);
    Vehicle save(Vehicle vehicle);
    Optional<Vehicle> findById(Long id);
    List<Vehicle> findByHouseholdIdOrderByIdDesc(Long householdId);

    @org.springframework.data.jpa.repository.Query("""
        select v.vehicleType, count(v) from Vehicle v
        where exists (select p.id from ParkingRegistration p where p.vehicle = v
            and p.id = (select max(p2.id) from ParkingRegistration p2 where p2.vehicle = v)
            and p.status = com.bluemoon.modules.vehicle.entity.ParkingStatus.ACTIVE)
        group by v.vehicleType
    """)
    List<Object[]> countActiveByType();
}
