package com.bluemoon.modules.donation.dto;
import com.bluemoon.modules.donation.entity.DonationCampaign;
import java.time.*;
public record CampaignResponse(Long id,String code,String name,String purpose,LocalDate startsOn,LocalDate endsOn,String status,long revision,Instant createdAt) {
 public static CampaignResponse from(DonationCampaign c){return new CampaignResponse(c.getId(),c.getCode(),c.getName(),c.getPurpose(),c.getStartsOn(),c.getEndsOn(),c.getStatus().name(),c.getRevision(),c.getCreatedAt());}
}
