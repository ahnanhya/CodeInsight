package com.codelens.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "repository_traffic_snapshots", uniqueConstraints =
    @UniqueConstraint(name = "uk_repo_traffic_day", columnNames = {"repository_id", "metric_date"}))
public class RepositoryTrafficSnapshot {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "repository_id", nullable = false)
    private ConnectedRepository repository;

    @Column(name = "metric_date", nullable = false)
    private LocalDate metricDate;

    @Column(name = "view_count", nullable = false)
    private Integer viewCount = 0;

    @Column(name = "unique_view_count", nullable = false)
    private Integer uniqueViewCount = 0;

    @Column(name = "clone_count", nullable = false)
    private Integer cloneCount = 0;

    @Column(name = "unique_cloner_count", nullable = false)
    private Integer uniqueClonerCount = 0;

    protected RepositoryTrafficSnapshot() { }

    public RepositoryTrafficSnapshot(ConnectedRepository repository, LocalDate metricDate,
            int viewCount, int uniqueViewCount, int cloneCount, int uniqueClonerCount) {
        this.repository = repository;
        this.metricDate = metricDate;
        this.viewCount = viewCount;
        this.uniqueViewCount = uniqueViewCount;
        this.cloneCount = cloneCount;
        this.uniqueClonerCount = uniqueClonerCount;
    }

    public Long getId() { return id; }
    public ConnectedRepository getRepository() { return repository; }
    public LocalDate getMetricDate() { return metricDate; }
    public Integer getViewCount() { return viewCount; }
    public Integer getUniqueViewCount() { return uniqueViewCount; }
    public Integer getCloneCount() { return cloneCount; }
    public Integer getUniqueClonerCount() { return uniqueClonerCount; }
    public void update(int views, int uniqueViews, int clones, int uniqueCloners) {
        this.viewCount = views;
        this.uniqueViewCount = uniqueViews;
        this.cloneCount = clones;
        this.uniqueClonerCount = uniqueCloners;
    }
}
