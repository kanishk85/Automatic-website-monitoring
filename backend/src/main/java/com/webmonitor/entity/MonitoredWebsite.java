package com.webmonitor.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Entity
public class MonitoredWebsite {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    public MonitorAccount owner;
    @Version
    public long version;
    @Column(nullable = false, length = 120)
    public String name;
    @Column(nullable = false, length = 2048)
    public String url;
    public int intervalMinutes;
    public boolean active = true;
    @Column(columnDefinition = "LONGTEXT")
    public String previousContent;
    public String previousScreenshotPath;
    public Instant lastCheckedAt;
    public Instant lastAttemptAt;
    @Column(length = 500)
    public String lastError;
    @Column(nullable = false, updatable = false)
    public Instant createdAt = Instant.now();
    @OneToMany(mappedBy = "website", cascade = CascadeType.REMOVE)
    private List<ChangeEvent> changes = new ArrayList<>();

    public Long getId() {
        return id;
    }

    public Instant latestAttempt() {
        return lastAttemptAt == null ? lastCheckedAt : lastAttemptAt;
    }

    public boolean isDue(Instant now) {
        Instant latestAttempt = latestAttempt();
        return active && (latestAttempt == null ||
                !latestAttempt.plus(intervalMinutes, ChronoUnit.MINUTES).isAfter(now));
    }
}
