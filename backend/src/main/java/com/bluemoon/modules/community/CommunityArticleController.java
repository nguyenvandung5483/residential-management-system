package com.bluemoon.modules.community;

import com.bluemoon.security.SessionUser;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import static com.bluemoon.modules.community.CommunityArticleService.*;

@RestController
@RequestMapping("/api/community-articles")
public class CommunityArticleController {
    private final CommunityArticleService service;
    private final com.bluemoon.modules.billing.service.ArticleDonationService contributions;
    public CommunityArticleController(CommunityArticleService service, com.bluemoon.modules.billing.service.ArticleDonationService contributions) { this.service=service; this.contributions=contributions; }
    @GetMapping public List<ArticleResponse> list(@AuthenticationPrincipal SessionUser actor,@RequestParam(defaultValue="false") boolean includeHidden) { return service.list(actor,includeHidden); }
    @GetMapping("/{id}") public ArticleResponse get(@AuthenticationPrincipal SessionUser actor,@PathVariable String id) { return service.get(actor,id); }
    @GetMapping("/{id}/donations") public List<com.bluemoon.modules.billing.service.SePayPollingService.DonationTransactionDto> contributions(@AuthenticationPrincipal SessionUser actor,@PathVariable String id) { service.get(actor,id); return contributions.forArticle(id); }
    @PostMapping public ArticleResponse create(@AuthenticationPrincipal SessionUser actor,@Valid @RequestBody ArticleRequest request) { return service.create(actor,request); }
    @PutMapping("/{id}") public ArticleResponse update(@AuthenticationPrincipal SessionUser actor,@PathVariable String id,@Valid @RequestBody ArticleRequest request) { return service.update(actor,id,request); }
    @PostMapping("/import") public Map<String,Integer> importArticles(@AuthenticationPrincipal SessionUser actor,@Valid @RequestBody List<@Valid ArticleRequest> requests) { return Map.of("imported",service.importArticles(actor,requests)); }
    @PatchMapping("/{id}/visibility") public ArticleResponse visibility(@AuthenticationPrincipal SessionUser actor,@PathVariable String id,@Valid @RequestBody Visibility request) { return service.visibility(actor,id,request); }
    @DeleteMapping("/{id}") @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal SessionUser actor,@PathVariable String id,@RequestParam Long revision) { service.delete(actor,id,revision); }
}
