package com.codelens.backend.controller;

import com.codelens.backend.dto.AddRepositoryRequest;
import com.codelens.backend.dto.ConnectedRepositoryResponse;
import com.codelens.backend.dto.RepositoryAnalysisResponse;
import com.codelens.backend.dto.RepositoryInsightsResponse;
import com.codelens.backend.entity.ConnectedRepository;
import com.codelens.backend.service.RepositoryAnalysisService;
import java.io.IOException;
import com.codelens.backend.service.ConnectedRepositoryService;
import com.codelens.backend.service.RepositoryInsightsService;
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
    private final RepositoryAnalysisService repositoryAnalysisService;
    private final RepositoryInsightsService repositoryInsightsService;

    public ConnectedRepositoryController(
            ConnectedRepositoryService repositoryService,
            RepositoryAnalysisService repositoryAnalysisService,
            RepositoryInsightsService repositoryInsightsService) {
        this.repositoryService = repositoryService;
        this.repositoryAnalysisService = repositoryAnalysisService;
        this.repositoryInsightsService = repositoryInsightsService;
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

    /** Analyses source files from a repository already connected to the signed-in account. */
    @PostMapping("/{id}/analyze")
    public ResponseEntity<RepositoryAnalysisResponse> analyzeConnectedRepository(
            Authentication authentication,
            @PathVariable Long id,
            @RequestParam(required = false) String branch
    ) throws IOException {
        ConnectedRepository connected = repositoryService.getOwnedRepository(
                authentication.getName(), id);
        return ResponseEntity.ok(repositoryAnalysisService.analyze(connected, branch));
    }

    /** Returns GitHub traffic and repository popularity metrics for an owned repository. */
    @GetMapping("/{id}/insights")
    public ResponseEntity<RepositoryInsightsResponse> getRepositoryInsights(
            Authentication authentication, @PathVariable Long id) {
        ConnectedRepository connected = repositoryService.getOwnedRepository(authentication.getName(), id);
        return ResponseEntity.ok(repositoryInsightsService.getInsights(connected));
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
