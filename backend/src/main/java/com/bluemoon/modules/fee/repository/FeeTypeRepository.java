package com.bluemoon.modules.fee.repository;

import com.bluemoon.modules.fee.entity.FeeType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface FeeTypeRepository extends JpaRepository<FeeType, Long> {
    Optional<FeeType> findByCode(String code);
    boolean existsByCode(String code);
    boolean existsByName(String name);
    boolean existsByNameAndIdNot(String name, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from FeeType f where f.id=:id")
    Optional<FeeType> findLockedById(@Param("id") Long id);

    @Query("select f from FeeType f where (:pattern is null or lower(f.code) like :pattern escape '!' "
            + "or lower(f.name) like :pattern escape '!' or lower(f.description) like :pattern escape '!') "
            + "and f.code <> 'INTERNET' and (:code is null or f.code=:code) and (:active is null or f.active=:active)")
    Page<FeeType> search(@Param("pattern") String pattern, @Param("code") String code,
            @Param("active") Boolean active, Pageable pageable);
}
