package com.bluemoon.modules.apartment.repository;

import com.bluemoon.modules.apartment.entity.Apartment;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface ApartmentRepository extends JpaRepository<Apartment, Long> {
    @Query("select count(a) from Apartment a where exists (select 1 from Household h where h.apartment = a and h.status = com.bluemoon.modules.household.entity.HouseholdStatus.ACTIVE)")
    long countOccupied();
    boolean existsByCode(String code);
    boolean existsByCodeAndIdNot(String code, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Apartment a where a.id=:id")
    Optional<Apartment> findLockedById(@Param("id") Long id);

    @Query("select a from Apartment a where (:pattern is null or upper(a.code) like :pattern escape '!') "
            + "and (:floor is null or a.floor = :floor) "
            + "and (:occupied is null "
            + "or (:occupied = true and exists (select 1 from Household h where h.apartment = a and h.status = com.bluemoon.modules.household.entity.HouseholdStatus.ACTIVE)) "
            + "or (:occupied = false and not exists (select 1 from Household h where h.apartment = a and h.status = com.bluemoon.modules.household.entity.HouseholdStatus.ACTIVE))) "
            + "and (:residentUserId is null or exists (select 1 from Household h where h.apartment = a and h.user.id = :residentUserId and h.status = com.bluemoon.modules.household.entity.HouseholdStatus.ACTIVE))")
    Page<Apartment> search(@Param("pattern") String pattern, @Param("floor") Integer floor,
            @Param("occupied") Boolean occupied, @Param("residentUserId") Long residentUserId, Pageable pageable);

    @Query(value = "select a from Apartment a where not exists (select 1 from Household h where h.apartment = a and h.status = com.bluemoon.modules.household.entity.HouseholdStatus.ACTIVE) "
            + "and (:pattern is null or upper(a.code) like :pattern escape '!')",
            countQuery = "select count(a) from Apartment a where not exists (select 1 from Household h where h.apartment = a and h.status = com.bluemoon.modules.household.entity.HouseholdStatus.ACTIVE) "
            + "and (:pattern is null or upper(a.code) like :pattern escape '!')")
    Page<Apartment> searchVacant(@Param("pattern") String pattern, Pageable pageable);
}
