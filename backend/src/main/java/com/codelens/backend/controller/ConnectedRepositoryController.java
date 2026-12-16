package com.codelens.backend.controller;

import com.codelens.backend.dto.AddRepositoryRequest;
import com.codelens.backend.dto.ConnectedRepositoryResponse;
import com.codelens.backend.service.ConnectedRepositoryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/repositories")
@CrossOrigin(origins = "http://localhost:5173")
public class ConnectedRepositoryController {

    private final ConnectedRepositoryService repositoryService;

    public ConnectedRepositoryController(ConnectedRepositoryService repositoryService) {
        this.repositoryService = repositoryService;
    }

    @GetMapping
    public ResponseEntity<List<ConnectedRepositoryResponse>> getMyRepositories(
        Authentication authentication
    ) {
        return ResponseEntity.ok(repositoryService.getMyRepositories(authentication.getName()));
    }

    @PostMapping
    public ResponseEntity<ConnectedRepositoryResponse> addRepository(
        Authentication authentication,
        @Valid @RequestBody AddRepositoryRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(repositoryService.addRepository(authentication.getName(), request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> removeRepository(
        Authentication authentication,
        @PathVariable Long id
    ) {
        repositoryService.removeRepository(authentication.getName(), id);
        return ResponseEntity.noContent().build();
    }
}
