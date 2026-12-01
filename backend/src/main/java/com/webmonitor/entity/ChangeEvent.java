package com.webmonitor.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
public class ChangeEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "website_id", nullable = false)
    public MonitoredWebsite website;
    @Column(nullable = false)
    public String previousScreenshotPath;
    @Column(nullable = false)
    public String newScreenshotPath;
    @Column(nullable = false, columnDefinition = "LONGTEXT")
    public String previousContent;
    @Column(nullable = false, columnDefinition = "LONGTEXT")
    public String newContent;
    @Column(nullable = false)
    public Instant detectedAt;
}
