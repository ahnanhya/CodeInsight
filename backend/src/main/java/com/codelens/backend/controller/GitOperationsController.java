package com.codelens.backend.controller;

import com.codelens.backend.service.GitOperationsService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/git")
@CrossOrigin(origins = "http://localhost:5173")
public class GitOperationsController {
    private final GitOperationsService git;
    public GitOperationsController(GitOperationsService git) { this.git = git; }

    @GetMapping("/repositories/{id}/branches")
    public ResponseEntity<List<Map<String, Object>>> branches(Authentication auth, @PathVariable Long id) {
        return ResponseEntity.ok(git.branches(auth.getName(), id));
    }
    @PostMapping("/repositories/{id}/branches")
    public ResponseEntity<Map<String, Object>> createBranch(Authentication auth, @PathVariable Long id,
            @Valid @RequestBody BranchRequest request) {
        return ResponseEntity.ok(git.createBranch(auth.getName(), id, request.name(), request.sourceBranch()));
    }
    @DeleteMapping("/repositories/{id}/branches")
    public ResponseEntity<Map<String, Object>> deleteBranch(Authentication auth, @PathVariable Long id, @RequestParam String branch) {
        return ResponseEntity.ok(git.deleteBranch(auth.getName(), id, branch));
    }
    @GetMapping("/repositories/{id}/tree")
    public ResponseEntity<Map<String, Object>> tree(Authentication auth, @PathVariable Long id,
            @RequestParam String branch) {
        return ResponseEntity.ok(git.tree(auth.getName(), id, branch));
    }
    @GetMapping("/repositories/{id}/file")
    public ResponseEntity<Map<String, Object>> file(Authentication auth, @PathVariable Long id,
            @RequestParam String branch, @RequestParam String path) {
        return ResponseEntity.ok(git.file(auth.getName(), id, branch, path));
    }
    @PostMapping("/repositories/{id}/commit")
    public ResponseEntity<Map<String, Object>> commit(Authentication auth, @PathVariable Long id,
            @Valid @RequestBody CommitRequest request) {
        return ResponseEntity.ok(git.commit(auth.getName(), id, request.branch(), request.message(), request.files()));
    }
    public record BranchRequest(@NotBlank @Size(max = 150) String name, @NotBlank String sourceBranch) { }
    public record CommitRequest(@NotBlank String branch, @NotBlank @Size(max = 200) String message,
            @NotEmpty @Size(max = 30) Map<String, String> files) { }
}
