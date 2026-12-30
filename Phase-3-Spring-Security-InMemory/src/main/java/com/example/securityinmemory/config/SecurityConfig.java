package com.example.securityinmemory.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationEntryPoint;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/*
Purpose: Configure Spring Security for the application.

Internal authentication flow
----------------------------
Login Request
(Username: user · Password: user123)
             |
AuthenticationManager (ProviderManager)
             |
DaoAuthenticationProvider (Coordinates user authentication)
             |
UserDetailsService (loadUserByUsername("user"))
(Retrieves username, password hash, roles and account status)
             |
Validate account status
(Locked, disabled or expired account checks)
             |
PasswordEncoder
matches(rawPassword, encodedPassword)
             |
Authentication successful
(Returns authenticated Authentication object)

 */

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    // One-way, salted password hashing; never store raw passwords in UserDetails.
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // Learning-only credentials. Configures the in-memory user details service.
    // No database or generated default user.
    @Bean
    UserDetailsService userDetailsService(PasswordEncoder encoder) {
        UserDetails user = User.withUsername("user")
                .password(encoder.encode("user123"))
                .roles("USER")
                .build();

        UserDetails manager = User.withUsername("manager")
                .password(encoder.encode("manager123"))
                .authorities("ROLE_USER", "ROLE_MANAGER", "report:read")
                .build();

        UserDetails admin = User.withUsername("admin")
                .password(encoder.encode("admin123"))
                .authorities("ROLE_USER", "ROLE_MANAGER", "ROLE_ADMIN", "report:read", "report:write")
                .build();

        UserDetails locked = User.withUsername("locked")
                .password(encoder.encode("locked123"))
                .roles("USER")
                .accountLocked(true)
                .build();

        return new InMemoryUserDetailsManager(user, manager, admin, locked);
    }

    // DaoAuthenticationProvider authenticates users by loading user details through UserDetailsService,
    // validating account status, and verifying passwords using PasswordEncoder.
    //UserDetailsService:         Loads user details using the username.
    // PasswordEncoder:           Verifies the entered password against the stored password hash.
    // DaoAuthenticationProvider: Authenticates the user and validates account status.
    @Bean
    DaoAuthenticationProvider authenticationProvider(
            UserDetailsService users, PasswordEncoder encoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(users);
        provider.setPasswordEncoder(encoder);
        return provider;
    }

    // The security filter chain defines the authentication and authorization rules for the application.
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                            DaoAuthenticationProvider provider) throws Exception {
        BasicAuthenticationEntryPoint apiEntryPoint = new BasicAuthenticationEntryPoint();
        apiEntryPoint.setRealmName("phase3");
        apiEntryPoint.afterPropertiesSet();

        http
                .authenticationProvider(provider)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/api/public", "/error",
                                "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/manager/**").hasRole("MANAGER")
                        .requestMatchers("/api/user/**").hasRole("USER")
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex.defaultAuthenticationEntryPointFor(
                        apiEntryPoint, PathPatternRequestMatcher.withDefaults().matcher("/api/**")))
                .formLogin(form -> form.defaultSuccessUrl("/dashboard", false).permitAll())
                .httpBasic(Customizer.withDefaults())
                .logout(logout -> logout.logoutSuccessUrl("/?logout").permitAll());
        // CSRF remains enabled (including API writes). No global disable.
        return http.build();
    }
}
