package com.bluemoon.modules.receipt.repository;

import com.bluemoon.modules.receipt.entity.Receipt;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import java.util.Optional;

public interface ReceiptRepository extends JpaRepository<Receipt, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Receipt r where r.invoiceId=:invoiceId")
    Optional<Receipt> findLockedByInvoiceId(Long invoiceId);

    boolean existsByRequestId(String requestId);
    boolean existsByPaymentChannelAndSourceTransactionId(String paymentChannel, String sourceTransactionId);
}
