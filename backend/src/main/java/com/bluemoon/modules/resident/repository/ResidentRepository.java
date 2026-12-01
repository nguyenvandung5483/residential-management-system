package com.bluemoon.modules.resident.repository;

import com.bluemoon.modules.resident.entity.Resident;
import com.bluemoon.modules.resident.entity.ResidentStatus;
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

public interface ResidentRepository extends JpaRepository<Resident, Long> {
    @Query("select r from Resident r where r.household.id=:householdId and r.relationship='HEAD' and r.status <> com.bluemoon.modules.resident.entity.ResidentStatus.MOVED_OUT")
    Optional<Resident> findHeadByHouseholdId(@Param("householdId") Long householdId);
    boolean existsByNationalId(String nationalId);
    boolean existsByNationalIdAndIdNot(String nationalId, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Resident r where r.id = :id")
    Optional<Resident> findLockedById(@Param("id") Long id);

    @Query("select r from Resident r left join fetch r.household h left join fetch h.apartment a left join fetch a.owner left join fetch h.representative where r.id = :id")
    Optional<Resident> findDetailedById(@Param("id") Long id);

    @Query("select r from Resident r where r.household.id = :householdId and r.status <> com.bluemoon.modules.resident.entity.ResidentStatus.MOVED_OUT order by r.id asc")
    List<Resident> findCurrentMembersByHouseholdId(@Param("householdId") Long householdId);

    @Query("select r.household.id, count(r) from Resident r where r.household.id in :householdIds and r.status <> com.bluemoon.modules.resident.entity.ResidentStatus.MOVED_OUT group by r.household.id")
    List<Object[]> countActiveByHouseholdIds(@Param("householdIds") Collection<Long> householdIds);

    @Query("select count(r) from Resident r where r.household.id = :householdId and r.status <> com.bluemoon.modules.resident.entity.ResidentStatus.MOVED_OUT")
    long countActiveByHouseholdId(@Param("householdId") Long householdId);

    @Query(value = "select r from Resident r left join fetch r.household h left join fetch h.apartment a left join fetch h.representative where "
            + "(:pattern is null or lower(r.fullName) like :pattern escape '!' "
            + "or lower(coalesce(r.phone, '')) like :pattern escape '!' "
            + "or lower(coalesce(r.nationalId, '')) like :pattern escape '!' "
            + "or lower(coalesce(h.code, '')) like :pattern escape '!' "
            + "or lower(coalesce(a.code, '')) like :pattern escape '!') "
            + "and (:apartmentId is null or a.id = :apartmentId) "
            + "and (:householdId is null or h.id = :householdId) "
            + "and (:status is null or r.status = :status) "
            + "and (:ownerId is null or a.owner.id = :ownerId)",
            countQuery = "select count(r) from Resident r left join r.household h left join h.apartment a where "
            + "(:pattern is null or lower(r.fullName) like :pattern escape '!' "
            + "or lower(coalesce(r.phone, '')) like :pattern escape '!' "
            + "or lower(coalesce(r.nationalId, '')) like :pattern escape '!' "
            + "or lower(coalesce(h.code, '')) like :pattern escape '!' "
            + "or lower(coalesce(a.code, '')) like :pattern escape '!') "
            + "and (:apartmentId is null or a.id = :apartmentId) "
            + "and (:householdId is null or h.id = :householdId) "
            + "and (:status is null or r.status = :status) "
            + "and (:ownerId is null or a.owner.id = :ownerId)")
    Page<Resident> search(@Param("pattern") String pattern, @Param("apartmentId") Long apartmentId,
            @Param("householdId") Long householdId, @Param("status") ResidentStatus status,
            @Param("ownerId") Long ownerId, Pageable pageable);
}
