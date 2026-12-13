package com.bluemoon.modules.household.repository;

import com.bluemoon.modules.household.entity.RegistrationStatus;
import com.bluemoon.modules.household.entity.RegistrationType;
import com.bluemoon.modules.household.entity.ResidenceRegistration;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ResidenceRegistrationRepository extends JpaRepository<ResidenceRegistration, Long> {
    @Query("select rr from ResidenceRegistration rr where rr.resident.id in :residentIds "
            + "and rr.status = com.bluemoon.modules.household.entity.RegistrationStatus.ACTIVE "
            + "and rr.startDate <= :asOfDate and (rr.endDate is null or rr.endDate >= :asOfDate)")
    List<ResidenceRegistration> findEffectiveForResidents(@Param("residentIds") Collection<Long> residentIds,
            @Param("asOfDate") LocalDate asOfDate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select rr from ResidenceRegistration rr "
            + "join fetch rr.resident r "
            + "join fetch rr.household h "
            + "join fetch h.apartment a "
            + "join fetch rr.registeredBy rb "
            + "left join fetch rr.endedBy eb "
            + "where rr.id = :id")
    Optional<ResidenceRegistration> findByIdForUpdate(@Param("id") Long id);

    @Query("select rr from ResidenceRegistration rr "
            + "join fetch rr.resident r "
            + "join fetch rr.household h "
            + "join fetch h.apartment a "
            + "join fetch rr.registeredBy rb "
            + "left join fetch rr.endedBy eb "
            + "where rr.id = :id")
    Optional<ResidenceRegistration> findDetailedById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select rr from ResidenceRegistration rr "
            + "where rr.resident.id = :residentId "
            + "and rr.registrationType = :type "
            + "and rr.status = com.bluemoon.modules.household.entity.RegistrationStatus.ACTIVE "
            + "and (:excludeId is null or rr.id <> :excludeId) "
            + "and (rr.endDate is null or rr.endDate >= :startDate) "
            + "and (:endDate is null or rr.startDate <= :endDate)")
    List<ResidenceRegistration> findOverlappingActiveForUpdate(
            @Param("residentId") Long residentId,
            @Param("type") RegistrationType type,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("excludeId") Long excludeId);

    default boolean existsOverlappingActive(
            Long residentId,
            RegistrationType type,
            LocalDate startDate,
            LocalDate endDate,
            Long excludeId) {
        return !findOverlappingActiveForUpdate(residentId, type, startDate, endDate, excludeId).isEmpty();
    }

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select rr from ResidenceRegistration rr "
            + "join fetch rr.resident r "
            + "join fetch rr.household h "
            + "join fetch h.apartment a "
            + "where rr.resident.id = :residentId "
            + "and rr.status = com.bluemoon.modules.household.entity.RegistrationStatus.ACTIVE "
            + "and rr.registrationType in :types")
    List<ResidenceRegistration> findActiveByResidentAndTypesForUpdate(
            @Param("residentId") Long residentId,
            @Param("types") Collection<RegistrationType> types);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select rr from ResidenceRegistration rr "
            + "join fetch rr.resident r "
            + "join fetch rr.household h "
            + "join fetch h.apartment a "
            + "where rr.household.id = :householdId "
            + "and rr.status = com.bluemoon.modules.household.entity.RegistrationStatus.ACTIVE "
            + "and rr.registrationType in :types")
    List<ResidenceRegistration> findActiveByHouseholdAndTypesForUpdate(
            @Param("householdId") Long householdId,
            @Param("types") Collection<RegistrationType> types);

    @Query(value = "select rr from ResidenceRegistration rr "
            + "join fetch rr.resident r "
            + "join fetch rr.household h "
            + "join fetch h.apartment a "
            + "join fetch rr.registeredBy rb "
            + "left join fetch rr.endedBy eb "
            + "where (:householdId is null or h.id = :householdId) "
            + "and (:residentId is null or r.id = :residentId) "
            + "and (:type is null or rr.registrationType = :type) "
            + "and (:status is null or rr.status = :status) "
            + "and (:effectiveState is null or ("
            + "(:effectiveState = 'CANCELLED' and rr.status = com.bluemoon.modules.household.entity.RegistrationStatus.CANCELLED) "
            + "or (:effectiveState = 'ENDED' and rr.status = com.bluemoon.modules.household.entity.RegistrationStatus.ENDED) "
            + "or (:effectiveState = 'UPCOMING' and rr.status = com.bluemoon.modules.household.entity.RegistrationStatus.ACTIVE and rr.startDate > :asOfDate) "
            + "or (:effectiveState = 'EXPIRED' and rr.status = com.bluemoon.modules.household.entity.RegistrationStatus.ACTIVE and rr.endDate is not null and rr.endDate < :asOfDate) "
            + "or (:effectiveState = 'EFFECTIVE' and rr.status = com.bluemoon.modules.household.entity.RegistrationStatus.ACTIVE and rr.startDate <= :asOfDate and (rr.endDate is null or rr.endDate >= :asOfDate))"
            + ")) "
            + "and (:pattern is null or lower(r.fullName) like :pattern escape '!' "
            + "or lower(r.identityNumber) like :pattern escape '!' "
            + "or lower(a.code) like :pattern escape '!' "
            + "or lower(coalesce(rr.addressOrDestination, '')) like :pattern escape '!')",
            countQuery = "select count(rr) from ResidenceRegistration rr "
            + "join rr.resident r "
            + "join rr.household h "
            + "join h.apartment a "
            + "where (:householdId is null or h.id = :householdId) "
            + "and (:residentId is null or r.id = :residentId) "
            + "and (:type is null or rr.registrationType = :type) "
            + "and (:status is null or rr.status = :status) "
            + "and (:effectiveState is null or ("
            + "(:effectiveState = 'CANCELLED' and rr.status = com.bluemoon.modules.household.entity.RegistrationStatus.CANCELLED) "
            + "or (:effectiveState = 'ENDED' and rr.status = com.bluemoon.modules.household.entity.RegistrationStatus.ENDED) "
            + "or (:effectiveState = 'UPCOMING' and rr.status = com.bluemoon.modules.household.entity.RegistrationStatus.ACTIVE and rr.startDate > :asOfDate) "
            + "or (:effectiveState = 'EXPIRED' and rr.status = com.bluemoon.modules.household.entity.RegistrationStatus.ACTIVE and rr.endDate is not null and rr.endDate < :asOfDate) "
            + "or (:effectiveState = 'EFFECTIVE' and rr.status = com.bluemoon.modules.household.entity.RegistrationStatus.ACTIVE and rr.startDate <= :asOfDate and (rr.endDate is null or rr.endDate >= :asOfDate))"
            + ")) "
            + "and (:pattern is null or lower(r.fullName) like :pattern escape '!' "
            + "or lower(r.identityNumber) like :pattern escape '!' "
            + "or lower(a.code) like :pattern escape '!' "
            + "or lower(coalesce(rr.addressOrDestination, '')) like :pattern escape '!')")
    Page<ResidenceRegistration> search(
            @Param("householdId") Long householdId,
            @Param("residentId") Long residentId,
            @Param("type") RegistrationType type,
            @Param("status") RegistrationStatus status,
            @Param("effectiveState") String effectiveState,
            @Param("asOfDate") LocalDate asOfDate,
            @Param("pattern") String pattern,
            Pageable pageable);
}
