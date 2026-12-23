package com.codelens.backend.service;

import com.codelens.backend.dto.RepositoryInsightsResponse;
import com.codelens.backend.dto.RepositoryInsightsResponse.DailyTraffic;
import com.codelens.backend.entity.ConnectedRepository;
import com.codelens.backend.entity.RepositoryTrafficSnapshot;
import com.codelens.backend.repository.RepositoryTrafficSnapshotRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientResponseException;

@Service
public class RepositoryInsightsService {
    private final GitHubService gitHubService;
    private final RepositoryTrafficSnapshotRepository snapshots;

    public RepositoryInsightsService(GitHubService gitHubService, RepositoryTrafficSnapshotRepository snapshots) {
        this.gitHubService = gitHubService;
        this.snapshots = snapshots;
    }

    @Transactional
    public RepositoryInsightsResponse getInsights(ConnectedRepository repository) {
        Map<String, Object> metadata = gitHubService.getRepositoryMetadata(repository.getOwner(), repository.getRepoName());
        int stars = number(metadata.get("stargazers_count"));
        int forks = number(metadata.get("forks_count"));
        int watchers = number(metadata.get("subscribers_count"));

        String status = "AVAILABLE";
        String message = "GitHub traffic data covers the most recent 14 days.";
        Integer views = null, uniqueVisitors = null, clones = null, uniqueCloners = null;
        List<DailyTraffic> daily = new ArrayList<>();
        try {
            Map<String, Object> viewData = gitHubService.getRepositoryViews(repository.getOwner(), repository.getRepoName());
            Map<String, Object> cloneData = gitHubService.getRepositoryClones(repository.getOwner(), repository.getRepoName());
            views = number(viewData.get("count"));
            uniqueVisitors = number(viewData.get("uniques"));
            clones = number(cloneData.get("count"));
            uniqueCloners = number(cloneData.get("uniques"));

            Map<LocalDate, int[]> byDate = new java.util.TreeMap<>();
            addDaily(byDate, viewData.get("views"), 0, 1);
            addDaily(byDate, cloneData.get("clones"), 2, 3);
            for (Map.Entry<LocalDate, int[]> entry : byDate.entrySet()) {
                int[] values = entry.getValue();
                RepositoryTrafficSnapshot snapshot = snapshots
                    .findByRepository_IdAndMetricDate(repository.getId(), entry.getKey())
                    .orElseGet(() -> new RepositoryTrafficSnapshot(repository, entry.getKey(), 0, 0, 0, 0));
                snapshot.update(values[0], values[1], values[2], values[3]);
                snapshots.save(snapshot);
            }
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 403 || ex.getStatusCode().value() == 404) {
                status = "UNAVAILABLE";
                message = "GitHub denied access to traffic statistics. Check repository permissions and the GitHub API rate limit. Traffic values are unavailable; they are not zero.";
            } else {
                throw ex;
            }
        }

        if ("AVAILABLE".equals(status)) {
            daily = snapshots.findAllByRepository_IdOrderByMetricDateAsc(repository.getId()).stream()
                .map(item -> new DailyTraffic(item.getMetricDate(), item.getViewCount(), item.getUniqueViewCount(),
                    item.getCloneCount(), item.getUniqueClonerCount())).toList();
        }
        return new RepositoryInsightsResponse(repository.getFullName(), status, message,
            views, uniqueVisitors, clones, uniqueCloners, stars, forks, watchers, daily);
    }

    private void addDaily(Map<LocalDate, int[]> target, Object raw, int countIndex, int uniqueIndex) {
        if (!(raw instanceof List<?> rows)) return;
        for (Object row : rows) {
            if (!(row instanceof Map<?, ?> item) || item.get("timestamp") == null) continue;
            LocalDate date = LocalDate.parse(item.get("timestamp").toString().substring(0, 10));
            int[] values = target.computeIfAbsent(date, ignored -> new int[4]);
            values[countIndex] = number(item.get("count"));
            values[uniqueIndex] = number(item.get("uniques"));
        }
    }

    private int number(Object value) {
        return value instanceof Number number ? number.intValue() : 0;
    }
}
