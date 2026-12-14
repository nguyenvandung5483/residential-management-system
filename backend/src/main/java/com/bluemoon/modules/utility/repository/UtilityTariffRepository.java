package com.bluemoon.modules.utility.repository;

import com.bluemoon.modules.utility.entity.UtilityTariff;
import com.bluemoon.modules.utility.entity.UtilityType;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UtilityTariffRepository extends JpaRepository<UtilityTariff, Long> {
    @Query("select t from UtilityTariff t where t.utilityType = :type and t.active = true "
            + "and t.effectiveFrom <= :asOf and (t.effectiveTo is null or t.effectiveTo >= :asOf) "
            + "order by t.tierOrder asc, t.id asc")
    List<UtilityTariff> findEffective(@Param("type") UtilityType type, @Param("asOf") LocalDate asOf);

    List<UtilityTariff> findByUtilityTypeAndActiveTrueOrderByTierOrderAscIdAsc(UtilityType utilityType);

    List<UtilityTariff> findByActiveTrueOrderByUtilityTypeAscTierOrderAscIdAsc();
}
