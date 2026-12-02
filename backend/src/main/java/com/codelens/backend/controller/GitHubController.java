// API endpoint	What it does
// GET /api/github/pulls	Gets Pull Requests
// GET /api/github/pulls/1/files	Gets changed files in PR number 1

package com.codelens.backend.controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.codelens.backend.service.GitHubService;

@RestController
@RequestMapping("/api/github")
@CrossOrigin(origins = "http://localhost:5173")
public class GitHubController {

    private final GitHubService gitHubService;

    public GitHubController(GitHubService gitHubService) {
        this.gitHubService = gitHubService;
    }

    @GetMapping("/pulls")
    public List<Map<String, Object>> getPullRequests() {
        return gitHubService.getPullRequests();
    }

    @GetMapping("/pulls/{number}/files")
    public List<Map<String, Object>> getPullRequestFiles(
            @PathVariable int number) {
        return gitHubService.getPullRequestFiles(number);
    }
}
