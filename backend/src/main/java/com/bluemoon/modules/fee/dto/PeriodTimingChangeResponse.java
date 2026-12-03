package com.bluemoon.modules.fee.dto;

import com.bluemoon.modules.fee.entity.FeePeriodTimingChange;
import java.time.*;

public record PeriodTimingChangeResponse(String id,String revision,LocalDate previousEndDate,LocalDate newEndDate,
    String reason,String changedBy,String changedByName,Instant changedAt,LocalDate previousDueDate,LocalDate newDueDate) {
    public static PeriodTimingChangeResponse from(FeePeriodTimingChange c) {
        return new PeriodTimingChangeResponse(c.getId().toString(),Long.toString(c.getRevision()),c.getPreviousEndDate(),c.getNewEndDate(),c.getReason(),c.getChangedBy().getId().toString(),c.getChangedBy().getFullName(),c.getChangedAt(),c.getPreviousDueDate(),c.getNewDueDate());
    }
}
