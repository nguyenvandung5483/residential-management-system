package com.bluemoon.modules.fee.dto;
import java.time.*;
public record PeriodTimingResponse(String periodId,String revision,Instant actualStartedAt,LocalDate dueDate,
    LocalDate expectedEndDate,Instant actualEndedAt,boolean canEdit,boolean canEditDueDate,String blockedReason) {}
