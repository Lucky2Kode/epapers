package com.lucky2kode.epaper.sakshi;

import java.io.File;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Standalone entry point for the Sakshi ePaper downloader.
 *
 * Usage:
 *   java -jar sakshi.jar                          # today
 *   java -jar sakshi.jar 01/06/2026               # single date (DD/MM/YYYY)
 *   java -jar sakshi.jar 01/06/2026 30/06/2026    # date range (inclusive)
 *   java -jar sakshi.jar 06/2026                  # entire month (MM/YYYY)
 *
 * Downloads to: ./downloads/sakshi/DD-MM-YYYY/
 */
public class SakshiMain {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public static void main(String[] args) {
        List<LocalDate> dates = parseDates(args);

        System.out.println("=================================================");
        System.out.println("  Sakshi ePaper Downloader");
        System.out.println("=================================================");
        System.out.println("  Dates      : " + dates.size() + " edition(s)");
        System.out.println("  Edition ID : " + SakshiConfig.EDITION_ID);
        System.out.println("  Resolution : " + SakshiConfig.RESOLUTION);
        System.out.println("  Output dir : " + SakshiConfig.BASE_OUTPUT_DIR + "/sakshi/");
        System.out.println("=================================================\n");

        SakshiDownloader downloader = new SakshiDownloader();
        downloader.setup();

        int success = 0, fail = 0;
        for (int i = 0; i < dates.size(); i++) {
            LocalDate date    = dates.get(i);
            String safeDate   = date.format(DateTimeFormatter.ofPattern("dd-MM-yyyy"));
            String outputDir  = Paths.get(SakshiConfig.BASE_OUTPUT_DIR, "sakshi", safeDate).toString();

            System.out.printf("%n[%d/%d] %s → %s%n", i + 1, dates.size(), safeDate, outputDir);
            List<File> files = downloader.downloadEdition(date, outputDir);
            if (files.isEmpty()) fail++; else success++;
        }

        System.out.printf("%nDone – Success: %d | Failed: %d%n", success, fail);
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
            System.out.println("[main] Range mode: " + first + " to " + args[1]
                    + " (" + dates.size() + " days)");
            return dates;
        }

        System.out.println("[main] Single date: " + first);
        return List.of(start);
    }
}
