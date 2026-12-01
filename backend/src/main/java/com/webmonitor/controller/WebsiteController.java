package com.webmonitor.controller;

import com.webmonitor.dto.ApiModels.*;
import com.webmonitor.service.MonitorService;
import com.webmonitor.service.WebsiteService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/websites")
public class WebsiteController {
    private final WebsiteService websites;
    private final MonitorService monitor;

    public WebsiteController(WebsiteService websites, MonitorService monitor) {
        this.websites = websites;
        this.monitor = monitor;
    }

    @GetMapping
    public List<Website> list() {
        return websites.list();
    }

    @PostMapping
    public ResponseEntity<Website> add(@Valid @RequestBody WebsiteSettings settings) {
        Website website = websites.add(settings);
        return ResponseEntity.created(URI.create("/api/websites/" + website.id())).body(website);
    }

    @GetMapping("/{id}")
    public Website get(@PathVariable long id) {
        return websites.get(id);
    }

    @PutMapping("/{id}")
    public Website update(@PathVariable long id, @Valid @RequestBody WebsiteSettings settings) {
        return websites.update(id, settings);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        websites.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/check")
    public CheckResult check(@PathVariable long id) {
        return monitor.check(id, true);
    }

    @PatchMapping("/{id}/pause")
    public Website pause(@PathVariable long id) {
        return websites.setActive(id, false);
    }

    @PatchMapping("/{id}/resume")
    public Website resume(@PathVariable long id) {
        return websites.setActive(id, true);
    }

    @GetMapping("/{id}/changes")
    public List<ChangeSummary> history(@PathVariable long id) {
        return websites.history(id);
    }
}
