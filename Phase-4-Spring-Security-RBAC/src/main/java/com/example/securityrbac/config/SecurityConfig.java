package com.example.securityrbac.config;

import com.example.securityrbac.security.Role;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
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

import static org.springframework.security.config.Customizer.withDefaults;

@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService userDetailsService(PasswordEncoder encoder) {
        return new InMemoryUserDetailsManager(
                demoUser("user", Role.USER, encoder),
                demoUser("auditor", Role.AUDITOR, encoder),
                demoUser("manager", Role.MANAGER, encoder),
                demoUser("admin", Role.ADMIN, encoder)
        );
    }

    private UserDetails demoUser(String username, Role role, PasswordEncoder encoder) {
        return User.withUsername(username)
                .password(encoder.encode("Demo@123"))
                .authorities(role.authorities())
                .build();
    }

    @Bean
    DaoAuthenticationProvider authenticationProvider(
            UserDetailsService users, PasswordEncoder encoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(users);
        provider.setPasswordEncoder(encoder);
        return provider;
    }

    // API requests use HTTP Basic. CSRF remains enabled, including on write operations.
    @Bean
    @Order(1)
    SecurityFilterChain apiSecurity(HttpSecurity http, DaoAuthenticationProvider provider) throws Exception {
        return http.securityMatcher("/api/**")
                .authenticationProvider(provider)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/public").permitAll()
                        .requestMatchers("/api/admin").hasRole("ADMIN")
                        .requestMatchers("/api/management").hasAnyRole("MANAGER", "ADMIN")
                        // This endpoint checks a permission directly at the URL layer.
                        .requestMatchers("/api/approval-access").hasAuthority("report:approve")
                        // Report service applies additional method-level permissions.
                        .requestMatchers("/api/me", "/api/csrf", "/api/reports", "/api/reports/**").authenticated()
                        .anyRequest().denyAll())
                .httpBasic(withDefaults())
                .csrf(withDefaults()) // Keep CSRF enabled for write operations.
                .build();
    }

    // Browser requests use Spring Security's generated login page.
    @Bean
    @Order(2)
    SecurityFilterChain browserSecurity(HttpSecurity http, DaoAuthenticationProvider provider) throws Exception {
        return http.authenticationProvider(provider)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/login", "/error", "/swagger-ui.html", "/swagger-ui/**",
                                "/v3/api-docs", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/dashboard").authenticated()
                        .anyRequest().denyAll())
                .formLogin(form -> form.defaultSuccessUrl("/dashboard", true))
                .logout(withDefaults())
                .csrf(withDefaults())
                .build();
    }
}
