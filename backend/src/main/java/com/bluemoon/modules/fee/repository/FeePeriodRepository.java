package com.bluemoon.modules.fee.repository;

import com.bluemoon.modules.fee.entity.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface FeePeriodRepository extends JpaRepository<FeePeriod, Long> {
    boolean existsByYearAndMonth(int year, int month);
    boolean existsByYearAndMonthAndPeriodType(int year, int month, FeePeriodType periodType);
    boolean existsByYearAndMonthAndNameIgnoreCase(int year, int month, String name);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from FeePeriod p where p.id=:id")
    Optional<FeePeriod> findLockedById(@Param("id") Long id);

    @Query("select p from FeePeriod p where (:year is null or p.year=:year) and (:month is null or p.month=:month) "
            + "and (:status is null or p.status=:status) "
            + "and (:periodType is null or p.periodType=:periodType) "
            + "and (:state is null or (:state='ENDED' and p.status=com.bluemoon.modules.fee.entity.FeePeriodStatus.CLOSED) or (:state='NOT_STARTED' and p.status=com.bluemoon.modules.fee.entity.FeePeriodStatus.OPEN and p.pricingLockedAt is null) or (:state='COLLECTING' and p.status=com.bluemoon.modules.fee.entity.FeePeriodStatus.OPEN and p.pricingLockedAt is not null and p.collectionPaused=false) or (:state='PAUSED' and p.status=com.bluemoon.modules.fee.entity.FeePeriodStatus.OPEN and p.collectionPaused=true)) "
            + "and (:pattern is null or p.name like :pattern escape '!' or cast(p.year as string) like :pattern escape '!' "
            + "or concat(case when p.month<10 then '0' else '' end, cast(p.month as string), '/', cast(p.year as string)) like :pattern escape '!' "
            + "or concat(cast(p.year as string), '-', case when p.month<10 then '0' else '' end, cast(p.month as string)) like :pattern escape '!')")
    Page<FeePeriod> search(@Param("pattern") String pattern, @Param("year") Integer year, @Param("month") Integer month,
            @Param("status") FeePeriodStatus status,@Param("state") String state, @Param("periodType") FeePeriodType periodType, Pageable pageable);
    interface Counts { long getTotal();long getNotStarted();long getCollecting();long getEnded();long getPaused(); }
    @Query(value="select count(*) total,coalesce(sum(status='OPEN' and pricing_locked_at is null),0) notStarted,coalesce(sum(status='OPEN' and pricing_locked_at is not null and collection_paused=0),0) collecting,coalesce(sum(status='OPEN' and collection_paused=1),0) paused,coalesce(sum(status='CLOSED'),0) ended from fee_periods",nativeQuery=true)
    Counts statistics();
}
