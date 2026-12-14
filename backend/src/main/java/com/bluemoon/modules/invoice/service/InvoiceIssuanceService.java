package com.bluemoon.modules.invoice.service;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.fee.entity.*;
import com.bluemoon.modules.fee.service.FeePeriodBillingContextService;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.invoice.entity.*;
import com.bluemoon.modules.invoice.repository.*;
import com.bluemoon.modules.user.entity.UserAccount;
import com.bluemoon.security.SessionUser;
import jakarta.persistence.EntityManager;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Internal issuance boundary. The controlled caller owns commit/rollback; no HTTP entry point. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class InvoiceIssuanceService {
    private final FeePeriodBillingContextService contexts;
    private final InvoiceCalculationService calculator;
    private final InvoiceRepository invoices;
    private final InvoiceItemRepository items;
    private final EntityManager em;

    public InvoiceIssuanceService(FeePeriodBillingContextService contexts, InvoiceCalculationService calculator,
            InvoiceRepository invoices, InvoiceItemRepository items, EntityManager em) {
        this.contexts=contexts;this.calculator=calculator;this.invoices=invoices;this.items=items;this.em=em;
    }

    /** Empty means vacant at the fixed cutoff. Existing invoices are returned unchanged. */
    public Optional<Invoice> issueApartment(SessionUser actor, Long periodId, Long apartmentId) {
        var p=em.find(FeePeriod.class,periodId);
        if(p!=null && p.isHouseholdMonthlyBilling())
            throw new BusinessException(HttpStatus.CONFLICT,"MONTHLY_BULK_ISSUANCE_REQUIRED","Use the atomic period start workflow for monthly household invoices",Map.of());
        var context=contexts.forIssuance(actor,periodId);
        return issue(actor,periodId,apartmentId,context.timing().actualStartedAt(),Instant.now().truncatedTo(ChronoUnit.MICROS));
    }

    /** One transaction for the entire period, including pricing lock and initial start timestamp. */
    public List<Invoice> issuePeriod(SessionUser actor, Long periodId) {
        var context=contexts.forIssuance(actor,periodId);
        var periodEntity=em.find(FeePeriod.class,periodId);
        if(periodEntity!=null && periodEntity.getPeriodType()==FeePeriodType.UTILITY) {
            return List.copyOf(em.createQuery("select i from Invoice i where i.feePeriod.id=:pid order by i.id",Invoice.class)
                    .setParameter("pid",periodId)
                    .setLockMode(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
                    .getResultList());
        }
        Instant issuedAt=Instant.now().truncatedTo(ChronoUnit.MICROS);
        var result=new ArrayList<Invoice>();
        // Include historical/vacant apartments: the resolver decides occupancy at the cutoff.
        var apartmentIds=em.createQuery("select a.id from Apartment a order by a.id",Long.class).getResultList();
        boolean monthly=periodEntity.isHouseholdMonthlyBilling();
        for(Long apartmentId:apartmentIds) {
            if(!monthly)issue(actor,periodId,apartmentId,context.timing().actualStartedAt(),issuedAt).ifPresent(result::add);
            else {
                for(var d:calculator.calculateHouseholdsForIssuance(actor,periodId,apartmentId,context.timing().actualStartedAt()))
                    result.add(persist(actor,periodId,d,issuedAt));
            }
        }
        return List.copyOf(result);
    }

    private Optional<Invoice> issue(SessionUser actor,Long periodId,Long apartmentId,Instant cutoff,Instant issuedAt) {
        // Current locking read, even if the outer MySQL transaction already has a read snapshot.
        // The exclusive period-row lock acquired by contexts serializes single and bulk issuance
        // with the existing pricing/configuration/close workflows until the caller commits.
        var existing=invoices.findExistingForIssuance(apartmentId,periodId);
        if(existing.isPresent()) {
            var inv=existing.get();
            em.refresh(inv, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
            if(inv.getStatus()!=InvoiceStatus.UNPAID) return existing;
            var existingLines=items.findLockedByInvoiceId(inv.getId());
            boolean hasNonMeter=existingLines.stream().anyMatch(x->x.getCalculationMethodSnapshot()!=CalculationMethod.BY_METER);
            if(hasNonMeter) return existing;
        }
        var calculated=calculator.calculateForIssuance(actor,periodId,apartmentId,cutoff);
        if(calculated.isEmpty()) return existing;
        return Optional.of(persist(actor,periodId,calculated.orElseThrow(),issuedAt));
    }
    private Invoice persist(SessionUser actor,Long periodId,com.bluemoon.modules.invoice.dto.InvoiceCalculationDraft d,Instant issuedAt) {
        var existing=invoices.findExistingHouseholdForIssuance(d.householdId(),periodId);
        if(existing.isPresent()) {
            var inv=existing.get();
            em.refresh(inv, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
            if(inv.getStatus()!=InvoiceStatus.UNPAID) return inv;
            var existingLines=items.findLockedByInvoiceId(inv.getId());
            var presentFeeIds=new HashSet<Long>();
            for(var x:existingLines) presentFeeIds.add(x.getFeeType().getId());
            boolean added=false;
            for(var line:d.items()) {
                if(!presentFeeIds.contains(line.feeTypeId())) {
                    var item=new InvoiceItem(inv,em.getReference(FeeType.class,line.feeTypeId()),
                        line.feeNameSnapshot(),line.unitSnapshot(),line.areaSnapshot(),line.unitPriceSnapshot(),line.amount(),
                        line.calculationMethodSnapshot(),line.quantitySnapshot());
                    item.snapshotVehicles(line.vehiclesSnapshot());
                    items.save(item);
                    added=true;
                }
            }
            if(added) {
                items.flush();
                BigDecimal updatedTotal=items.findByInvoiceIdOrderByIdAsc(inv.getId()).stream()
                    .map(InvoiceItem::getAmount).reduce(BigDecimal.ZERO,BigDecimal::add);
                inv.recalculateTotal(updatedTotal);
                invoices.saveAndFlush(inv);
            }
            return inv;
        }
        BigDecimal sum=d.items().stream().map(x->x.amount()).reduce(BigDecimal.ZERO,BigDecimal::add);
        if(d.items().isEmpty() || sum.compareTo(d.totalAmount())!=0)
            throw new BusinessException(HttpStatus.CONFLICT,"INVOICE_TOTAL_INVALID","Invoice must contain lines matching its total",Map.of());
        var invoice=invoices.save(new Invoice("INV-"+UUID.randomUUID(),em.getReference(Apartment.class,d.apartmentId()),
                em.getReference(Household.class,d.householdId()),em.getReference(FeePeriod.class,periodId),
                em.getReference(UserAccount.class,d.responsibleUserId()),d.apartmentCodeSnapshot(),d.apartmentAreaSnapshot(),
                d.payerNameSnapshot(),d.totalAmount(),em.getReference(UserAccount.class,actor.id()),issuedAt));
        for(var line:d.items()) {
            var item=new InvoiceItem(invoice,em.getReference(FeeType.class,line.feeTypeId()),
                line.feeNameSnapshot(),line.unitSnapshot(),line.areaSnapshot(),line.unitPriceSnapshot(),line.amount(),
                line.calculationMethodSnapshot(),line.quantitySnapshot());
            item.snapshotVehicles(line.vehiclesSnapshot());items.save(item);
        }
        items.flush();
        return invoice;
    }
}
