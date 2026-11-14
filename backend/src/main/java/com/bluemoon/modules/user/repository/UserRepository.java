package com.bluemoon.modules.user.repository;

import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.entity.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByUsername(String username);
    long countByActiveTrue();

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update UserAccount u set u.fullName=:fullName, u.email=:email, u.phone=:phone, u.updatedAt=:updatedAt "
            + "where u.id=:id and u.active=true and u.authVersion=:authVersion")
    int updateOwnProfile(@Param("id") Long id, @Param("authVersion") long authVersion,
            @Param("fullName") String fullName, @Param("email") String email, @Param("phone") String phone,
            @Param("updatedAt") Instant updatedAt);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update UserAccount u set u.passwordHash=:newHash, u.authVersion=u.authVersion+1, u.updatedAt=:updatedAt "
            + "where u.id=:id and u.active=true and u.authVersion=:authVersion and u.passwordHash=:oldHash")
    int changeOwnPassword(@Param("id") Long id, @Param("authVersion") long authVersion,
            @Param("oldHash") String oldHash, @Param("newHash") String newHash, @Param("updatedAt") Instant updatedAt);

    @Query("select u.role as role, count(u) as count from UserAccount u group by u.role order by u.role")
    List<RoleCount> countByRole();

    interface RoleCount {
        Role getRole();
        long getCount();
    }
}
