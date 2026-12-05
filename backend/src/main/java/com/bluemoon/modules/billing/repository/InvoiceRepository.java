package com.bluemoon.modules.billing.repository;

import com.bluemoon.modules.billing.entity.Invoice;
import com.bluemoon.modules.billing.entity.InvoiceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

@org.springframework.data.repository.NoRepositoryBean
public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
    @EntityGraph(attributePaths = {"feePeriod", "household", "household.user", "apartment"})
    Optional<Invoice> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"feePeriod", "household", "household.user", "apartment"})
    Optional<Invoice> findByPaymentCode(String paymentCode);

    boolean existsByFeePeriodIdAndHouseholdId(Long feePeriodId, Long householdId);

    @EntityGraph(attributePaths = {"feePeriod", "household", "household.user", "apartment"})
    @Query("SELECT i FROM Invoice i LEFT JOIN i.household.user u WHERE (:periodId IS NULL OR i.feePeriod.id = :periodId) " +
           "AND (:status IS NULL OR i.status = :status) " +
           "AND (:q = '' OR LOCATE(:q, LOWER(i.paymentCode)) > 0 OR LOCATE(:q, LOWER(i.apartment.code)) > 0 OR LOCATE(:q, LOWER(u.fullName)) > 0) " +
           "ORDER BY i.issuedAt DESC, i.id DESC")
    Page<Invoice> searchInvoices(@Param("periodId") Long periodId,
                                 @Param("status") InvoiceStatus status,
                                 @Param("q") String q,
                                 Pageable pageable);

    @EntityGraph(attributePaths = {"feePeriod", "household", "household.user", "apartment"})
    List<Invoice> findByHouseholdIdOrderByIssuedAtDescIdDesc(Long householdId);
}
