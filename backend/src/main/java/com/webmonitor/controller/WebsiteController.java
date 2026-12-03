package com.webmonitor.controller;

import com.webmonitor.dto.ApiModels.*;
import com.webmonitor.service.MonitorService;
import com.webmonitor.service.WebsiteService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.security.Principal;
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
    public List<Website> list(Principal account) {
        return websites.list(account.getName());
    }

    @PostMapping
    public ResponseEntity<Website> add(@Valid @RequestBody WebsiteSettings settings, Principal account) {
        Website website = websites.add(settings, account.getName());
        return ResponseEntity.created(URI.create("/api/websites/" + website.id())).body(website);
    }

    @GetMapping("/{id}")
    public Website get(@PathVariable long id, Principal account) {
        return websites.get(id, account.getName());
    }

    @PutMapping("/{id}")
    public Website update(@PathVariable long id, @Valid @RequestBody WebsiteSettings settings, Principal account) {
        return websites.update(id, settings, account.getName());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id, Principal account) {
        websites.delete(id, account.getName());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/check")
    public CheckResult check(@PathVariable long id, Principal account) {
        websites.get(id, account.getName());
        return monitor.check(id, true);
    }

    @PatchMapping("/{id}/pause")
    public Website pause(@PathVariable long id, Principal account) {
        return websites.setActive(id, false, account.getName());
    }

    @PatchMapping("/{id}/resume")
    public Website resume(@PathVariable long id, Principal account) {
        return websites.setActive(id, true, account.getName());
    }

    @GetMapping("/{id}/changes")
    public List<ChangeSummary> history(@PathVariable long id, Principal account) {
        return websites.history(id, account.getName());
    }
}
