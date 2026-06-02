package com.lucky2kode.epaper.sakshi;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** Downloads newspaper page images from Sakshi CDN URLs with retry support. */
public class ImageDownloader {

    private static final int  MAX_RETRIES    = 3;
    private static final long RETRY_DELAY_MS = 1_500;

    private final HttpClient httpClient;

    public ImageDownloader() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(30))
                .followRedirects(HttpClient.Redirect.ALWAYS)
                .build();
    }

    /**
     * Downloads all pages and returns local file paths in page order.
     *
     * @param pages      page metadata from the API
     * @param outputDir  directory to save images into
     * @param resolution desired quality
     */
    public List<Path> downloadAll(List<PageInfo> pages, String outputDir,
                                   PageInfo.Resolution resolution) throws IOException {
        Files.createDirectories(Paths.get(outputDir));
        List<Path> downloaded = new ArrayList<>();

        for (int i = 0; i < pages.size(); i++) {
            String url = pages.get(i).getImageUrl(resolution);
            if (url == null || url.isBlank()) {
                System.out.printf("[sakshi]   [SKIP] Page %d/%d – no URL%n", i + 1, pages.size());
                continue;
            }

            String ext  = url.toLowerCase().endsWith(".png") ? ".png" : ".jpg";
            Path   dest = Paths.get(outputDir, String.format("page_%03d%s", i + 1, ext));

            System.out.printf("[sakshi]   [%d/%d] %s%n", i + 1, pages.size(), dest.getFileName());
            try {
                downloadWithRetry(url, dest);
                downloaded.add(dest);
            } catch (Exception e) {
                System.err.printf("[sakshi]   [ERROR] Page %d: %s%n", i + 1, e.getMessage());
            }
        }
        return downloaded;
    }

    private void downloadWithRetry(String url, Path dest) throws Exception {
        Exception last = null;
        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
            try {
                downloadFile(url, dest);
                return;
            } catch (Exception e) {
                last = e;
                if (attempt < MAX_RETRIES) {
                    System.err.printf("[sakshi]     Retry %d/%d%n", attempt, MAX_RETRIES - 1);
                    Thread.sleep(RETRY_DELAY_MS);
                }
            }
        }
        throw last;
    }

    private void downloadFile(String url, Path dest) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(120))
                .header("User-Agent",
                        "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) "
                        + "AppleWebKit/537.36 Chrome/120.0 Safari/537.36")
                .header("Referer", SakshiConfig.BASE_URL)
                .GET()
                .build();

        HttpResponse<byte[]> response =
                httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());

        if (response.statusCode() != 200)
            throw new IOException("HTTP " + response.statusCode() + " for " + url);
        if (response.body().length == 0)
            throw new IOException("Empty response for " + url);

        Files.write(dest, response.body());
    }
}
