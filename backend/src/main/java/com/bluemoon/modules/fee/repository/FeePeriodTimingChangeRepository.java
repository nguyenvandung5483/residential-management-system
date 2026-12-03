package com.bluemoon.modules.fee.repository;

import com.bluemoon.modules.fee.entity.FeePeriodTimingChange;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.*;

public interface FeePeriodTimingChangeRepository extends JpaRepository<FeePeriodTimingChange,Long> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths="changedBy")
    Page<FeePeriodTimingChange> findByPeriodId(Long periodId,Pageable page);
}
