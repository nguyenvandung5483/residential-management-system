package com.bluemoon.modules.receipt.repository;

import com.bluemoon.modules.receipt.entity.PaymentMethod;
import com.bluemoon.modules.receipt.entity.Receipt;
import com.bluemoon.modules.receipt.entity.ReceiptType;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReceiptRepository extends JpaRepository<Receipt, Long> {
    public interface DonationStatisticsRow {
        Number getTotalAmount();
        long getHouseholdCount();
        long getReceiptCount();
    }

    boolean existsByRequestId(String requestId);
    boolean existsByPaymentChannelAndSourceTransactionId(String paymentChannel, String sourceTransactionId);
    @Query("select coalesce(sum(r.amount), 0) as totalAmount, "
            + "count(distinct r.household.id) as householdCount, "
            + "count(r) as receiptCount "
            + "from Receipt r "
            + "where r.receiptType = com.bluemoon.modules.receipt.entity.ReceiptType.DONATION "
            + "and r.donationCampaignId = :campaignId")
    DonationStatisticsRow donationStatistics(@Param("campaignId") Long campaignId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Receipt r where r.invoiceId = :invoiceId")
    Optional<Receipt> findLockedByInvoiceId(@Param("invoiceId") Long invoiceId);

    boolean existsByInvoiceId(Long invoiceId);

    boolean existsByReceiptCode(String receiptCode);

    @Query("select r from Receipt r "
            + "left join fetch r.payerUser "
            + "left join fetch r.confirmedBy "
            + "where r.id = :id")
    Optional<Receipt> findDetailedById(@Param("id") Long id);

    @Query(value = "select r from Receipt r "
            + "left join fetch r.payerUser pu "
            + "left join fetch r.confirmedBy cb "
            + "where (:payerUserId is null or pu.id = :payerUserId) "
            + "and (:paidFrom is null or r.paidAt >= :paidFrom) "
            + "and (:paidToExclusive is null or r.paidAt < :paidToExclusive) "
            + "and (:receiptType is null or r.receiptType = :receiptType) "
            + "and (:paymentMethod is null or r.paymentMethod = :paymentMethod) "
            + "and (:householdId is null or r.household.id = :householdId) "
            + "and (:donationCampaignId is null or r.donationCampaignId = :donationCampaignId) "
            + "and (:invoiceId is null or r.invoiceId = :invoiceId) "
            + "and (:pattern is null or lower(r.receiptCode) like :pattern escape '!' "
            + "or lower(r.apartmentCodeSnapshot) like :pattern escape '!' "
            + "or lower(r.payerNameSnapshot) like :pattern escape '!' "
            + "or lower(r.titleSnapshot) like :pattern escape '!')",
            countQuery = "select count(r) from Receipt r "
            + "left join r.payerUser pu "
            + "where (:payerUserId is null or pu.id = :payerUserId) "
            + "and (:paidFrom is null or r.paidAt >= :paidFrom) "
            + "and (:paidToExclusive is null or r.paidAt < :paidToExclusive) "
            + "and (:receiptType is null or r.receiptType = :receiptType) "
            + "and (:paymentMethod is null or r.paymentMethod = :paymentMethod) "
            + "and (:householdId is null or r.household.id = :householdId) "
            + "and (:donationCampaignId is null or r.donationCampaignId = :donationCampaignId) "
            + "and (:invoiceId is null or r.invoiceId = :invoiceId) "
            + "and (:pattern is null or lower(r.receiptCode) like :pattern escape '!' "
            + "or lower(r.apartmentCodeSnapshot) like :pattern escape '!' "
            + "or lower(r.payerNameSnapshot) like :pattern escape '!' "
            + "or lower(r.titleSnapshot) like :pattern escape '!')")
    Page<Receipt> search(
            @Param("payerUserId") Long payerUserId,
            @Param("paidFrom") Instant paidFrom,
            @Param("paidToExclusive") Instant paidToExclusive,
            @Param("receiptType") ReceiptType receiptType,
            @Param("paymentMethod") PaymentMethod paymentMethod,
            @Param("householdId") Long householdId,
            @Param("donationCampaignId") Long donationCampaignId,
            @Param("invoiceId") Long invoiceId,
            @Param("pattern") String pattern,
            Pageable pageable);
}
