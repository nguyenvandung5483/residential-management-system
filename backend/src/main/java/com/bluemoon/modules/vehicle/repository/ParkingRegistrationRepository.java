package com.bluemoon.modules.vehicle.repository;

import com.bluemoon.modules.vehicle.entity.*;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface ParkingRegistrationRepository extends Repository<ParkingRegistration, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ParkingRegistration p where p.vehicle.id=:vehicleId and p.household.id=:householdId and p.status=com.bluemoon.modules.vehicle.entity.ParkingStatus.ACTIVE order by p.id")
    List<ParkingRegistration> findActiveForVehicleForUpdate(@Param("vehicleId") Long vehicleId,@Param("householdId") Long householdId);
    @Query("select p from ParkingRegistration p where p.household.id=:householdId and p.startDate<=:end and (p.endDate is null or p.endDate>=:start) order by p.startDate,p.id")
    List<ParkingRegistration> findMonthlyHistory(@Param("householdId") Long householdId,@Param("start") java.time.LocalDate start,@Param("end") java.time.LocalDate end);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ParkingRegistration p where p.household.id=:householdId and p.startDate<=:end and (p.endDate is null or p.endDate>=:start) order by p.id")
    List<ParkingRegistration> lockMonthlyHistory(@Param("householdId") Long householdId,@Param("start") java.time.LocalDate start,@Param("end") java.time.LocalDate end);
    @Query("select count(distinct p.licensePlate) from ParkingRegistration p where p.household.id=:householdId and p.vehicleType=:type and p.startDate<=:monthEnd and (p.endDate is null or p.endDate>=:monthStart)")
    long countMonthlyVehicles(@Param("householdId") Long householdId, @Param("type") VehicleType type,
        @Param("monthStart") java.time.LocalDate monthStart, @Param("monthEnd") java.time.LocalDate monthEnd);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ParkingRegistration p where p.household.id=:householdId and p.vehicleType=:type and p.startDate<=:monthEnd and (p.endDate is null or p.endDate>=:monthStart) order by p.id")
    List<ParkingRegistration> findMonthlyForUpdate(@Param("householdId") Long householdId, @Param("type") VehicleType type,
        @Param("monthStart") java.time.LocalDate monthStart, @Param("monthEnd") java.time.LocalDate monthEnd);
    @Query("select p from ParkingRegistration p where p.vehicle.id in :ids and p.id = (select max(p2.id) from ParkingRegistration p2 where p2.vehicle = p.vehicle)")
    List<ParkingRegistration> findLatestByVehicleIds(@Param("ids") java.util.Collection<Long> ids);
    Optional<ParkingRegistration> findFirstByVehicleIdOrderByIdDesc(Long vehicleId);
    boolean existsByLicensePlateAndStatusAndVehicleIdNot(String plate, ParkingStatus status, Long vehicleId);
    ParkingRegistration save(ParkingRegistration registration);
    Optional<ParkingRegistration> findById(Long id);
    @Query("select p from ParkingRegistration p join fetch p.household h join fetch h.apartment where p.vehicle.id = :vehicleId order by p.startDate desc, p.id desc")
    List<ParkingRegistration> findByVehicleIdOrderByStartDateDescIdDesc(@Param("vehicleId") Long vehicleId);
    @Query("select p from ParkingRegistration p where p.household.id = :householdId order by p.startDate desc, p.id desc")
    List<ParkingRegistration> findByVehicleHouseholdIdOrderByStartDateDescIdDesc(@Param("householdId") Long householdId);
    boolean existsByLicensePlateAndStatus(String normalizedPlate, ParkingStatus status);
    default boolean existsActiveByLicensePlate(String plate) {
        return existsByLicensePlateAndStatus(LicensePlate.normalize(plate), ParkingStatus.ACTIVE);
    }
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ParkingRegistration p where p.id = :id")
    Optional<ParkingRegistration> findByIdForUpdate(@Param("id") Long id);
}
