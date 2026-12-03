package com.webmonitor.service;

import com.webmonitor.dto.ApiModels.*;
import com.webmonitor.entity.MonitoredWebsite;
import com.webmonitor.repository.AccountRepository;
import com.webmonitor.repository.ChangeRepository;
import com.webmonitor.repository.WebsiteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

@Service
@Transactional(readOnly = true)
public class WebsiteService {
    private static final int WEBSITE_LIMIT = 2;
    private final AccountRepository accounts;
    private final WebsiteRepository websites;
    private final ChangeRepository changes;

    public WebsiteService(WebsiteRepository websites, ChangeRepository changes, AccountRepository accounts) {
        this.accounts = accounts;
        this.websites = websites;
        this.changes = changes;
    }

    public List<Website> list(String email) {
        return websites.findByOwnerEmailOrderByCreatedAtDescIdDesc(email).stream().map(this::view).toList();
    }

    public Website get(long id, String email) {
        return view(requireOwnedWebsite(id, email));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Website add(WebsiteSettings settings, String email) {
        var account = accounts.lockByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(UNAUTHORIZED, "Sign in again."));
        if (websites.countByOwnerId(account.id) >= WEBSITE_LIMIT) {
            throw new ResponseStatusException(CONFLICT,
                    "You can track up to 2 websites per account. Delete one to add another.");
        }
        MonitoredWebsite website = new MonitoredWebsite();
        website.owner = account;
        applySettings(website, settings);
        return view(websites.save(website));
    }

    @Transactional
    public Website update(long id, WebsiteSettings settings, String email) {
        MonitoredWebsite website = requireOwnedWebsite(id, email);
        applySettings(website, settings);
        return view(website);
    }

    @Transactional
    public Website setActive(long id, boolean active, String email) {
        MonitoredWebsite website = requireOwnedWebsite(id, email);
        website.active = active;
        return view(website);
    }

    @Transactional
    public void delete(long id, String email) {
        websites.delete(requireOwnedWebsite(id, email));
    }

    public List<ChangeSummary> history(long id, String email) {
        requireOwnedWebsite(id, email);
        return changes.findByWebsiteIdOrderByDetectedAtDescIdDesc(id);
    }

    public ChangeDetails change(long id, String email) {
        var event = changes.findByIdAndWebsiteOwnerEmail(id, email)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Change not found."));
        return new ChangeDetails(event.id, event.website.getId(), event.previousScreenshotPath,
                event.newScreenshotPath, event.previousContent, event.newContent, event.detectedAt);
    }

    public void checkScreenshotAccess(String filename, String email) {
        if (!websites.existsByOwnerEmailAndPreviousScreenshotPath(email, filename)
                && !changes.hasScreenshot(email, filename)) {
            throw new ResponseStatusException(NOT_FOUND, "Screenshot not found.");
        }
    }

    private MonitoredWebsite requireOwnedWebsite(long id, String email) {
        return websites.findByIdAndOwnerEmail(id, email)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Website not found."));
    }

    MonitoredWebsite requireWebsite(long id) {
        return websites.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Website not found."));
    }

    Website view(MonitoredWebsite website) {
        return Website.from(website, changes.countByWebsiteId(website.id));
    }

    private void applySettings(MonitoredWebsite website, WebsiteSettings settings) {
        String url = PublicDestination.normalizeUrl(settings.url());
        if (!url.equals(website.url)) {
            PublicDestination.validateUrl(url);
            website.url = url;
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
