# ePapers

A Maven multi-module Java project that downloads Telugu daily newspapers as page images and a combined PDF.

**Supported papers:**

| Paper | Site | Login Required | Browser |
|---|---|---|---|
| Eenadu | `epaper.eenadu.net` | Yes (subscription) | Chrome (Selenium) |
| Andhra Jyothi | `epaper.andhrajyothy.com` | No | Chromium (Playwright) |
| Sakshi | `epaper.sakshi.com` | No | None (direct API) |

---

## Prerequisites

- Java 17 or higher
- Maven 3.6 or higher
- Google Chrome (for Eenadu only)
- Internet connection

```bash
java -version
mvn -version
```

---

## Project Structure

```
ePapers/
├── epaper-common/          # Shared base class + PDF utilities (PDFBox)
├── epaper-eenadu/          # Eenadu downloader (Selenium + ChromeDriver)
├── epaper-andhrajyothi/    # AndhraJyothi downloader (Playwright + Chromium)
├── epaper-sakshi/          # Sakshi downloader (direct REST API)
├── epaper-runner/          # Unified runner — runs one or all papers
└── downloads/              # Output folder (created at runtime)
    ├── eenadu/
    ├── andhrajyothi/
    └── sakshi/
```

---

## Quick Start — Unified Runner

The unified runner can download one or all papers in a single command.

### Step 1 — Build everything

```bash
mvn package -q
```

This builds all modules and produces:
```
epaper-runner/target/epaper-runner.jar
```

### Step 2 — Install Chromium (one-time, for AndhraJyothi)

```bash
mvn exec:java@install-browsers -pl epaper-andhrajyothi
```

### Step 3 — Run

```bash
# All papers — today
java -jar epaper-runner/target/epaper-runner.jar

# All papers — single date (DD/MM/YYYY)
java -jar epaper-runner/target/epaper-runner.jar 01/06/2026

# All papers — date range
java -jar epaper-runner/target/epaper-runner.jar 01/06/2026 07/06/2026

# All papers — full month (MM/YYYY)
java -jar epaper-runner/target/epaper-runner.jar 06/2026

# One paper — today
java -jar epaper-runner/target/epaper-runner.jar eenadu
java -jar epaper-runner/target/epaper-runner.jar andhrajyothi
java -jar epaper-runner/target/epaper-runner.jar sakshi

# One paper — specific date
java -jar epaper-runner/target/epaper-runner.jar sakshi 01/06/2026

# Multiple papers — full month
java -jar epaper-runner/target/epaper-runner.jar eenadu,sakshi 06/2026

# Override Eenadu credentials at runtime
java -jar epaper-runner/target/epaper-runner.jar --eenadu-user your@email.com --eenadu-pass yourpassword eenadu 06/2026
```

---

## Individual Paper Runners

Each module can also be built and run independently.

### Eenadu

```bash
# Build
mvn package -pl epaper-common,epaper-eenadu -am -q

# Run
java -jar epaper-eenadu/target/eenadu.jar                     # today
java -jar epaper-eenadu/target/eenadu.jar 01/06/2026          # single date
java -jar epaper-eenadu/target/eenadu.jar 01/06/2026 07/06/2026  # range
java -jar epaper-eenadu/target/eenadu.jar 06/2026             # full month
```

Credentials are configured in [EenaduConfig.java](epaper-eenadu/src/main/java/com/lucky2kode/epaper/eenadu/EenaduConfig.java). See [epaper-eenadu/eenadu.md](epaper-eenadu/eenadu.md) for full details.

### Andhra Jyothi

```bash
# Build
mvn package -pl epaper-common,epaper-andhrajyothi -am -q

# Install Chromium (one-time)
mvn exec:java@install-browsers -pl epaper-andhrajyothi

# Run
java -jar epaper-andhrajyothi/target/andhrajyothi.jar          # today
java -jar epaper-andhrajyothi/target/andhrajyothi.jar 01/06/2026
java -jar epaper-andhrajyothi/target/andhrajyothi.jar 01/06/2026 07/06/2026
java -jar epaper-andhrajyothi/target/andhrajyothi.jar 06/2026
```

See [epaper-andhrajyothi/andhrajyothi.md](epaper-andhrajyothi/andhrajyothi.md) for full details.

### Sakshi

```bash
# Build
mvn package -pl epaper-common,epaper-sakshi -am -q

# Run
java -jar epaper-sakshi/target/sakshi.jar          # today
java -jar epaper-sakshi/target/sakshi.jar 01/06/2026
java -jar epaper-sakshi/target/sakshi.jar 01/06/2026 07/06/2026
java -jar epaper-sakshi/target/sakshi.jar 06/2026
```

No login or browser needed. See [epaper-sakshi/sakshi.md](epaper-sakshi/sakshi.md) for full details.

---

## Output

All downloads go to `./downloads/<paper>/DD-MM-YYYY/`:

```
downloads/
├── eenadu/
│   └── 01-06-2026/
│       ├── page_001.png
│       ├── page_002.png
│       └── 01-06-2026 EN.pdf
├── andhrajyothi/
│   └── 01-06-2026/
│       ├── page_0001.jpg
│       └── 01-06-2026 AJ.pdf
└── sakshi/
    └── 01-06-2026/
        ├── page_001.jpg
        └── 01-06-2026 SK.pdf
```

---

## Date Format Reference

| Mode | Format | Example |
|---|---|---|
| Today | _(no argument)_ | |
| Single date | `DD/MM/YYYY` | `01/06/2026` |
| Date range | `DD/MM/YYYY DD/MM/YYYY` | `01/06/2026 07/06/2026` |
| Full month | `MM/YYYY` | `06/2026` |

---

## Dependencies

| Library | Version | Used By |
|---|---|---|
| Selenium Java | 4.18.1 | Eenadu |
| WebDriverManager | 5.8.0 | Eenadu |
| Playwright | — | AndhraJyothi |
| Apache PDFBox | 3.0.1 | All (PDF merging) |
| SLF4J Simple | 2.0.12 | All (logging) |

---

## Troubleshooting

**Build fails**
> Verify Java 17+: `java -version`

**Eenadu: `Login failed`**
> Check credentials in `EenaduConfig.java` and confirm your subscription is active.

**AndhraJyothi: `Executable doesn't exist`**
> Run the Chromium install step: `mvn exec:java@install-browsers -pl epaper-andhrajyothi`

**Sakshi: `No pages found`**
> The edition is not available for that date (future date, holiday, or not published).

**`Unable to access jarfile`**
> Run the build step first (`mvn package -q`).
