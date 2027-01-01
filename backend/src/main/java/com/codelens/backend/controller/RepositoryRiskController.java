package com.codelens.backend.controller;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.codelens.backend.service.RepositoryRiskService;

@RestController
@RequestMapping("/api/risk")
public class RepositoryRiskController {
    private final RepositoryRiskService riskService;
    public RepositoryRiskController(RepositoryRiskService riskService) { this.riskService = riskService; }
    @GetMapping("/repositories/{id}")
    public ResponseEntity<Map<String, Object>> repository(Authentication auth, @PathVariable Long id) {
        return ResponseEntity.ok(riskService.risk(auth.getName(), id));
    }
    @GetMapping("/cross-repository")
    public ResponseEntity<Map<String, Object>> crossRepository(Authentication auth) {
        return ResponseEntity.ok(riskService.crossRepository(auth.getName()));
    }
}
