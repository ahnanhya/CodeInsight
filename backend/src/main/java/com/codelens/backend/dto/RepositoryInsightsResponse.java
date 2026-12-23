package com.codelens.backend.dto;

import java.time.LocalDate;
import java.util.List;

public record RepositoryInsightsResponse(
    String repository,
    String trafficStatus,
    String trafficMessage,
    Integer views,
    Integer uniqueVisitors,
    Integer clones,
    Integer uniqueCloners,
    Integer stars,
    Integer forks,
    Integer watchers,
    List<DailyTraffic> dailyTraffic
) {
    public record DailyTraffic(LocalDate date, int views, int uniqueVisitors, int clones, int uniqueCloners) { }
}
