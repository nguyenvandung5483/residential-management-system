package com.bluemoon.modules.fee.repository;

import com.bluemoon.modules.fee.entity.PeriodFeeItem;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface PeriodFeeItemRepository extends JpaRepository<PeriodFeeItem, Long> {
    boolean existsByPeriodIdAndFeeTypeId(Long periodId, Long feeTypeId);
    @Query("select i from PeriodFeeItem i join fetch i.feeType where i.period.id=:periodId and i.feeType.id=:feeTypeId")
    Optional<PeriodFeeItem> findItem(@Param("periodId") Long periodId, @Param("feeTypeId") Long feeTypeId);
    @Query("select i from PeriodFeeItem i join fetch i.feeType f where i.period.id=:periodId and i.applicable=true order by f.code, i.id")
    List<PeriodFeeItem> findItems(@Param("periodId") Long periodId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from PeriodFeeItem i where i.period.id=:periodId and i.applicable=true order by i.feeType.id")
    List<PeriodFeeItem> findLockedItems(@Param("periodId") Long periodId);
    @Query("select i from PeriodFeeItem i join fetch i.feeType where i.period.id in :ids")
    List<PeriodFeeItem> findConfiguration(@Param("ids") java.util.Collection<Long> ids);
}
