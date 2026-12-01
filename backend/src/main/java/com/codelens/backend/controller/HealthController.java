package com.codelens.backend.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    @GetMapping("/api/health")
    public String health() {
        return "CodeLens backend is running successfully!";
    }
}

//working explanation of the code:
//@RestController tells Spring Boot this class handles API requests.
//@GetMapping("/api/health") creates an API address.
//health() sends a success message when someone visits that address.