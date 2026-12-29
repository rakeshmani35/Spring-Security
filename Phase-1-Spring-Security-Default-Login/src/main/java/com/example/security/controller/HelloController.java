package com.example.security.controller;

import java.security.Principal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class HelloController {

    @GetMapping("/hello")
    public String hello() {
        return "Welcome to Spring Security";
    }

    @GetMapping("/user")
    public String user(Principal principal) {
        return "Logged-in user: " + principal.getName();
    }
}
