package com.bluemoon.modules.vehicle.controller;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.vehicle.dto.VehicleResponse;
import com.bluemoon.modules.vehicle.service.VehicleService;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.security.SessionUser;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/my-vehicles")
public class OwnVehicleController {
    private final VehicleService service;
    private final JdbcTemplate jdbc;
    private final UserRepository users;
    public OwnVehicleController(VehicleService service, JdbcTemplate jdbc, UserRepository users) { this.service=service; this.jdbc=jdbc; this.users=users; }
    @GetMapping
    public PageResponse<VehicleResponse> list(@AuthenticationPrincipal SessionUser actor,
        @RequestParam(defaultValue="") String q, @RequestParam(defaultValue="") String type,
        @RequestParam(defaultValue="") String status, @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return service.ownList(actor,q,type,status,page,size);
    }
    @GetMapping("/{id}")
    public VehicleResponse detail(@AuthenticationPrincipal SessionUser actor,@PathVariable Long id) { return service.ownDetail(actor,id); }
    @GetMapping("/notifications")
    public List<Map<String,Object>> notifications(@AuthenticationPrincipal SessionUser actor) {
        var account=users.findById(actor.id()).orElseThrow();
        if (!account.isActive() || account.getAuthVersion()!=actor.authVersion() || account.getRole()!=Role.RESIDENT)
            throw new BusinessException(HttpStatus.UNAUTHORIZED,"UNAUTHENTICATED","Vui lòng đăng nhập lại",Map.of());
        return jdbc.queryForList("select cast(n.request_id as char) requestId,n.message,n.created_at createdAt,q.status,q.review_note reviewNote from request_result_notifications n join residence_requests q on q.id=n.request_id where n.recipient_user_id=? order by n.created_at desc,n.request_id desc limit 50",actor.id());
    }
}
