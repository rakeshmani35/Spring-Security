package com.example.securityinternals.config;

import com.example.securityinternals.filter.SecurityContextTraceFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;

@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
public class SecurityConfig {
    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    // Secure the endpoint
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/public",
                                          "/swagger-ui/**",
                                          "/swagger-ui.html",
                                          "/v3/api-docs/**")
                    .permitAll()
                .requestMatchers("/api/admin")
                    .hasRole("ADMIN")
                .anyRequest().authenticated()
            )
            .formLogin(Customizer.withDefaults()) // Enable form-based authentication (Default /login page)
            .httpBasic(Customizer.withDefaults()) // Enable HTTP Basic authentication using the HTTP Authorization header.
            .logout(Customizer.withDefaults()) // Enables Spring Security's default logout mechanism (POST /logout)
            // A learning filter, instantiated here to avoid double servlet registration.
            .addFilterAfter(new SecurityContextTraceFilter(), AnonymousAuthenticationFilter.class);
        // CSRF protection and default session handling remain enabled.
        return http.build();
    }

    //
    @Bean
    ApplicationRunner printFilterChain(SecurityFilterChain chain) {
        return args -> {
            log.info("Configured security filters, in execution order:");
            int index = 1;
            for (var filter : chain.getFilters()) {
                log.info("{}. {}", index++, filter.getClass().getSimpleName());
            }
        };
    }
}
