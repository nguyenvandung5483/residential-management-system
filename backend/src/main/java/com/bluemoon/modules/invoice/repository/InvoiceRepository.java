package com.bluemoon.modules.invoice.repository;

import com.bluemoon.modules.invoice.entity.Invoice;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.bluemoon.modules.invoice.entity.InvoiceStatus;
import java.time.LocalDate;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.id = :id")
    Optional<Invoice> findLockedForSettlement(@Param("id") Long id);

    // Fetch only a to-one association here: collection fetching would corrupt pagination.
    @Query(value="""
        select i from Invoice i join fetch i.feePeriod p
        where (:ownerId is null or i.responsibleUser.id=:ownerId)
          and (:pattern is null or lower(i.invoiceNo) like :pattern escape '!'
               or lower(i.apartmentCodeSnapshot) like :pattern escape '!'
               or lower(i.payerNameSnapshot) like :pattern escape '!')
          and (:periodId is null or p.id=:periodId)
          and (:apartmentId is null or i.apartment.id=:apartmentId)
          and (:householdId is null or i.household.id=:householdId)
          and (:status is null or i.status=:status)
          and (:overdue is null
               or (:overdue=true and i.status=com.bluemoon.modules.invoice.entity.InvoiceStatus.UNPAID and p.dueDate<:today)
               or (:overdue=false and (i.status=com.bluemoon.modules.invoice.entity.InvoiceStatus.PAID or p.dueDate is null or p.dueDate>=:today)))
        """,countQuery="""
        select count(i) from Invoice i join i.feePeriod p
        where (:ownerId is null or i.responsibleUser.id=:ownerId)
          and (:pattern is null or lower(i.invoiceNo) like :pattern escape '!'
               or lower(i.apartmentCodeSnapshot) like :pattern escape '!'
               or lower(i.payerNameSnapshot) like :pattern escape '!')
          and (:periodId is null or p.id=:periodId)
          and (:apartmentId is null or i.apartment.id=:apartmentId)
          and (:householdId is null or i.household.id=:householdId)
          and (:status is null or i.status=:status)
          and (:overdue is null
               or (:overdue=true and i.status=com.bluemoon.modules.invoice.entity.InvoiceStatus.UNPAID and p.dueDate<:today)
               or (:overdue=false and (i.status=com.bluemoon.modules.invoice.entity.InvoiceStatus.PAID or p.dueDate is null or p.dueDate>=:today)))
        """)
    Page<Invoice> search(@Param("ownerId") Long ownerId,@Param("pattern") String pattern,
            @Param("periodId") Long periodId,@Param("apartmentId") Long apartmentId,@Param("householdId") Long householdId,
            @Param("status") InvoiceStatus status,@Param("overdue") Boolean overdue,@Param("today") LocalDate today,Pageable page);

    @Query("select i from Invoice i join fetch i.feePeriod where i.id=:id and (:ownerId is null or i.responsibleUser.id=:ownerId)")
    Optional<Invoice> findVisible(@Param("id") Long id,@Param("ownerId") Long ownerId);
    Optional<Invoice> findByInvoiceNo(String invoiceNo);
    Optional<Invoice> findByApartmentIdAndFeePeriodId(Long apartmentId, Long feePeriodId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.household.id=:householdId and i.feePeriod.id=:periodId")
    Optional<Invoice> findExistingHouseholdForIssuance(@Param("householdId") Long householdId,@Param("periodId") Long periodId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.apartment.id = :apartmentId and i.feePeriod.id = :periodId")
    Optional<Invoice> findExistingForIssuance(@Param("apartmentId") Long apartmentId, @Param("periodId") Long periodId);
}
