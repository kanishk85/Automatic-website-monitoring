package com.webmonitor.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.LinkOption;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.springframework.http.HttpStatus.NOT_FOUND;

@Component
public class ScreenshotStorage {
    private static final Pattern PNG_NAME = Pattern.compile(
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.png");
    private final Path directory;

    public ScreenshotStorage(@Value("${monitor.screenshot-directory}") String directory) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
    }

    String save(byte[] screenshot) throws IOException {
        Files.createDirectories(directory);
        String filename = UUID.randomUUID() + ".png";
        Path file = directory.resolve(filename);
        try {
            Files.write(file, screenshot, StandardOpenOption.CREATE_NEW);
        } catch (IOException ex) {
            if (!(ex instanceof java.nio.file.FileAlreadyExistsException)) Files.deleteIfExists(file);
            throw ex;
        }
        return filename;
    }

    void delete(String filename) throws IOException {
        Files.deleteIfExists(directory.resolve(filename));
    }

    boolean exists(String filename) {
        return filename != null && PNG_NAME.matcher(filename).matches()
                && Files.isRegularFile(directory.resolve(filename), LinkOption.NOFOLLOW_LINKS);
    }

    public Resource load(String filename) {
        if (!exists(filename)) {
            throw new ResponseStatusException(NOT_FOUND, "Screenshot not found.");
        }
        return new FileSystemResource(directory.resolve(filename));
    }
}
