
package com.codelens.backend.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.codelens.backend.entity.ConnectedRepository;
import com.codelens.backend.repository.ConnectedRepositoryRepository;

@Component
public class GitHubCommitPollingMonitor {

    private final ConnectedRepositoryRepository connectedRepositoryRepository;
    private final GitHubService githubService;
    private final GitActivityService gitActivityService;

    public GitHubCommitPollingMonitor(
            ConnectedRepositoryRepository connectedRepositoryRepository,
            GitHubService githubService,
            GitActivityService gitActivityService) {

        this.connectedRepositoryRepository =
                connectedRepositoryRepository;

        this.githubService = githubService;
        this.gitActivityService = gitActivityService;
    }

    @Scheduled(
        fixedDelayString = "${codelens.git-monitor.interval-ms:60000}",
        initialDelayString = "${codelens.git-monitor.initial-delay-ms:15000}"
    )
    public void monitorGitHubCommits() {

        List<ConnectedRepository> repositories =
                connectedRepositoryRepository.findAll();

        for (ConnectedRepository repository : repositories) {

            try {
                inspectRepository(repository);

            } catch (Exception error) {

                System.err.println(
                    "GitHub commit polling failed for "
                    + repository.getFullName()
                    + ": "
                    + error.getMessage()
                );
            }
        }
    }

    private void inspectRepository(ConnectedRepository repository) {

        String owner = repository.getOwner();
        String repoName = repository.getRepoName();
        String fullName = repository.getFullName();

        List<Map<String, Object>> branches =
                githubService.getBranches(owner, repoName);

        for (Map<String, Object> branch : branches) {

            Object branchNameObject = branch.get("name");

            if (!(branchNameObject instanceof String branchName)
                    || branchName.isBlank()) {
                continue;
            }

            try {

                List<Map<String, Object>> commits =
                        githubService.getBranchCommits(
                                owner,
                                repoName,
                                branchName
                        );

                if (commits == null || commits.isEmpty()) {
                    continue;
                }

                gitActivityService.acceptPolledCommits(
                        fullName,
                        branchName,
                        new ArrayList<>(commits)
                );

            } catch (Exception error) {

                System.err.println(
                    "Could not check branch "
                    + branchName
                    + " in "
                    + fullName
                    + ": "
                    + error.getMessage()
                );
            }
        }
    }
}
