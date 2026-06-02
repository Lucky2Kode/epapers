package com.lucky2kode.epaper.eenadu;

import java.io.File;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Standalone entry point for the Eenadu ePaper downloader.
 *
 * Usage:
 *   java -jar eenadu.jar                          # today
 *   java -jar eenadu.jar 02/05/2026               # single date (DD/MM/YYYY)
 *   java -jar eenadu.jar 01/05/2026 31/05/2026    # date range (inclusive)
 *   java -jar eenadu.jar 05/2026                  # entire month (MM/YYYY)
 *   java -jar eenadu.jar --user x@y.com --pass pw 02/05/2026
 *
 * Downloads to: ./downloads/eenadu/DD-MM-YYYY/
 */
public class EenaduMain {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public static void main(String[] args) {
        args = parseCredentialArgs(args);
        List<LocalDate> dates = parseDates(args);

        System.out.println("=================================================");
        System.out.println("  Eenadu ePaper Downloader");
        System.out.println("=================================================");
        System.out.println("  Dates      : " + dates.size() + " edition(s)");
        System.out.println("  Edition ID : " + EenaduConfig.EDITION_ID);
        System.out.println("  Output dir : " + EenaduConfig.BASE_OUTPUT_DIR + "/eenadu/");
        System.out.println("  Headless   : " + EenaduConfig.HEADLESS);
        System.out.println("=================================================\n");

        EenaduDownloader downloader = new EenaduDownloader();
        try {
            downloader.setup();
            if (!downloader.login()) {
                System.err.println("Login failed. Exiting.");
                System.exit(1);
            }

            int success = 0, fail = 0;
            for (int i = 0; i < dates.size(); i++) {
                LocalDate date = dates.get(i);
                String safeDate = date.format(DateTimeFormatter.ofPattern("dd-MM-yyyy"));
                String outputDir = Paths.get(EenaduConfig.BASE_OUTPUT_DIR, "eenadu", safeDate).toString();

                System.out.printf("%n[%d/%d] %s → %s%n", i + 1, dates.size(), safeDate, outputDir);
                List<File> files = downloader.downloadEdition(date, outputDir);
                if (files.isEmpty()) fail++; else success++;
            }

            System.out.printf("%nDone – Success: %d | Failed: %d%n", success, fail);
        } finally {
            downloader.teardown();
        }
    }

    static List<LocalDate> parseDates(String[] args) {
        if (args.length == 0) return List.of(LocalDate.now());

        String first = args[0];
        if (first.matches("\\d{2}/\\d{4}")) {
            YearMonth ym = YearMonth.parse(first, DateTimeFormatter.ofPattern("MM/yyyy"));
            List<LocalDate> dates = new ArrayList<>();
            for (int d = 1; d <= ym.lengthOfMonth(); d++) dates.add(ym.atDay(d));
            System.out.println("[main] Month mode: " + first + " (" + dates.size() + " days)");
            return dates;
        }

        LocalDate start = LocalDate.parse(first, DATE_FMT);
        if (args.length >= 2 && args[1].matches("\\d{2}/\\d{2}/\\d{4}")) {
            LocalDate end = LocalDate.parse(args[1], DATE_FMT);
            if (end.isBefore(start)) {
                System.err.println("ERROR: end date is before start date.");
                System.exit(1);
            }
            List<LocalDate> dates = new ArrayList<>();
            for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) dates.add(d);
            System.out.println("[main] Range mode: " + first + " to " + args[1] + " (" + dates.size() + " days)");
            return dates;
        }

        System.out.println("[main] Single date: " + first);
        return List.of(start);
    }

    static String[] parseCredentialArgs(String[] args) {
        List<String> remaining = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            if ("--user".equals(args[i]) && i + 1 < args.length) {
                EenaduConfig.USERNAME = args[++i];
                System.out.println("[main] Username overridden via --user.");
            } else if ("--pass".equals(args[i]) && i + 1 < args.length) {
                EenaduConfig.PASSWORD = args[++i];
                System.out.println("[main] Password overridden via --pass.");
            } else {
                remaining.add(args[i]);
            }
        }
        return remaining.toArray(new String[0]);
    }
}
