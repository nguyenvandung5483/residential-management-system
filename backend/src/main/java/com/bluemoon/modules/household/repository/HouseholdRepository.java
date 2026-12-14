package com.bluemoon.modules.household.repository;

import com.bluemoon.modules.household.entity.Household;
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

public interface HouseholdRepository extends JpaRepository<Household, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Household h join fetch h.apartment a join fetch h.user u where h.id = :id")
    Optional<Household> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Household h join fetch h.apartment a join fetch h.user u "
            + "where h.id = (select r.household.id from Resident r where r.id = :residentId)")
    Optional<Household> findByResidentIdForUpdate(@Param("residentId") Long residentId);

    @Query("select h from Household h join fetch h.apartment a join fetch h.user u where h.id = :id")
    Optional<Household> findByIdWithDetails(@Param("id") Long id);

    @Query("select h from Household h join fetch h.apartment a join fetch h.user u where h.user.id = :userId and h.moveOutDate is null")
    Optional<Household> findActiveByUserId(@Param("userId") Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Household h join fetch h.apartment a join fetch h.user u where h.user.id = :userId and h.moveOutDate is null")
    Optional<Household> findLockedActiveByUserId(@Param("userId") Long userId);

    Optional<Household> findByUserId(Long userId);

    @Query("select h from Household h join fetch h.apartment a join fetch h.user u where h.apartment.id = :apartmentId and h.moveOutDate is null")
    Optional<Household> findActiveByApartmentId(@Param("apartmentId") Long apartmentId);

    @Query("select h from Household h join fetch h.apartment a join fetch h.user u where upper(a.code) = upper(:apartmentCode) and h.moveOutDate is null")
    Optional<Household> findActiveByApartmentCodeIgnoreCase(@Param("apartmentCode") String apartmentCode);

    @Query("select h from Household h join fetch h.apartment a join fetch h.user u where h.apartment.id in :apartmentIds and h.moveOutDate is null")
    List<Household> findActiveByApartmentIds(@Param("apartmentIds") Collection<Long> apartmentIds);

    @Query("select (count(h) > 0) from Household h where h.apartment.id = :apartmentId and h.moveOutDate is null")
    boolean existsActiveByApartmentId(@Param("apartmentId") Long apartmentId);

    boolean existsByApartmentId(Long apartmentId);

    @Query("select h from Household h join fetch h.apartment a join fetch h.user u where h.apartment.id = :apartmentId order by h.moveInDate desc, h.id desc")
    List<Household> findHistoryByApartmentId(@Param("apartmentId") Long apartmentId);

    @Query(value = "select h from Household h join fetch h.apartment a join fetch h.user u "
            + "where (:residing is null or (:residing = true and h.moveOutDate is null) or (:residing = false and h.moveOutDate is not null)) "
            + "and (:apartmentId is null or a.id = :apartmentId) "
            + "and (:pattern is null or lower(a.code) like :pattern escape '!' "
            + "or exists (select 1 from Resident r where r.household = h "
            + "and (lower(r.fullName) like :pattern escape '!' or lower(coalesce(r.identityNumber, '')) like :pattern escape '!')))",
            countQuery = "select count(h) from Household h join h.apartment a "
            + "where (:residing is null or (:residing = true and h.moveOutDate is null) or (:residing = false and h.moveOutDate is not null)) "
            + "and (:apartmentId is null or a.id = :apartmentId) "
            + "and (:pattern is null or lower(a.code) like :pattern escape '!' "
            + "or exists (select 1 from Resident r where r.household = h "
            + "and (lower(r.fullName) like :pattern escape '!' or lower(coalesce(r.identityNumber, '')) like :pattern escape '!')))")
    Page<Household> search(@Param("pattern") String pattern, @Param("residing") Boolean residing,
            @Param("apartmentId") Long apartmentId, Pageable pageable);
}
