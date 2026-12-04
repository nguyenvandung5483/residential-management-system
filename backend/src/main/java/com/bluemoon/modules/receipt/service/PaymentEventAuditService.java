package com.bluemoon.modules.receipt.service;
import com.bluemoon.modules.receipt.dto.QrCallbackRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
@Service public class PaymentEventAuditService {
 private final JdbcTemplate db;private final ObjectMapper json;
 public PaymentEventAuditService(JdbcTemplate db,ObjectMapper json){this.db=db;this.json=json;}
 @Transactional(propagation=Propagation.REQUIRES_NEW)
 public void record(Long transactionId,String channel,QrCallbackRequest p,boolean valid,String disposition){try{String payload=json.writeValueAsString(p);db.update("INSERT INTO payment_events(payment_transaction_id,payment_channel,provider_reference,source_transaction_id,event_id,amount,currency,provider_status,signature_valid,disposition,payload) VALUES(?,?,?,?,?,?,?,?,?,?,?)",transactionId,channel,p.providerReference(),p.sourceTransactionId(),p.eventId(),p.amount(),p.currency(),p.status(),valid,disposition,payload);}catch(Exception e){if(e instanceof org.springframework.dao.DuplicateKeyException)return;throw new IllegalStateException("Unable to persist payment event",e);}}
}
