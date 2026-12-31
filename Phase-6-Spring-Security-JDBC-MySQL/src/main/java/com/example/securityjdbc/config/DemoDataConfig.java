package com.example.securityjdbc.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.JdbcUserDetailsManager;

@Configuration(proxyBeanMethods = false)
public class DemoDataConfig {

    // Local learning accounts only. Never replace existing credentials on restart.
    @Bean
    @ConditionalOnProperty(name = "app.demo-seed", havingValue = "true")
    CommandLineRunner seedUsers(JdbcUserDetailsManager users, PasswordEncoder encoder) {
        return args -> {
            if (!users.userExists("user")) {
                users.createUser(User.withUsername("user")
                        .password(encoder.encode("User@123"))
                        .roles("USER").build());
            }
            if (!users.userExists("admin")) {
                users.createUser(User.withUsername("admin")
                        .password(encoder.encode("Admin@123"))
                        .roles("USER", "ADMIN").build());
            }
            if (!users.userExists("disabled")) {
                users.createUser(User.withUsername("disabled")
                        .password(encoder.encode("Disabled@123"))
                        .roles("USER").disabled(true).build());
            }
        };
    }
}
