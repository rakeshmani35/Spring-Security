package com.example.securityjpa.security;

import com.example.securityjpa.entity.AppUser;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.Set;
import java.util.TreeSet;

// A security-specific snapshot, not a managed JPA entity.
public final class CustomUserDetails implements UserDetails, CredentialsContainer {
    private final Long id;
    private final String username;
    private String password;
    private final boolean enabled;
    private final boolean locked;
    private final Collection<? extends GrantedAuthority> authorities;

    public CustomUserDetails(AppUser user) {
        this.id = user.getId();
        this.username = user.getUsername();
        this.password = user.getPasswordHash();
        this.enabled = user.isEnabled();
        this.locked = user.isLocked();

        Set<String> names = new TreeSet<>();
        user.getRoles().forEach(role -> {
            names.add("ROLE_" + role.getName());
            names.addAll(role.getPermissions());
        });
        this.authorities = names.stream().map(SimpleGrantedAuthority::new).toList();
    }

    public Long getId() {
        return id;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public boolean isAccountNonLocked() {
        return !locked;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    // Spring Security's ProviderManager erases credentials after successful authentication.
    @Override
    public void eraseCredentials() {
        this.password = null;
    }
}
