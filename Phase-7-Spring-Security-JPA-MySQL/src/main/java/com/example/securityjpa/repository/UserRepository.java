package com.example.securityjpa.repository;

import com.example.securityjpa.entity.AppUser;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserRepository extends JpaRepository<AppUser, Long> {
    // Fetch roles and their permissions for authentication in one repository operation.
    @EntityGraph(attributePaths = {"roles", "roles.permissions"})
    Optional<AppUser> findByUsername(String username);
    boolean existsByUsername(String username);
}
