package com.webmonitor.service;

import com.webmonitor.dto.ApiModels.*;
import com.webmonitor.entity.MonitoredWebsite;
import com.webmonitor.repository.ChangeRepository;
import com.webmonitor.repository.WebsiteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@Transactional(readOnly = true)
public class WebsiteService {
    private final WebsiteRepository websites;
    private final ChangeRepository changes;

    public WebsiteService(WebsiteRepository websites, ChangeRepository changes) {
        this.websites = websites;
        this.changes = changes;
    }

    public List<Website> list() {
        return websites.findAllByOrderByCreatedAtDescIdDesc().stream().map(this::view).toList();
    }

    public Website get(long id) {
        return view(requireWebsite(id));
    }

    @Transactional
    public Website add(WebsiteSettings settings) {
        MonitoredWebsite website = new MonitoredWebsite();
        applySettings(website, settings);
        return view(websites.save(website));
    }

    @Transactional
    public Website update(long id, WebsiteSettings settings) {
        MonitoredWebsite website = requireWebsite(id);
        applySettings(website, settings);
        return view(website);
    }

    @Transactional
    public Website setActive(long id, boolean active) {
        MonitoredWebsite website = requireWebsite(id);
        website.active = active;
        return view(website);
    }

    @Transactional
    public void delete(long id) {
        websites.delete(requireWebsite(id));
    }

    public List<ChangeSummary> history(long id) {
        if (!websites.existsById(id)) throw new ResponseStatusException(NOT_FOUND, "Website not found.");
        return changes.findByWebsiteIdOrderByDetectedAtDescIdDesc(id);
    }

    public ChangeDetails change(long id) {
        var event = changes.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Change not found."));
        return new ChangeDetails(event.id, event.website.getId(), event.previousScreenshotPath,
                event.newScreenshotPath, event.previousContent, event.newContent, event.detectedAt);
    }

    MonitoredWebsite requireWebsite(long id) {
        return websites.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Website not found."));
    }

    Website view(MonitoredWebsite website) {
        return Website.from(website, changes.countByWebsiteId(website.id));
    }

    private void applySettings(MonitoredWebsite website, WebsiteSettings settings) {
        String url = settings.url().strip();
        if (!url.equals(website.url)) {
            website.url = PublicDestination.validateUrl(url);
            website.previousContent = null;
            website.previousScreenshotPath = null;
            website.lastCheckedAt = null;
            website.lastAttemptAt = null;
            website.lastError = null;
        }
        website.name = settings.name().strip();
        if (settings.intervalMinutes() != null) website.intervalMinutes = settings.intervalMinutes();
        else if (website.id == null) website.intervalMinutes = 5;
    }
}
