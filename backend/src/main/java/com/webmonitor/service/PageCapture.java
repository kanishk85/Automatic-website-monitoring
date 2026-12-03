package com.webmonitor.service;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.Proxy;
import com.microsoft.playwright.options.ServiceWorkerPolicy;
import com.microsoft.playwright.options.WaitUntilState;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Component
public class PageCapture {
    private static final Pattern WHITESPACE = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern NETWORK_ERROR = Pattern.compile("net::ERR_[A-Z0-9_]+");
    private final int renderWaitMs;

    public PageCapture(@Value("${monitor.render-wait-ms}") int renderWaitMs) {
        this.renderWaitMs = Math.clamp(renderWaitMs, 0, 10_000);
    }

    public record Snapshot(String text, byte[] screenshot) {}

    public Snapshot capture(String url, String previousText) throws IOException {
        try (BrowserProxy proxy = new BrowserProxy();
             Playwright playwright = Playwright.create(new Playwright.CreateOptions()
                     .setEnv(Map.of("PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD", "1")));
             Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
                     .setProxy(new Proxy(proxy.address()).setBypass("<-loopback>"))
                     .setTimeout(15_000)
                     .setArgs(List.of("--disable-quic", "--force-webrtc-ip-handling-policy=disable_non_proxied_udp",
                             "--host-resolver-rules=MAP * ~NOTFOUND, EXCLUDE 127.0.0.1")))) {
            try (BrowserContext context = browser.newContext(new Browser.NewContextOptions()
                    .setServiceWorkers(ServiceWorkerPolicy.BLOCK)
                    .setAcceptDownloads(false)
                    .setViewportSize(1280, 800))) {
                context.route("**/*", route -> {
                    String requestUrl = route.request().url();
                    if (requestUrl.startsWith("https://") || requestUrl.startsWith("http://")) route.resume();
                    else route.abort();
                });
                Page page = context.newPage();
                Response response = page.navigate(url, new Page.NavigateOptions()
                        .setWaitUntil(WaitUntilState.DOMCONTENTLOADED).setTimeout(20_000));
                if (response == null || !response.ok()
                        || "challenge".equalsIgnoreCase(response.headerValue("cf-mitigated"))) {
                    throw new IOException(response == null || response.ok()
                            ? "The website did not return accessible page content."
                            : "The website returned HTTP " + response.status() + ".");
                }
                // Give scripts time to render data fetched after DOMContentLoaded.
                if (renderWaitMs > 0) page.waitForTimeout(renderWaitMs);
                String visibleText = page.locator("body").innerText(new Locator.InnerTextOptions().setTimeout(5_000));
                if (visibleText.length() > 2_000_000) {
                    throw new IOException("The page text is too large to save.");
                }
                String text = normalize(visibleText);
                byte[] screenshot = text.equals(previousText) ? null
                        : page.screenshot(new Page.ScreenshotOptions().setTimeout(5_000));
                return new Snapshot(text, screenshot);
            }
        } catch (TimeoutError ex) {
            throw new IOException("The website check timed out.", ex);
        } catch (PlaywrightException ex) {
            String message = ex.getMessage();
            if (message != null && message.contains("Executable doesn't exist")) {
                throw new IOException("Chromium is missing. Install it using the README command.", ex);
            }
            var error = NETWORK_ERROR.matcher(message == null ? "" : message);
            String reason = error.find() ? "Chromium could not open the page (" + error.group() + ")."
                    : "Chromium could not open the page. Check the URL and website access.";
            throw new IOException(reason, ex);
        }
    }

    static String normalize(String text) {
        return WHITESPACE.matcher(text).replaceAll(" ").strip();
    }
}
