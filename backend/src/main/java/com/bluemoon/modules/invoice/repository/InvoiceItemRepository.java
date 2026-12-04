package com.bluemoon.modules.invoice.repository;

import com.bluemoon.modules.invoice.entity.InvoiceItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvoiceItemRepository extends JpaRepository<InvoiceItem, Long> {
    List<InvoiceItem> findByInvoiceIdOrderByIdAsc(Long invoiceId);

    @Query("select x from InvoiceItem x where x.invoice.id in :ids and (:ownerId is null or x.invoice.responsibleUser.id=:ownerId) order by x.invoice.id,x.id")
    List<InvoiceItem> findVisibleItems(@Param("ids") List<Long> ids,@Param("ownerId") Long ownerId);
}
