package com.bluemoon.modules.billing.repository;

import com.bluemoon.modules.billing.entity.Payment;
import com.bluemoon.modules.billing.entity.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

@org.springframework.data.repository.NoRepositoryBean
public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findByInvoiceIdOrderByCreatedAtDesc(Long invoiceId);
    boolean existsByTransactionRefAndStatus(String transactionRef, PaymentStatus status);
}
