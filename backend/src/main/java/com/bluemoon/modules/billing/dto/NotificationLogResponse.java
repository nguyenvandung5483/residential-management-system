package com.bluemoon.modules.billing.dto;

import com.bluemoon.modules.billing.entity.NotificationStatus;
import com.bluemoon.modules.billing.entity.NotificationType;
import java.time.Instant;

public record NotificationLogResponse(
        Long id,
        Long invoiceId,
        String recipientEmail,
        NotificationType notificationType,
        String subject,
        NotificationStatus status,
        String errorMessage,
        Instant sentAt
) {}
