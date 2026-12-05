package com.bluemoon.modules.receipt.service;
import com.bluemoon.modules.receipt.dto.QrCallbackRequest;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
public final class PaymentSignature {
 private PaymentSignature(){}
 public static String sign(QrCallbackRequest p,String secret){try{Mac m=Mac.getInstance("HmacSHA256");m.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));return HexFormat.of().formatHex(m.doFinal(canonical(p).getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}}
 public static boolean verify(QrCallbackRequest p,String secret,String signature){if(signature==null||!signature.matches("[A-Fa-f0-9]{64}"))return false;return MessageDigest.isEqual(sign(p,secret).getBytes(StandardCharsets.US_ASCII),signature.toLowerCase().getBytes(StandardCharsets.US_ASCII));}
 private static String canonical(QrCallbackRequest p){return p.eventId()+"\n"+p.providerReference()+"\n"+p.sourceTransactionId()+"\n"+p.amount().toPlainString()+"\n"+p.currency()+"\n"+p.status();}
}
