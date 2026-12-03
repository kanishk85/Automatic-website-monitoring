package com.webmonitor.service;

import com.webmonitor.dto.ApiModels.CheckResult;
import com.webmonitor.entity.ChangeEvent;
import com.webmonitor.entity.MonitoredWebsite;
import com.webmonitor.repository.ChangeRepository;
import com.webmonitor.repository.WebsiteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;

@Service
public class MonitorService {
    private static final Logger log = LoggerFactory.getLogger(MonitorService.class);
    private final Set<Long> inProgress = ConcurrentHashMap.newKeySet();
    private final Semaphore browserSlots = new Semaphore(2);
    private final WebsiteRepository websites;
    private final WebsiteService websiteService;
    private final ChangeRepository changes;
    private final PageCapture capture;
    private final ScreenshotStorage screenshots;
    private final TransactionTemplate transaction;

    public MonitorService(WebsiteRepository websites, WebsiteService websiteService, ChangeRepository changes,
                          PageCapture capture, ScreenshotStorage screenshots, PlatformTransactionManager manager) {
        this.websites = websites;
        this.websiteService = websiteService;
        this.changes = changes;
        this.capture = capture;
        this.screenshots = screenshots;
        this.transaction = new TransactionTemplate(manager);
    }

    public CheckResult check(long id, boolean manual) {
        if (!inProgress.add(id)) return busy(id);
        try {
            MonitoredWebsite website = websiteService.requireWebsite(id);
            if (!manual && !website.isDue(Instant.now())) return null;
            if (!browserSlots.tryAcquire()) return busy(id);
            try {
                return captureAndSave(website);
            } finally {
                browserSlots.release();
            }
        } finally {
            inProgress.remove(id);
        }
    }

    private CheckResult captureAndSave(MonitoredWebsite website) {
        PageCapture.Snapshot snapshot;
        String filename;
        try {
            String previousText = screenshots.exists(website.previousScreenshotPath) ? website.previousContent : null;
            snapshot = capture.capture(website.url, previousText);
        } catch (IOException ex) {
            log.debug("Capture failed for website {}", website.id, ex);
            return recordFailure(website, ex.getMessage());
        }
        try {
            filename = snapshot.screenshot() == null ? null : screenshots.save(snapshot.screenshot());
        } catch (IOException ex) {
            log.warn("Could not save screenshot for website {}", website.id, ex);
            return recordFailure(website, "Could not save the screenshot.");
        }

        CheckResult result;
        try {
            result = transaction.execute(status -> saveSuccessfulCheck(website, snapshot, filename));
        } catch (OptimisticLockingFailureException ex) {
            result = skipped();
        }
        if ("skipped".equals(result.outcome()) && filename != null) {
            try {
                screenshots.delete(filename);
            } catch (IOException ex) {
                log.warn("Could not remove unused screenshot {}", filename, ex);
            }
        }
        return result;
    }

    private CheckResult saveSuccessfulCheck(MonitoredWebsite start, PageCapture.Snapshot snapshot, String filename) {
        MonitoredWebsite website = currentVersion(start);
        if (website == null) return skipped();
        Instant now = Instant.now();
        String outcome = "unchanged";
        String message = "No content change detected.";
        if (filename != null) {
            if (website.previousContent == null) {
                outcome = "baseline";
                message = "Initial screenshot and content saved.";
            } else if (!website.previousContent.equals(snapshot.text())) {
                ChangeEvent event = new ChangeEvent();
                event.website = website;
                event.previousScreenshotPath = website.previousScreenshotPath;
                event.previousContent = website.previousContent;
                event.newScreenshotPath = filename;
                event.newContent = snapshot.text();
                event.detectedAt = now;
                changes.save(event);
                outcome = "changed";
                message = "A content change was recorded.";
            } else {
                message = "No content change detected. A replacement screenshot was saved.";
            }
            website.previousContent = snapshot.text();
            website.previousScreenshotPath = filename;
        }
        website.lastCheckedAt = now;
        website.lastAttemptAt = null;
        website.lastError = null;
        return new CheckResult(outcome, websiteService.view(website), message);
    }

    private CheckResult recordFailure(MonitoredWebsite start, String message) {
        String reason = message == null || message.length() > 500 ? "The website check failed." : message;
        try {
            return transaction.execute(status -> {
                MonitoredWebsite website = currentVersion(start);
                if (website == null) return skipped();
                website.lastAttemptAt = Instant.now();
                website.lastError = reason;
                return new CheckResult("failed", websiteService.view(website), reason);
            });
        } catch (OptimisticLockingFailureException ex) {
            return skipped();
        }
    }

    private MonitoredWebsite currentVersion(MonitoredWebsite start) {
        return websites.findById(start.id).filter(site -> site.version == start.version).orElse(null);
    }

    private CheckResult busy(long id) {
        return new CheckResult("busy", websiteService.view(websiteService.requireWebsite(id)), "A check is already running or the browser is busy.");
    }

    private CheckResult skipped() {
        return new CheckResult("skipped", null, "Website settings changed during the check. Check again for a new result.");
    }
}
