package com.bluemoon.modules.apartment.repository;

import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.apartment.entity.ApartmentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface ApartmentRepository extends JpaRepository<Apartment, Long> {
    boolean existsByOwnerId(Long ownerId);
    boolean existsByCode(String code);
    boolean existsByCodeAndIdNot(String code, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Apartment a where a.id=:id")
    Optional<Apartment> findLockedById(@Param("id") Long id);

    @Query("select a from Apartment a where (:pattern is null or a.code like :pattern escape '!') "
            + "and (:floor is null or a.floor=:floor) and (:status is null or a.status=:status) "
            + "and (:ownerId is null or a.owner.id=:ownerId)")
    Page<Apartment> search(@Param("pattern") String pattern, @Param("floor") Integer floor,
            @Param("status") ApartmentStatus status, @Param("ownerId") Long ownerId, Pageable pageable);

    @Query(value = "select a from Apartment a left join fetch a.owner o where a.status = com.bluemoon.modules.apartment.entity.ApartmentStatus.ACTIVE "
            + "and not exists (select 1 from Household h where h.apartment = a) "
            + "and (:pattern is null or upper(a.code) like :pattern escape '!')",
            countQuery = "select count(a) from Apartment a where a.status = com.bluemoon.modules.apartment.entity.ApartmentStatus.ACTIVE "
            + "and not exists (select 1 from Household h where h.apartment = a) "
            + "and (:pattern is null or upper(a.code) like :pattern escape '!')")
    Page<Apartment> searchVacantActive(@Param("pattern") String pattern, Pageable pageable);
}
