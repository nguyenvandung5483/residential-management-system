package com.bluemoon;

import com.bluemoon.modules.fee.entity.FeeType;
import com.bluemoon.modules.fee.entity.PeriodFeeItem;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.assertThat;

class PeriodFeeNameTest {
    @Test void customNamesBelongToOnePeriodAndSurvivePriceUpdates() {
        var fee = new FeeType("EXTRA_FEE", "Phí khác", null);
        var first = new PeriodFeeItem(null, fee, new BigDecimal("100000"));
        var second = new PeriodFeeItem(null, fee, new BigDecimal("200000"));
        first.updateName("  Phí sửa chữa thang máy  ");
        first.updatePrice(new BigDecimal("150000"));
        assertThat(first.getFeeName()).isEqualTo("Phí sửa chữa thang máy");
        assertThat(second.getFeeName()).isEqualTo("Phí khác");
        assertThat(fee.getName()).isEqualTo("Phí khác");
        first.updateName(null);
        assertThat(first.getFeeName()).isEqualTo("Phí khác");
    }
}
