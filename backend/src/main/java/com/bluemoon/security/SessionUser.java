package com.bluemoon.security;

import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.entity.UserAccount;
import java.io.Serializable;

/** Session identity contains no password hash. */
public record SessionUser(Long id, String username, String fullName, Role role, long authVersion) implements Serializable {
    public static SessionUser from(UserAccount account) {
        return new SessionUser(account.getId(), account.getUsername(), account.getFullName(), account.getRole(), account.getAuthVersion());
    }
}
