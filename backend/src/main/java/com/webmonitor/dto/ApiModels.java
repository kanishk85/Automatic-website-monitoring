package com.webmonitor.dto;

import com.webmonitor.entity.MonitoredWebsite;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class ApiModels {
    private ApiModels() {}

    public record WebsiteSettings(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Size(max = 2048) String url,
            @Min(1) @Max(1440) Integer intervalMinutes) {}

    public record Website(Long id, String name, String url, int intervalMinutes, boolean active,
                          Instant lastCheckedAt, Instant lastAttemptAt, Instant createdAt,
                          String lastError, long changeCount, String screenshotPath) {
        public static Website from(MonitoredWebsite site, long changeCount) {
            return new Website(site.id, site.name, site.url, site.intervalMinutes, site.active,
                    site.lastCheckedAt, site.latestAttempt(), site.createdAt, site.lastError,
                    changeCount, site.previousScreenshotPath);
        }
    }

    public record ChangeSummary(Long id, String previousScreenshotPath, String newScreenshotPath,
                                Instant detectedAt) {}

    public record ChangeDetails(Long id, Long websiteId, String previousScreenshotPath,
                                String newScreenshotPath, String previousContent, String newContent,
                                Instant detectedAt) {}

    public record CheckResult(String outcome, Website website, String message) {}
    public record ApiError(String message) {}
}
