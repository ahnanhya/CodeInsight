package com.codelens.backend.controller;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.codelens.backend.service.SecurityScanService;

@RestController
@RequestMapping("/api/security")
public class SecurityController {

    private final SecurityScanService securityScanService;

    public SecurityController(SecurityScanService securityScanService) {
        this.securityScanService = securityScanService;
    }

    @PostMapping("/repositories/{id}/scan")
    public ResponseEntity<Map<String, Object>> scan(
            Authentication authentication,
            @PathVariable Long id) throws IOException {
        return ResponseEntity.ok(
                securityScanService.scan(authentication.getName(), id));
    }

    @GetMapping("/repositories/{id}/latest")
    public ResponseEntity<Map<String, Object>> latest(
            Authentication authentication,
            @PathVariable Long id) {
        return ResponseEntity.ok(
                securityScanService.latest(authentication.getName(), id));
    }

    @GetMapping("/repositories/{id}/history")
    public ResponseEntity<List<Map<String, Object>>> history(
            Authentication authentication,
            @PathVariable Long id) {
        return ResponseEntity.ok(
                securityScanService.history(authentication.getName(), id));
    }
}
