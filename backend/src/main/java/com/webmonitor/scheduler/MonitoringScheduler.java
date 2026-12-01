package com.webmonitor.scheduler;

import com.webmonitor.repository.WebsiteRepository;
import com.webmonitor.service.MonitorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class MonitoringScheduler {
    private static final Logger log = LoggerFactory.getLogger(MonitoringScheduler.class);
    private final WebsiteRepository websites;
    private final MonitorService monitor;

    public MonitoringScheduler(WebsiteRepository websites, MonitorService monitor) {
        this.websites = websites;
        this.monitor = monitor;
    }

    @Scheduled(initialDelayString = "${monitor.poll-ms}", fixedDelayString = "${monitor.poll-ms}")
    public void checkActiveWebsites() {
        for (Long id : websites.findActiveIds()) {
            try {
                monitor.check(id, false);
            } catch (RuntimeException ex) {
                log.warn("Scheduled check could not complete for website {}", id, ex);
            }
        }
    }
}
