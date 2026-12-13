package com.bluemoon.modules.resident.repository;

import com.bluemoon.modules.resident.entity.Resident;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ResidentRepository extends JpaRepository<Resident, Long> {
    boolean existsByIdentityNumber(String identityNumber);

    boolean existsByIdentityNumberAndIdNot(String identityNumber, Long id);

    boolean existsByIdentityNumberAndActiveTrue(String identityNumber);

    boolean existsByIdentityNumberAndActiveTrueAndIdNot(String identityNumber, Long id);

    Optional<Resident> findFirstByHouseholdIdAndRelationshipAndActiveTrueOrderByIdAsc(Long householdId, String relationship);

    List<Resident> findByHouseholdIdOrderByActiveDescIdAsc(Long householdId);

    List<Resident> findByHouseholdIdAndActiveTrueOrderByIdAsc(Long householdId);

    List<Resident> findByHouseholdIdInOrderByIdAsc(Collection<Long> householdIds);

    long countByHouseholdIdAndActiveTrue(Long householdId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Resident r join fetch r.household h join fetch h.apartment a join fetch h.user u where r.id = :id")
    Optional<Resident> findByIdForUpdate(@Param("id") Long id);

    @Query("select r from Resident r join fetch r.household h join fetch h.apartment a where r.id = :id")
    Optional<Resident> findByIdWithHousehold(@Param("id") Long id);

    @Query(value = "select r from Resident r join fetch r.household h join fetch h.apartment a "
            + "where (:active is null or r.active = :active) "
            + "and (:residenceStatus is null or :residenceStatus = (case when r.active = false then 'MOVED_OUT' "
            + "when exists (select rr.id from ResidenceRegistration rr where rr.resident = r and rr.status = com.bluemoon.modules.household.entity.RegistrationStatus.ACTIVE and rr.startDate <= :asOfDate and (rr.endDate is null or rr.endDate >= :asOfDate) and rr.registrationType = com.bluemoon.modules.household.entity.RegistrationType.TEMPORARY_ABSENCE) then 'TEMPORARY_ABSENCE' "
            + "when exists (select rr.id from ResidenceRegistration rr where rr.resident = r and rr.status = com.bluemoon.modules.household.entity.RegistrationStatus.ACTIVE and rr.startDate <= :asOfDate and (rr.endDate is null or rr.endDate >= :asOfDate) and rr.registrationType = com.bluemoon.modules.household.entity.RegistrationType.TEMPORARY_RESIDENCE) then 'TEMPORARY_RESIDENCE' "
            + "else 'PERMANENT_RESIDENCE' end)) "
            + "and (:householdId is null or h.id = :householdId) "
            + "and (:apartmentId is null or a.id = :apartmentId) "
            + "and (:pattern is null or lower(r.fullName) like :pattern escape '!' "
            + "or lower(coalesce(r.identityNumber, '')) like :pattern escape '!' "
            + "or lower(coalesce(r.phone, '')) like :pattern escape '!' "
            + "or lower(a.code) like :pattern escape '!')",
            countQuery = "select count(r) from Resident r join r.household h join h.apartment a "
            + "where (:active is null or r.active = :active) "
            + "and (:residenceStatus is null or :residenceStatus = (case when r.active = false then 'MOVED_OUT' "
            + "when exists (select rr.id from ResidenceRegistration rr where rr.resident = r and rr.status = com.bluemoon.modules.household.entity.RegistrationStatus.ACTIVE and rr.startDate <= :asOfDate and (rr.endDate is null or rr.endDate >= :asOfDate) and rr.registrationType = com.bluemoon.modules.household.entity.RegistrationType.TEMPORARY_ABSENCE) then 'TEMPORARY_ABSENCE' "
            + "when exists (select rr.id from ResidenceRegistration rr where rr.resident = r and rr.status = com.bluemoon.modules.household.entity.RegistrationStatus.ACTIVE and rr.startDate <= :asOfDate and (rr.endDate is null or rr.endDate >= :asOfDate) and rr.registrationType = com.bluemoon.modules.household.entity.RegistrationType.TEMPORARY_RESIDENCE) then 'TEMPORARY_RESIDENCE' "
            + "else 'PERMANENT_RESIDENCE' end)) "
            + "and (:householdId is null or h.id = :householdId) "
            + "and (:apartmentId is null or a.id = :apartmentId) "
            + "and (:pattern is null or lower(r.fullName) like :pattern escape '!' "
            + "or lower(coalesce(r.identityNumber, '')) like :pattern escape '!' "
            + "or lower(coalesce(r.phone, '')) like :pattern escape '!' "
            + "or lower(a.code) like :pattern escape '!')")
    Page<Resident> search(@Param("pattern") String pattern, @Param("active") Boolean active,
            @Param("householdId") Long householdId, @Param("apartmentId") Long apartmentId,
            @Param("residenceStatus") String residenceStatus, @Param("asOfDate") java.time.LocalDate asOfDate, Pageable pageable);

    default Page<Resident> search(String pattern, Boolean active, Long householdId, Long apartmentId, Pageable pageable) {
        return search(pattern, active, householdId, apartmentId, null,
                java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")), pageable);
    }
}
