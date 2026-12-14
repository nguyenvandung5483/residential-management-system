package com.bluemoon;
import com.bluemoon.modules.receipt.dto.QrCallbackRequest;
import com.bluemoon.modules.receipt.service.PaymentSignature;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
class QrPaymentSignatureTest {
 private static final String SECRET="mock-callback-test-secret-2026";
 @Test void acceptsValidHmacAndRejectsAlteredMoney(){var body=new QrCallbackRequest("event-1","ref-1","bank-1",new BigDecimal("120000"),"VND","SUCCESS");String signature=PaymentSignature.sign(body,SECRET);assertThat(PaymentSignature.verify(body,SECRET,signature)).isTrue();var changed=new QrCallbackRequest("event-1","ref-1","bank-1",new BigDecimal("120001"),"VND","SUCCESS");assertThat(PaymentSignature.verify(changed,SECRET,signature)).isFalse();}
 @Test void rejectsAbsentMalformedAndWrongSecretSignatures(){var body=new QrCallbackRequest("event-1","ref-1","bank-1",BigDecimal.ONE,"VND","SUCCESS");assertThat(PaymentSignature.verify(body,SECRET,null)).isFalse();assertThat(PaymentSignature.verify(body,SECRET,"xyz")).isFalse();assertThat(PaymentSignature.verify(body,"other-secret",PaymentSignature.sign(body,SECRET))).isFalse();}
}
