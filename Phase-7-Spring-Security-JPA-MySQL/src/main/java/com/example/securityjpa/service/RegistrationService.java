package com.example.securityjpa.service;

import com.example.securityjpa.dto.RegisterRequest;
import com.example.securityjpa.dto.UserResponse;
import com.example.securityjpa.entity.AppUser;
import com.example.securityjpa.repository.RoleRepository;
import com.example.securityjpa.repository.UserRepository;
import com.example.securityjpa.security.CustomUserDetails;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RegistrationService {
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;

    public RegistrationService(UserRepository users, RoleRepository roles, PasswordEncoder encoder) {
        this.users = users;
        this.roles = roles;
        this.encoder = encoder;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (users.existsByUsername(request.username())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username unavailable");
        }
        AppUser user = new AppUser(request.username(), encoder.encode(request.password()), true, false);
        // Public registration never accepts role assignments from the caller.
        user.addRole(roles.findByName("USER").orElseThrow());
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // Includes a concurrent attempt to create the same username.
            throw new ResponseStatusException(HttpStatus.CONFLICT, "User could not be created", ex);
        }
        CustomUserDetails details = new CustomUserDetails(user);
        return new UserResponse(user.getId(), user.getUsername(),
                details.getAuthorities().stream().map(a -> a.getAuthority()).toList());
    }
}
