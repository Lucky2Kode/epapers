package com.lucky2kode.epaper.andhrajyothi;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.options.ScreenshotType;
import com.microsoft.playwright.options.WaitForSelectorState;
import com.microsoft.playwright.options.WaitUntilState;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Captures AndhraJyothi ePaper pages using the AdvancedEPaperDownloader approach:
 *
 *  1. Navigate to NTR_VIJAYAWADA_MAIN, click "1: Page" → lands on first page with pgid in URL.
 *  2. Screenshot the current page.
 *  3. Click the Next button → check if URL changed (pgid updated).
 *     - URL changed  → new page loaded → screenshot → repeat.
 *     - URL unchanged → last page reached → stop.
 *  4. Also track all visited URLs — if a URL is seen again the edition wrapped → stop.
 */
public final class EpaperPageCapture {

    private static final String LIST_URL_TEMPLATE =
            AndhraJyothiConfig.BASE_URL + "/NTR_VIJAYAWADA_MAIN?eid=%d&edate=%s&device=desktop&view=3";

    private static final int SCREENSHOT_JPEG_QUALITY = 82;
    private static final int LOAD_WAIT_MS            = 12_000;
    private static final int LOADING_HIDDEN_WAIT_MS  = 12_000;
    private static final int SETTLE_AFTER_LOAD_MS    = 500;
    private static final int COOKIE_DISMISS_ATTEMPTS = 2;
    private static final int POPUP_DISMISS_ROUNDS    = 2;

    private static final String[] NEXT_SELECTORS = {
            "a[title*='Next' i]",
            "button[title*='Next' i]",
            "a:has-text('Next')",
            "button:has-text('Next')",
            "[aria-label='Next' i]",
            ".next-page",
            "#nextPage",
            "#NextPage",
            ".nav-next",
            "a.next",
            "[class*='next'][class*='page' i]",
            "img[alt*='Next' i]",
    };

    private static final String[] POPUP_DISMISS_SELECTORS = {
            "[role='dialog'] button:has-text('OK')",
            "[role='dialog'] button:has-text('Ok')",
            "[role='dialog'] button:has-text('Close')",
            "[role='dialog'] button:has-text('Got it')",
            "[role='dialog'] a:has-text('Close')",
            "[role='dialog'] [aria-label='Close' i]",
            "[role='dialog'] button.close",
            "[class*='modal' i] button:has-text('OK')",
            "[class*='modal' i] button:has-text('Close')",
            "[class*='modal' i] a:has-text('Close')",
            "[class*='Modal'] button:has-text('OK')",
            "[class*='Modal'] button:has-text('Close')",
    };

    private final Browser browser;

    public EpaperPageCapture(Browser browser) {
        this.browser = browser;
    }

    /**
     * Capture all pages for one edition.
     *
     * @param workDir           directory where JPEG files are written
     * @param dateDdMmYyyy      edition date in DD/MM/YYYY format
     * @param eid               edition id (182 = default / Hyderabad)
     * @param viewportWidth     browser viewport width in CSS pixels
     * @param viewportHeight    browser viewport height in CSS pixels
     * @param deviceScaleFactor device pixel ratio
     * @param maxPages          safety cap
     * @param storageStatePath  optional saved session JSON
     * @param captureSelector   optional CSS selector to screenshot only a specific element
     * @return ordered list of captured JPEG {@link Path}s
     */
    public List<Path> captureEdition(
            Path workDir,
            String dateDdMmYyyy,
            int eid,
            int viewportWidth,
            int viewportHeight,
            double deviceScaleFactor,
            int maxPages,
            Path storageStatePath,
            String captureSelector
    ) throws IOException {
        Files.createDirectories(workDir);

        String url = String.format(LIST_URL_TEMPLATE, eid,
                URLEncoder.encode(dateDdMmYyyy, StandardCharsets.UTF_8));
        System.out.println("[andhrajyothi] Loading page list: " + url);

        BrowserContext context = newBrowserContext(viewportWidth, viewportHeight,
                deviceScaleFactor, storageStatePath);
        Page page = context.newPage();
        page.setDefaultTimeout(90_000);
        page.setDefaultNavigationTimeout(120_000);

        try {
            // Navigate to the page list view
            page.navigate(url, new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED));
            waitForLoadSettled(page);
            waitForViewerReady(page);
            dismissOverlaysBeforeScreenshot(page);

            // Click "1: Page" to land on the first page (URL gains pgid= parameter)
            System.out.println("[andhrajyothi] Clicking first page…");
            if (!clickPageElement(page, 1)) {
                throw new IllegalStateException(
                        "[andhrajyothi] Could not find '1: Page' element – check date/eid.");
            }
            waitForLoadSettled(page);
            waitForViewerReady(page);
            page.waitForTimeout(SETTLE_AFTER_LOAD_MS);
            dismissOverlaysBeforeScreenshot(page);

            System.out.println("[andhrajyothi] First page URL: " + page.url());

            // --- Main capture loop (AdvancedEPaperDownloader URL-change approach) ---
            List<Path> pages     = new ArrayList<>();
            Set<String> visitedUrls = new HashSet<>();

            for (int i = 0; i < maxPages; i++) {
                String currentUrl = page.url();

                // If we've been here before the edition has wrapped → stop
                if (!visitedUrls.add(currentUrl)) {
                    System.out.println("[andhrajyothi] URL already visited – edition ended at "
                            + pages.size() + " pages.");
                    break;
                }

                // Screenshot current page
                Path img = workDir.resolve(String.format(Locale.US, "page_%04d.jpg", i + 1));
                takeHighResShot(page, img, captureSelector);
                pages.add(img);
                System.out.printf("[andhrajyothi] Page %d captured → %s%n",
                        i + 1, img.getFileName());

                // Click Next and check whether URL actually changed
                String urlBeforeNext = page.url();
                if (!clickNext(page)) {
                    System.out.println("[andhrajyothi] No Next button – reached last page.");
                    break;
                }
                waitForLoadSettled(page);
                waitForViewerReady(page);
                page.waitForTimeout(SETTLE_AFTER_LOAD_MS);
                dismissOverlaysBeforeScreenshot(page);

                if (page.url().equals(urlBeforeNext)) {
                    System.out.println("[andhrajyothi] URL unchanged after Next – reached last page.");
                    break;
                }
            }

            if (pages.isEmpty()) {
                throw new IllegalStateException(
                        "[andhrajyothi] No pages captured for " + dateDdMmYyyy);
            }
            System.out.println("[andhrajyothi] Captured " + pages.size() + " page(s).");
            return pages;

        } finally {
            context.close();
        }
    }

    // ------------------------------------------------------------------
    // Page element click (for initial "1: Page" landing)
    // ------------------------------------------------------------------

    private static boolean clickPageElement(Page page, int pageNum) {
        String target = pageNum + ": Page";
        try {
            Locator loc = page.getByText(target,
                    new Page.GetByTextOptions().setExact(true)).first();
            if (loc.isVisible()) {
                loc.click(new Locator.ClickOptions().setTimeout(5_000));
                return true;
            }
        } catch (Exception ignored) { }

        // JS fallback
        try {
            page.evaluate(
                    "(function() {" +
                    "  var target = '" + target + "';" +
                    "  var els = document.querySelectorAll('*');" +
                    "  for (var i = 0; i < els.length; i++) {" +
                    "    if ((els[i].innerText || '').trim() === target) {" +
                    "      els[i].click(); return;" +
                    "    }" +
                    "  }" +
                    "})()"
            );
            return true;
        } catch (Exception ignored) { }
        return false;
    }

    // ------------------------------------------------------------------
    // Next button navigation
    // ------------------------------------------------------------------

    private static boolean clickNext(Page page) {
        for (String sel : NEXT_SELECTORS) {
            try {
                Locator loc = page.locator(sel).first();
                if (loc.isVisible()) {
                    if (!loc.isEnabled()) {
                        // Button exists but disabled → last page
                        return false;
                    }
                    loc.click();
                    waitForLoadSettled(page);
                    return true;
                }
            } catch (Exception ignored) { }
        }
        // Fallback: ArrowRight key
        try {
            page.keyboard().press("ArrowRight");
            waitForLoadSettled(page);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // ------------------------------------------------------------------
    // Browser context
    // ------------------------------------------------------------------

    private BrowserContext newBrowserContext(int viewportWidth, int viewportHeight,
            double deviceScaleFactor, Path storageStatePath) throws IOException {
        var options = new Browser.NewContextOptions()
                .setViewportSize(viewportWidth, viewportHeight)
                .setDeviceScaleFactor(deviceScaleFactor)
                .setLocale("en-IN");
        if (storageStatePath != null && Files.isRegularFile(storageStatePath)) {
            options.setStorageStatePath(storageStatePath.toAbsolutePath());
        }
        return browser.newContext(options);
    }

    // ------------------------------------------------------------------
    // Overlay / popup dismissal
    // ------------------------------------------------------------------

    private static void dismissCookieBannerIfPresent(Page page) {
        final String[] scopedSelectors = {
                "div:has-text(\"This website is using cookies.\") >> a:has-text('Continue')",
                "div:has-text(\"This website is using cookies\") >> a:has-text('Continue')",
                "div:has-text(\"using cookies\") >> a:has-text('Continue')",
        };
        for (int attempt = 0; attempt < COOKIE_DISMISS_ATTEMPTS; attempt++) {
            Locator heading = page.locator("text=/This website is using cookies/i").first();
            if (!heading.isVisible()) return;
            for (String sel : scopedSelectors) {
                try {
                    Locator loc = page.locator(sel).first();
                    if (loc.isVisible()) {
                        loc.click(new Locator.ClickOptions().setForce(true).setTimeout(2_500));
                        page.waitForTimeout(180);
                        break;
                    }
                } catch (Exception ignored) { }
            }
            page.waitForTimeout(80);
        }
    }

    private static void dismissOverlaysBeforeScreenshot(Page page) {
        dismissCookieBannerIfPresent(page);
        for (int round = 0; round < POPUP_DISMISS_ROUNDS; round++) {
            page.keyboard().press("Escape");
            page.waitForTimeout(80);
            boolean any = false;
            for (String sel : POPUP_DISMISS_SELECTORS) {
                try {
                    Locator loc = page.locator(sel).first();
                    if (loc.isVisible()) {
                        loc.click(new Locator.ClickOptions().setForce(true).setTimeout(1_200));
                        any = true;
                    }
                } catch (Exception ignored) { }
            }
            if (!any) break;
            page.waitForTimeout(180);
        }
    }

    // ------------------------------------------------------------------
    // Wait helpers
    // ------------------------------------------------------------------

    private static void waitForLoadSettled(Page page) {
        try {
            page.waitForLoadState(LoadState.LOAD,
                    new Page.WaitForLoadStateOptions().setTimeout(LOAD_WAIT_MS));
        } catch (Exception ignored) {
            page.waitForTimeout(200);
        }
    }

    private static void waitForViewerReady(Page page) {
        try {
            page.locator("text=Loading...").first().waitFor(
                    new Locator.WaitForOptions()
                            .setState(WaitForSelectorState.HIDDEN)
                            .setTimeout(LOADING_HIDDEN_WAIT_MS));
        } catch (Exception ignored) {
            page.waitForTimeout(350);
        }
    }

    // ------------------------------------------------------------------
    // Screenshot
    // ------------------------------------------------------------------

    private static void takeHighResShot(Page page, Path imagePath,
                                         String captureSelector) throws IOException {
        if (captureSelector != null && !captureSelector.isBlank()) {
            Locator el = page.locator(captureSelector).first();
            el.waitFor(new Locator.WaitForOptions()
                    .setState(WaitForSelectorState.VISIBLE).setTimeout(25_000));
            el.screenshot(new Locator.ScreenshotOptions()
                    .setPath(imagePath)
                    .setType(ScreenshotType.JPEG)
                    .setQuality(SCREENSHOT_JPEG_QUALITY));
        } else {
            page.screenshot(new Page.ScreenshotOptions()
                    .setPath(imagePath)
                    .setFullPage(true)
                    .setType(ScreenshotType.JPEG)
                    .setQuality(SCREENSHOT_JPEG_QUALITY));
        }
    }
}
