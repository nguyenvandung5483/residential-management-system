package com.bluemoon.config;

import com.bluemoon.modules.user.repository.UserRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@Profile("dev")
@RestController
public class DevOverviewController {
    private final UserRepository users;

    public DevOverviewController(UserRepository users) { this.users = users; }

    @GetMapping("/api/dev/overview")
    @Transactional(readOnly = true)
    public Overview overview() {
        return new Overview("BlueMoon", "MySQL", users.count(), users.countByActiveTrue(),
                users.countByRole().stream().map(item -> new RoleTotal(item.getRole().name(), item.getCount())).toList());
    }

    public record Overview(String application, String database, long totalUsers, long activeUsers, List<RoleTotal> roles) {}
    public record RoleTotal(String role, long count) {}
}
