package com.lucky2kode.epaper.andhrajyothi;

import com.lucky2kode.epaper.common.EpaperDownloader;
import com.lucky2kode.epaper.common.PdfUtils;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Playwright;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Downloads AndhraJyothi ePaper editions using Playwright (screenshot-based; no login required).
 *
 * NOTE: On first run, install the Chromium browser binary once:
 *   mvn exec:java@install-browsers -pl epaper-andhrajyothi
 */
public class AndhraJyothiDownloader implements EpaperDownloader {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private Playwright playwright;
    private Browser browser;

    // ------------------------------------------------------------------
    // EpaperDownloader contract
    // ------------------------------------------------------------------

    @Override
    public String getName() { return "andhrajyothi"; }

    @Override
    public void setup() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
                .setHeadless(AndhraJyothiConfig.HEADLESS)
                .setArgs(List.of(
                        "--disable-blink-features=AutomationControlled",
                        "--no-sandbox",
                        "--disable-dev-shm-usage"
                )));
        System.out.println("[andhrajyothi] Playwright browser ready (headless="
                + AndhraJyothiConfig.HEADLESS + ")");
    }

    @Override
    public void teardown() {
        if (browser != null)     { browser.close();     browser    = null; }
        if (playwright != null)  { playwright.close();  playwright = null; }
        System.out.println("[andhrajyothi] Browser closed.");
    }

    @Override
    public boolean login() {
        // The AndhraJyothi FullPage viewer is publicly accessible – no credentials needed.
        System.out.println("[andhrajyothi] No login required.");
        return true;
    }

    @Override
    public List<File> downloadEdition(LocalDate date, String outputDir) {
        String dateStr = date.format(DATE_FMT);
        System.out.println("[andhrajyothi] Downloading edition: " + dateStr + " → " + outputDir);

        Path outPath = Paths.get(outputDir);
        try {
            Files.createDirectories(outPath);

            EpaperPageCapture capture = new EpaperPageCapture(browser);
            List<Path> pages = capture.captureEdition(
                    outPath,
                    dateStr,
                    AndhraJyothiConfig.EDITION_ID,
                    AndhraJyothiConfig.VIEWPORT_WIDTH,
                    AndhraJyothiConfig.VIEWPORT_HEIGHT,
                    AndhraJyothiConfig.DEVICE_SCALE_FACTOR,
                    AndhraJyothiConfig.MAX_PAGES,
                    null,   // no saved session file
                    null    // full-page screenshot (not element-scoped)
            );

            System.out.println("[andhrajyothi] Captured " + pages.size() + " page(s).");
            List<File> files = pages.stream().map(Path::toFile).collect(Collectors.toList());

            if (AndhraJyothiConfig.CREATE_COMBINED_PDF && !files.isEmpty()) {
                String safeDate = dateStr.replace("/", "-");
                String pdfPath = outPath.resolve(safeDate + " AJ.pdf").toString();
                PdfUtils.createCombinedPdf(files, pdfPath);
            }

            return files;

        } catch (Exception e) {
            System.err.println("[andhrajyothi] Error downloading " + dateStr + ": " + e.getMessage());
            return List.of();
        }
    }
}
