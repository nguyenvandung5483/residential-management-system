package com.bluemoon.modules.invoice.service;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.invoice.dto.InvoiceResponse;
import com.bluemoon.modules.invoice.entity.*;
import com.bluemoon.modules.invoice.repository.*;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly=true)
public class InvoiceQueryService {
    private final InvoiceRepository invoices;
    private final InvoiceItemRepository items;
    private final UserRepository users;
    public InvoiceQueryService(InvoiceRepository invoices,InvoiceItemRepository items,UserRepository users) {
        this.invoices=invoices;this.items=items;this.users=users;
    }

    public PageResponse<InvoiceResponse> list(SessionUser actor,String q,Long periodId,Long apartmentId,
            Long householdId,String status,Boolean overdue,int page,int size,String sort) {
        Long ownerId=scope(actor);
        positive(periodId,"feePeriodId");positive(apartmentId,"apartmentId");positive(householdId,"householdId");
        var pattern=QueryUtils.toLikePattern(q,150,"q","Từ khóa tối đa 150 ký tự",false);
        var state=QueryUtils.parseEnum(status,InvoiceStatus.class,"status","Chỉ hỗ trợ UNPAID hoặc PAID");
        var pageable=QueryUtils.pageRequest(page,size,sort,Set.of("invoiceNo","issuedAt","totalAmount","status"));
        var today=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        var result=invoices.search(ownerId,pattern,periodId,apartmentId,householdId,state,overdue,today,pageable);
        var ids=result.getContent().stream().map(Invoice::getId).toList();
        var lines=ids.isEmpty()?Map.<Long,List<InvoiceItem>>of():items.findVisibleItems(ids,ownerId).stream()
                .collect(Collectors.groupingBy(x->x.getInvoice().getId()));
        return PageResponse.from(result.map(i->InvoiceResponse.from(i,lines.getOrDefault(i.getId(),List.of()),today)));
    }

    public InvoiceResponse detail(SessionUser actor,Long id) {
        Long ownerId=scope(actor);positive(id,"id");
        var invoice=invoices.findVisible(id,ownerId).orElseThrow(()->new BusinessException(HttpStatus.NOT_FOUND,
                "INVOICE_NOT_FOUND","Không tìm thấy hóa đơn",Map.of()));
        return InvoiceResponse.from(invoice,items.findVisibleItems(List.of(id),ownerId),LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")));
    }

    private Long scope(SessionUser actor) {
        if(actor==null)throw expired();
        var current=users.findById(actor.id()).orElseThrow(InvoiceQueryService::expired);
        if(!current.isActive() || current.getAuthVersion()!=actor.authVersion() || current.getRole()!=actor.role())throw expired();
        if(current.getRole()==Role.RESIDENT)return current.getId();
        if(current.getRole()==Role.ADMIN || current.getRole()==Role.STAFF)return null;
        throw new BusinessException(HttpStatus.FORBIDDEN,"FORBIDDEN","Không có quyền tra cứu hóa đơn",Map.of());
    }
    private static void positive(Long id,String field){if(id!=null && id<=0)throw QueryUtils.invalid(field,"ID phải lớn hơn 0");}
    private static BusinessException expired(){return new BusinessException(HttpStatus.UNAUTHORIZED,"UNAUTHENTICATED","Phiên đăng nhập không hợp lệ",Map.of());}
}
