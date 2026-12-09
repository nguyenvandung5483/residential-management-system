package com.bluemoon.modules.user.repository;

import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.entity.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByUsername(String username);
    boolean existsByUsername(String username);
    long countByRoleAndActiveTrue(Role role);
    List<UserAccount> findByRoleAndActiveTrue(Role role);

    // Lock a permanent row before account-management writes, including creation and promotion.
    @Query(value = "select id from account_management_lock where id=1 for update", nativeQuery = true)
    int lockAccountManagement();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UserAccount u where u.id=:id")
    Optional<UserAccount> findLockedById(@Param("id") Long id);

    @Query("select u from UserAccount u where (:pattern is null or lower(u.username) like :pattern escape '!' "
            + "or lower(u.fullName) like :pattern escape '!') and (:role is null or u.role=:role) "
            + "and (:active is null or u.active=:active)")
    Page<UserAccount> search(@Param("pattern") String pattern, @Param("role") Role role,
            @Param("active") Boolean active, Pageable pageable);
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
