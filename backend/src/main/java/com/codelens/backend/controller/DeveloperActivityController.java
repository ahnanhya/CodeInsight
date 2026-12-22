package com.codelens.backend.controller;

import com.codelens.backend.service.DeveloperActivityService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/developer-activity")
public class DeveloperActivityController {
    private final DeveloperActivityService service;
    public DeveloperActivityController(DeveloperActivityService service) { this.service = service; }

    @GetMapping
    public Map<String, Object> getActivity(Authentication authentication,
            @RequestParam(required = false) String repository) {
        return service.getActivity(authentication.getName(), repository);
    }
}
