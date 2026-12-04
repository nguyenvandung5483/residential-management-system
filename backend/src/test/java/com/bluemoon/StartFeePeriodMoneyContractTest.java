package com.bluemoon;

import com.bluemoon.modules.fee.dto.StartFeePeriodResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.Instant;
import static org.assertj.core.api.Assertions.*;

/** Serialization-only regression: no Spring context, datasource or migration. */
class StartFeePeriodMoneyContractTest {
    private final ObjectMapper mapper=new ObjectMapper().findAndRegisterModules();
    @Test void serializesBeyondJavaScriptIntegerPrecisionAsExactDecimalText()throws Exception {
        String amount="9999999999999999999999999";
        var response=new StartFeePeriodResponse("1",Instant.parse("2026-12-04T00:00:00Z"),10,0,new BigDecimal(amount));
        var json=mapper.readTree(mapper.writeValueAsString(response));
        assertThat(json.get("totalAmount").isTextual()).isTrue();
        assertThat(json.get("totalAmount").textValue()).isEqualTo(amount);
        assertThat(new BigDecimal(json.get("totalAmount").textValue())).isEqualByComparingTo(response.totalAmount());
    }
    @Test void standardAndZeroTotalsUseTheSameTextContract()throws Exception {
        for(String amount:new String[]{"0","960000"}) {
            var response=new StartFeePeriodResponse("1",Instant.parse("2026-12-04T00:00:00Z"),1,2,new BigDecimal(amount));
            var json=mapper.readTree(mapper.writeValueAsString(response));
            assertThat(json.get("totalAmount").isTextual()).isTrue();
            assertThat(json.get("totalAmount").textValue()).isEqualTo(amount);
            assertThat(json.get("invoiceCount").isIntegralNumber()).isTrue();
        }
    }
}
