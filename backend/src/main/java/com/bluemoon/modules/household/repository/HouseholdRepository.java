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
    Optional<Household> findByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Household h where h.user.id=:userId")
    Optional<Household> findLockedByUserId(@Param("userId") Long userId);
    boolean existsByApartmentId(Long apartmentId);
    boolean existsByCode(String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Household h where h.id = :id")
    Optional<Household> findLockedById(@Param("id") Long id);

    @Query("select h from Household h left join fetch h.apartment a left join fetch a.owner left join fetch h.representative r where h.id = :id")
    Optional<Household> findDetailedById(@Param("id") Long id);

    @Query("select h from Household h left join fetch h.apartment a left join fetch h.representative r where h.apartment.id = :apartmentId")
    Optional<Household> findDetailedByApartmentId(@Param("apartmentId") Long apartmentId);

    @Query("select h from Household h left join fetch h.apartment a left join fetch h.representative r where h.apartment.id in :apartmentIds")
    List<Household> findDetailedByApartmentIdIn(@Param("apartmentIds") Collection<Long> apartmentIds);

    @Query(value = "select h from Household h left join fetch h.apartment a left join fetch h.representative r where "
            + "(:pattern is null or lower(h.code) like :pattern escape '!' "
            + "or lower(coalesce(a.code, '')) like :pattern escape '!' "
            + "or lower(coalesce(r.fullName, '')) like :pattern escape '!') "
            + "and (:status is null or h.status = :status) "
            + "and (:apartmentId is null or a.id = :apartmentId) "
            + "and (:ownerId is null or a.owner.id = :ownerId)",
            countQuery = "select count(h) from Household h left join h.apartment a left join h.representative r where "
            + "(:pattern is null or lower(h.code) like :pattern escape '!' "
            + "or lower(coalesce(a.code, '')) like :pattern escape '!' "
            + "or lower(coalesce(r.fullName, '')) like :pattern escape '!') "
            + "and (:status is null or h.status = :status) "
            + "and (:apartmentId is null or a.id = :apartmentId) "
            + "and (:ownerId is null or a.owner.id = :ownerId)")
    Page<Household> search(@Param("pattern") String pattern, @Param("status") HouseholdStatus status,
            @Param("apartmentId") Long apartmentId, @Param("ownerId") Long ownerId, Pageable pageable);
}
