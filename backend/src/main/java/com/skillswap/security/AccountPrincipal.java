package com.skillswap.security;

import com.skillswap.entity.User;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public final class AccountPrincipal implements UserDetails {
    private final Long id;
    private final long version;
    private final String email, password, role;
    private final boolean active;
    public AccountPrincipal(User user) {
        id = user.getId(); version = user.getTokenVersion(); email = user.getEmail();
        password = user.getPasswordHash(); active = user.isActive(); role = user.getRole().getName().name();
    }
    public Long id() { return id; }
    public long version() { return version; }
    @Override public String getUsername() { return email; }
    @Override public String getPassword() { return password; }
    @Override public boolean isEnabled() { return active; }
    @Override public Collection<? extends GrantedAuthority> getAuthorities() { return List.of(new SimpleGrantedAuthority("ROLE_" + role)); }
    @Override public String toString() { return "AccountPrincipal[redacted]"; }
}

