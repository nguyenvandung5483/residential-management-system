package com.bluemoon.modules.utility.repository;

import com.bluemoon.modules.utility.entity.UtilityMeterReading;
import com.bluemoon.modules.utility.entity.UtilityType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UtilityMeterReadingRepository extends JpaRepository<UtilityMeterReading, Long> {
    Optional<UtilityMeterReading> findByFeePeriodIdAndApartmentIdAndUtilityType(
            Long feePeriodId, Long apartmentId, UtilityType utilityType);

    long countByFeePeriodId(Long feePeriodId);

    @Query("select r.feePeriod.id, count(r) from UtilityMeterReading r where r.feePeriod.id in :ids group by r.feePeriod.id")
    List<Object[]> countByPeriodIds(@Param("ids") Collection<Long> ids);

    @Query("select r from UtilityMeterReading r join fetch r.apartment a join fetch r.household h "
            + "where r.feePeriod.id = :periodId order by a.code asc, r.utilityType asc")
    List<UtilityMeterReading> findAllForPeriod(@Param("periodId") Long periodId);

    @Query("select r from UtilityMeterReading r join fetch r.feePeriod p "
            + "where (p.year * 12 + p.month) < :targetMonthIndex "
            + "or ((p.year * 12 + p.month) = :targetMonthIndex and p.id < :targetPeriodId) "
            + "order by r.apartment.id asc, r.utilityType asc, p.year desc, p.month desc, p.id desc, r.id desc")
    List<UtilityMeterReading> findPriorReadings(
            @Param("targetMonthIndex") int targetMonthIndex,
            @Param("targetPeriodId") Long targetPeriodId);
}
