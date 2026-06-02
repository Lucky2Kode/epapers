package com.lucky2kode.epaper.runner;

import com.lucky2kode.epaper.andhrajyothi.AndhraJyothiDownloader;
import com.lucky2kode.epaper.common.EpaperDownloader;
import com.lucky2kode.epaper.eenadu.EenaduConfig;
import com.lucky2kode.epaper.eenadu.EenaduDownloader;
import com.lucky2kode.epaper.sakshi.SakshiDownloader;

import java.io.File;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Unified ePaper runner – downloads one or more papers for a given date / range / month.
 *
 * Usage:
 *   java -jar epaper-runner.jar                                  # all papers, today
 *   java -jar epaper-runner.jar 02/05/2026                       # all papers, single date
 *   java -jar epaper-runner.jar 01/05/2026 31/05/2026            # all papers, date range
 *   java -jar epaper-runner.jar 05/2026                          # all papers, full month
 *
 *   java -jar epaper-runner.jar eenadu                           # one paper, today
 *   java -jar epaper-runner.jar eenadu 02/05/2026                # one paper, single date
 *   java -jar epaper-runner.jar eenadu 01/05/2026 31/05/2026     # one paper, date range
 *   java -jar epaper-runner.jar eenadu 05/2026                   # one paper, full month
 *
 *   java -jar epaper-runner.jar eenadu,sakshi 05/2026            # multiple papers
 *   java -jar epaper-runner.jar all 05/2026                      # explicit "all"
 *
 * Credential overrides:
 *   --eenadu-user x@y.com --eenadu-pass mypassword
 *   --sakshi-user x@y.com --sakshi-pass pw
 *   (AndhraJyothi needs no login)
 *
 * Downloads are saved to: ./downloads/<paper>/<DD-MM-YYYY>/
 */
public class Main {

    private static final DateTimeFormatter DATE_FMT   = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter MONTH_FMT  = DateTimeFormatter.ofPattern("MM/yyyy");
    private static final DateTimeFormatter FOLDER_FMT = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final String BASE_OUTPUT_DIR = "./downloads";

    /** Registry of all known papers – order determines download order. */
    private static final LinkedHashMap<String, EpaperDownloader> ALL_PAPERS = new LinkedHashMap<>();
    static {
        ALL_PAPERS.put("eenadu",       new EenaduDownloader());
        ALL_PAPERS.put("andhrajyothi", new AndhraJyothiDownloader());
        ALL_PAPERS.put("sakshi",       new SakshiDownloader());
    }

    public static void main(String[] args) {
        args = parseCredentialArgs(args);
        ParsedArgs parsed = parseArgs(args);

        printBanner(parsed.papers, parsed.dates);

        int totalSuccess = 0, totalFail = 0;

        for (EpaperDownloader paper : parsed.papers) {
            System.out.println("\n╔══════════════════════════════════════════════════╗");
            System.out.printf( "  Paper : %-20s  (%d date(s))%n", paper.getName().toUpperCase(), parsed.dates.size());
            System.out.println("╚══════════════════════════════════════════════════╝");

            try {
                paper.setup();

                if (!paper.login()) {
                    System.err.printf("[runner] Login failed for '%s' – skipping all dates for this paper.%n",
                            paper.getName());
                    totalFail += parsed.dates.size();
                    continue;
                }

                int paperSuccess = 0, paperFail = 0;
                for (int i = 0; i < parsed.dates.size(); i++) {
                    LocalDate date = parsed.dates.get(i);
                    String folderDate = date.format(FOLDER_FMT);
                    String outputDir  = Paths.get(BASE_OUTPUT_DIR, paper.getName(), folderDate).toString();

                    System.out.printf("%n  [%d/%d] %s → %s%n",
                            i + 1, parsed.dates.size(), date.format(DATE_FMT), outputDir);
                    try {
                        List<File> files = paper.downloadEdition(date, outputDir);
                        if (!files.isEmpty()) { paperSuccess++; totalSuccess++; }
                        else                  { paperFail++;    totalFail++;    }
                    } catch (Exception e) {
                        System.err.printf("[runner] Error – %s on %s: %s%n",
                                paper.getName(), folderDate, e.getMessage());
                        paperFail++;
                        totalFail++;
                    }
                }

                System.out.printf("%n  %s done – Success: %d | Failed: %d%n",
                        paper.getName(), paperSuccess, paperFail);

            } finally {
                paper.teardown();
            }
        }

        System.out.println("\n╔══════════════════════════════════════════════════╗");
        System.out.printf( "  OVERALL – Success: %-4d | Failed: %-4d%n", totalSuccess, totalFail);
        System.out.println("╚══════════════════════════════════════════════════╝");
    }

    // ------------------------------------------------------------------
    // Argument parsing
    // ------------------------------------------------------------------

    private static class ParsedArgs {
        final List<EpaperDownloader> papers;
        final List<LocalDate> dates;
        ParsedArgs(List<EpaperDownloader> papers, List<LocalDate> dates) {
            this.papers = papers;
            this.dates  = dates;
        }
    }

    private static ParsedArgs parseArgs(String[] args) {
        if (args.length == 0) {
            return new ParsedArgs(new ArrayList<>(ALL_PAPERS.values()), List.of(LocalDate.now()));
        }

        String first = args[0].toLowerCase();
        List<EpaperDownloader> papers;
        String[] dateArgs;

        if (isDateOrMonthArg(first)) {
            papers   = new ArrayList<>(ALL_PAPERS.values());
            dateArgs = args;
        } else if ("all".equals(first)) {
            papers   = new ArrayList<>(ALL_PAPERS.values());
            dateArgs = Arrays.copyOfRange(args, 1, args.length);
        } else {
            papers   = parsePaperNames(first);
            dateArgs = Arrays.copyOfRange(args, 1, args.length);
        }

        return new ParsedArgs(papers, parseDates(dateArgs));
    }

    private static List<EpaperDownloader> parsePaperNames(String token) {
        List<EpaperDownloader> selected = new ArrayList<>();
        for (String name : token.split(",")) {
            name = name.trim();
            if (!ALL_PAPERS.containsKey(name)) {
                System.err.println("Unknown paper: '" + name + "'. Available: "
                        + String.join(", ", ALL_PAPERS.keySet()));
                System.exit(1);
            }
            selected.add(ALL_PAPERS.get(name));
        }
        return selected;
    }

    private static boolean isDateOrMonthArg(String s) {
        return s.matches("\\d{2}/\\d{2}/\\d{4}") || s.matches("\\d{2}/\\d{4}");
    }

    private static List<LocalDate> parseDates(String[] args) {
        if (args.length == 0) {
            System.out.println("[runner] Date mode: today");
            return List.of(LocalDate.now());
        }

        String first = args[0];

        if (first.matches("\\d{2}/\\d{4}")) {
            YearMonth ym = YearMonth.parse(first, MONTH_FMT);
            List<LocalDate> dates = new ArrayList<>();
            for (int d = 1; d <= ym.lengthOfMonth(); d++) dates.add(ym.atDay(d));
            System.out.println("[runner] Month mode: " + first + " (" + dates.size() + " days)");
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
            System.out.println("[runner] Range mode: " + first + " to " + args[1]
                    + " (" + dates.size() + " days)");
            return dates;
        }

        System.out.println("[runner] Single date: " + first);
        return List.of(start);
    }

    private static String[] parseCredentialArgs(String[] args) {
        List<String> remaining = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--eenadu-user"  -> { if (i + 1 < args.length) EenaduConfig.USERNAME = args[++i]; }
                case "--eenadu-pass"  -> { if (i + 1 < args.length) EenaduConfig.PASSWORD = args[++i]; }
                case "--sakshi-user", "--sakshi-pass" -> {
                    i++; // consume value; Sakshi needs no credentials
                    System.out.println("[runner] Sakshi needs no login – credential flag ignored.");
                }
                default               -> remaining.add(args[i]);
            }
        }
        return remaining.toArray(new String[0]);
    }

    private static void printBanner(List<EpaperDownloader> papers, List<LocalDate> dates) {
        String paperNames = papers.stream().map(EpaperDownloader::getName).collect(Collectors.joining(", "));
        System.out.println("╔══════════════════════════════════════════════════╗");
        System.out.println("  ePaper Downloader – Unified Runner");
        System.out.println("╠══════════════════════════════════════════════════╣");
        System.out.printf( "  Papers  : %s%n", paperNames);
        System.out.printf( "  Dates   : %d edition(s)%n", dates.size());
        if (!dates.isEmpty()) {
            System.out.printf("  From    : %s%n", dates.get(0).format(DATE_FMT));
            System.out.printf("  To      : %s%n", dates.get(dates.size() - 1).format(DATE_FMT));
        }
        System.out.printf( "  Output  : %s/<paper>/<date>/%n", BASE_OUTPUT_DIR);
        System.out.println("╚══════════════════════════════════════════════════╝");
    }
}
