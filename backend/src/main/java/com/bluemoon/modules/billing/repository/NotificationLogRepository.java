package com.bluemoon.modules.billing.repository;

import com.bluemoon.modules.billing.entity.NotificationLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {
    List<NotificationLog> findByInvoiceIdOrderBySentAtDesc(Long invoiceId);
    List<NotificationLog> findTop50ByOrderBySentAtDesc();
}
