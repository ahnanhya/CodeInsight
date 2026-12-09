
package com.codelens.backend.controller;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.codelens.backend.dto.QualityTrendResponse;
import com.codelens.backend.dto.QualityTrendResponse.QualityTrendSummary;
import com.codelens.backend.service.QualityTrendService;

@RestController
@RequestMapping("/api/analytics/quality-trends")
@CrossOrigin(origins = "http://localhost:5173")
public class QualityTrendController {

    private final QualityTrendService qualityTrendService;

    public QualityTrendController(QualityTrendService qualityTrendService) {
        this.qualityTrendService = qualityTrendService;
    }

    @GetMapping
    public QualityTrendResponse getQualityTrends(
            @RequestParam(required = false) String repositoryName) {

        return qualityTrendService.getQualityTrends(repositoryName);
    }

    @GetMapping("/summary")
    public QualityTrendSummary getQualityTrendSummary(
            @RequestParam(required = false) String repositoryName) {

        return qualityTrendService.getQualityTrends(repositoryName).summary();
    }

    @GetMapping("/repository/{repositoryName}")
    public QualityTrendResponse getRepositoryQualityTrends(
            @PathVariable String repositoryName) {

        return qualityTrendService.getQualityTrends(repositoryName);
    }
}
