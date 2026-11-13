package com.bluemoon.modules.user.repository;

import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.entity.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByUsername(String username);
    long countByActiveTrue();

    @Query("select u.role as role, count(u) as count from UserAccount u group by u.role order by u.role")
    List<RoleCount> countByRole();

    interface RoleCount {
        Role getRole();
        long getCount();
    }
}
