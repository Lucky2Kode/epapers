package com.lucky2kode.epaper.sakshi;

import com.lucky2kode.epaper.common.EpaperDownloader;
import com.lucky2kode.epaper.common.PdfUtils;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Downloads Sakshi ePaper editions via the Sakshi REST API.
 * No browser required — pure HTTP download.
 */
public class SakshiDownloader implements EpaperDownloader {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Override
    public String getName() { return "sakshi"; }

    @Override
    public void setup() {
        System.out.println("[sakshi] Ready (no browser needed).");
    }

    @Override
    public void teardown() {
        // nothing to close
    }

    @Override
    public boolean login() {
        // Sakshi API is publicly accessible — no login required
        System.out.println("[sakshi] No login required.");
        return true;
    }

    @Override
    public List<File> downloadEdition(LocalDate date, String outputDir) {
        String dateStr = date.format(DATE_FMT);
        System.out.println("[sakshi] Downloading edition: " + dateStr + " → " + outputDir);

        try {
            Files.createDirectories(Paths.get(outputDir));

            // Step 1: fetch page list from API
            SakshiApiClient api = new SakshiApiClient();
            List<PageInfo> pages = api.getAllPages(SakshiConfig.EDITION_ID, dateStr);

            if (pages.isEmpty()) {
                System.err.println("[sakshi] No pages found for " + dateStr + " – edition may not be available.");
                return List.of();
            }
            System.out.printf("[sakshi] Found %d pages for \"%s\"%n",
                    pages.size(), pages.get(0).getEditionName());

            // Step 2: download images
            ImageDownloader imgDownloader = new ImageDownloader();
            List<Path> imagePaths = imgDownloader.downloadAll(pages, outputDir, SakshiConfig.RESOLUTION);

            System.out.printf("[sakshi] Downloaded %d/%d pages.%n", imagePaths.size(), pages.size());

            List<File> files = imagePaths.stream().map(Path::toFile).collect(Collectors.toList());

            // Step 3: create combined PDF
            if (SakshiConfig.CREATE_COMBINED_PDF && !files.isEmpty()) {
                String safeDate = dateStr.replace("/", "-");
                String pdfPath  = Paths.get(outputDir, safeDate + " SK.pdf").toString();
                PdfUtils.createCombinedPdf(files, pdfPath);
            }

            return files;

        } catch (Exception e) {
            System.err.println("[sakshi] Error downloading " + dateStr + ": " + e.getMessage());
            return List.of();
        }
    }
}
