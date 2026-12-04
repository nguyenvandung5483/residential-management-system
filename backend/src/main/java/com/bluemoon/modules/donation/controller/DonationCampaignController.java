package com.bluemoon.modules.donation.controller;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.donation.dto.*;
import com.bluemoon.modules.donation.service.DonationCampaignService;
import com.bluemoon.modules.receipt.dto.ReceiptResponse;
import com.bluemoon.security.SessionUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/donation-campaigns")
public class DonationCampaignController {
 private final DonationCampaignService service; public DonationCampaignController(DonationCampaignService s){service=s;}
 @GetMapping public PageResponse<CampaignResponse> list(@AuthenticationPrincipal SessionUser a,@RequestParam(required=false) String status,@RequestParam(defaultValue="") String q,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return service.list(a,status,q,page,size);}
 @PostMapping public CampaignResponse create(@AuthenticationPrincipal SessionUser a,@Valid @RequestBody CampaignRequest r){return service.create(a,r);}
 @PutMapping("/{id}") public CampaignResponse update(@AuthenticationPrincipal SessionUser a,@PathVariable long id,@Valid @RequestBody CampaignRequest r){return service.update(a,id,r);}
 @PostMapping("/{id}/close") public CampaignResponse close(@AuthenticationPrincipal SessionUser a,@PathVariable long id){return service.close(a,id);}
 @PostMapping("/{id}/donations") public ReceiptResponse donate(@AuthenticationPrincipal SessionUser a,@PathVariable long id,@Valid @RequestBody DonationRequest r){return service.donate(a,id,r);}
 @GetMapping("/{id}/statistics") public DonationStatistics statistics(@AuthenticationPrincipal SessionUser a,@PathVariable long id){return service.statistics(a,id);}
}
