package com.bluemoon.modules.household.repository;

import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.household.entity.HouseholdStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface HouseholdRepository extends JpaRepository<Household, Long> {
    @Query("select h from Household h left join fetch h.representative where h.apartment.id = :apartmentId order by h.moveInDate desc, h.id desc")
    List<Household> findResidenceHistory(@Param("apartmentId") Long apartmentId);
    Optional<Household> findByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Household h where h.user.id=:userId")
    Optional<Household> findLockedByUserId(@Param("userId") Long userId);
    boolean existsByApartmentId(Long apartmentId);
    boolean existsByCode(String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Household h where h.id = :id")
    Optional<Household> findLockedById(@Param("id") Long id);

    @Query("select h from Household h left join fetch h.apartment a left join fetch h.representative r where h.id = :id")
    Optional<Household> findDetailedById(@Param("id") Long id);

    @Query("select h from Household h join fetch h.apartment a left join fetch h.representative r where h.user.id = :userId and h.status = com.bluemoon.modules.household.entity.HouseholdStatus.ACTIVE")
    Optional<Household> findActiveByUserId(@Param("userId") Long userId);

    @Query("select h from Household h left join fetch h.apartment a left join fetch h.representative r where h.apartment.id = :apartmentId and h.status = com.bluemoon.modules.household.entity.HouseholdStatus.ACTIVE")
    Optional<Household> findActiveDetailedByApartmentId(@Param("apartmentId") Long apartmentId);

    @Query("select h from Household h left join fetch h.apartment a left join fetch h.representative r where h.apartment.id in :apartmentIds and h.status = com.bluemoon.modules.household.entity.HouseholdStatus.ACTIVE")
    List<Household> findActiveDetailedByApartmentIdIn(@Param("apartmentIds") Collection<Long> apartmentIds);

    @Query("select (count(h) > 0) from Household h where h.apartment.id = :apartmentId and h.status = com.bluemoon.modules.household.entity.HouseholdStatus.ACTIVE")
    boolean existsActiveByApartmentId(@Param("apartmentId") Long apartmentId);

    @Query(value = "select h from Household h left join fetch h.apartment a left join fetch h.representative r where "
            + "(:pattern is null or lower(h.code) like :pattern escape '!' "
            + "or lower(coalesce(a.code, '')) like :pattern escape '!' "
            + "or lower(coalesce(r.fullName, '')) like :pattern escape '!') "
            + "and (:status is null or h.status = :status) "
            + "and (:apartmentId is null or a.id = :apartmentId)",
            countQuery = "select count(h) from Household h left join h.apartment a left join h.representative r where "
            + "(:pattern is null or lower(h.code) like :pattern escape '!' "
            + "or lower(coalesce(a.code, '')) like :pattern escape '!' "
            + "or lower(coalesce(r.fullName, '')) like :pattern escape '!') "
            + "and (:status is null or h.status = :status) "
            + "and (:apartmentId is null or a.id = :apartmentId)")
    Page<Household> search(@Param("pattern") String pattern, @Param("status") HouseholdStatus status,
            @Param("apartmentId") Long apartmentId, @Param("unusedFilter") Long unusedFilter, Pageable pageable);
}
