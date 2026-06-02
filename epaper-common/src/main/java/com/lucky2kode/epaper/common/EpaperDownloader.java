package com.lucky2kode.epaper.common;

import java.io.File;
import java.time.LocalDate;
import java.util.List;

/**
 * Contract for all ePaper downloader implementations.
 *
 * Lifecycle per run:
 *   1. setup()   – start browser / HTTP client
 *   2. login()   – authenticate; returns false on failure
 *   3. downloadEdition() – called once per date
 *   4. teardown() – always called in a finally block
 */
public interface EpaperDownloader {

    /** Short, lowercase identifier used as subfolder name (e.g. "eenadu", "sakshi"). */
    String getName();

    /** Initialise browser / HTTP client. */
    void setup();

    /** Release resources. Always call in a finally block. */
    void teardown();

    /**
     * Authenticate. Returns true on success.
     * Implementations that are not yet built should return false with a clear message.
     */
    boolean login();

    /**
     * Download a single edition and return the saved files.
     *
     * @param date      edition date
     * @param outputDir full path where pages and PDF should be saved
     *                  (e.g. "./downloads/eenadu/01-05-2026")
     * @return list of downloaded image files; empty on failure or if not implemented
     */
    List<File> downloadEdition(LocalDate date, String outputDir);
}
