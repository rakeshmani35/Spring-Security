package com.example.securityjpa.config;

import com.example.securityjpa.entity.AppUser;
import com.example.securityjpa.entity.Role;
import com.example.securityjpa.repository.RoleRepository;
import com.example.securityjpa.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.util.Set;

@Component
public class DemoDataInitializer implements ApplicationRunner {
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;
    private final boolean seedEnabled;

    public DemoDataInitializer(UserRepository users, RoleRepository roles, PasswordEncoder encoder,
                               @Value("${app.demo.seed-enabled}") boolean seedEnabled) {
        this.users = users;
        this.roles = roles;
        this.encoder = encoder;
        this.seedEnabled = seedEnabled;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // Roles are required even when demo accounts are disabled.
        Role user = role("USER", Set.of("PROFILE_READ"));
        Role manager = role("MANAGER", Set.of("PROFILE_READ", "REPORT_READ"));
        Role admin = role("ADMIN", Set.of("PROFILE_READ", "REPORT_READ", "USER_MANAGE"));
        if (!seedEnabled) return;
        create("user", "UserPass123!", true, false, user);
        create("manager", "ManagerPass123!", true, false, user, manager);
        create("admin", "AdminPass123!", true, false, user, admin);
        create("disabled", "DisabledPass123!", false, false, user);
        create("locked", "LockedPass123!", true, true, user);
    }

    private Role role(String name, Set<String> permissions) {
        return roles.findByName(name).orElseGet(() -> roles.save(new Role(name, permissions)));
    }

    private void create(String name, String password, boolean enabled, boolean locked, Role... assignedRoles) {
        if (users.existsByUsername(name)) return;
        AppUser user = new AppUser(name, encoder.encode(password), enabled, locked);
        for (Role role : assignedRoles) user.addRole(role);
        users.save(user);
    }
}
