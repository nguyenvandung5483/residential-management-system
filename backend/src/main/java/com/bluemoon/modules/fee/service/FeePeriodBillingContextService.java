package com.bluemoon.modules.fee.service;
import com.bluemoon.modules.fee.dto.*;
import com.bluemoon.security.SessionUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

/** Internal contract only. Phase 10 exposes no start or invoice endpoint. */
@Service
public class FeePeriodBillingContextService {
    public record Context(PeriodTimingResponse timing,FeePeriodDetailResponse pricing) {}
    private final FeePeriodTimingService timing;private final FeePeriodPricingService pricing;
    public FeePeriodBillingContextService(FeePeriodTimingService timing,FeePeriodPricingService pricing){this.timing=timing;this.pricing=pricing;}
    @Transactional(propagation=Propagation.MANDATORY) public Context forIssuance(SessionUser actor,Long id){
        timing.requireReady(actor,id);var prices=pricing.lockForIssuance(actor,id);var started=timing.startForIssuance(actor,id);
        return new Context(timing.detail(actor,id),new FeePeriodDetailResponse(started,prices.items()));
    }
}
