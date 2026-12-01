package com.webmonitor.controller;

import com.webmonitor.dto.ApiModels.ChangeDetails;
import com.webmonitor.service.ScreenshotStorage;
import com.webmonitor.service.WebsiteService;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ChangeController {
    private final WebsiteService websites;
    private final ScreenshotStorage screenshots;

    public ChangeController(WebsiteService websites, ScreenshotStorage screenshots) {
        this.websites = websites;
        this.screenshots = screenshots;
    }

    @GetMapping("/changes/{id}")
    public ChangeDetails getChange(@PathVariable long id) {
        return websites.change(id);
    }

    @GetMapping(value = "/screenshots/{filename}", produces = MediaType.IMAGE_PNG_VALUE)
    public Resource screenshot(@PathVariable String filename) {
        return screenshots.load(filename);
    }
}
