# Eenadu ePaper Downloader

Downloads the Eenadu daily newspaper from `epaper.eenadu.net` as individual page images and a combined PDF.

**Login required.** Uses Selenium + ChromeDriver to authenticate and extract high-resolution page images.

---

## Prerequisites

- Java 17 or higher
- Maven 3.6 or higher
- Google Chrome browser installed
- Internet connection
- Valid Eenadu ePaper subscription (credentials in `EenaduConfig.java`)

Check your versions:
```bash
java -version
mvn -version
```

---

## Step 1 — Build the JAR

Run this once from the root `ePapers` project folder (or after any code change):

```bash
cd "/Users/swethatanguturi/Desktop/Amigos/Tech సాంకేతికత/Tech 3 సాంకేతికత/Projects/ePapers"

mvn package -pl epaper-common,epaper-eenadu -am -q
```

This produces the fat JAR at:
```
epaper-eenadu/target/eenadu.jar
```

---

## Step 2 — Run

All commands are run from the `ePapers` root folder.

### Today's Edition

Downloads the current day's newspaper:

```bash
java -jar epaper-eenadu/target/eenadu.jar
```

**Sample output:**
```
=================================================
  Eenadu ePaper Downloader
=================================================
  Dates      : 1 edition(s)
  Edition ID : 2
  Output dir : ./downloads/eenadu/
  Headless   : true
=================================================

[1/1] 01-06-2026 → ./downloads/eenadu/01-06-2026
[eenadu] ChromeDriver ready (headless=true)
[eenadu] Opening login page…
[eenadu] Login successful.
[eenadu] Finding pid for date=01/06/2026 eid=2
[eenadu] Found 20 page(s).
[eenadu] Downloading page 1/20
...
[eenadu] Downloading page 20/20
[pdf] Saved → ./downloads/eenadu/01-06-2026/01-06-2026 EN.pdf

Done – Success: 1 | Failed: 0
[eenadu] Browser closed.
```

---

### Single Date

Format: `DD/MM/YYYY`

```bash
# 1st June 2026
java -jar epaper-eenadu/target/eenadu.jar 01/06/2026

# 14th April 2026
java -jar epaper-eenadu/target/eenadu.jar 14/04/2026

# 1st January 2026
java -jar epaper-eenadu/target/eenadu.jar 01/01/2026
```

---

### Date Range

Format: `DD/MM/YYYY DD/MM/YYYY` (start and end date, both inclusive)

```bash
# 1st June to 7th June 2026 (7 editions)
java -jar epaper-eenadu/target/eenadu.jar 01/06/2026 07/06/2026

# 10th April to 20th April 2026 (11 editions)
java -jar epaper-eenadu/target/eenadu.jar 10/04/2026 20/04/2026

# 1st March to 31st March 2026 (31 editions)
java -jar epaper-eenadu/target/eenadu.jar 01/03/2026 31/03/2026
```

**Sample output (range):**
```
[main] Range mode: 01/06/2026 to 07/06/2026 (7 days)

[1/7] 01-06-2026 → ./downloads/eenadu/01-06-2026
[eenadu] Login successful.
[eenadu] Found 20 page(s).
[pdf] Saved → ./downloads/eenadu/01-06-2026/01-06-2026 EN.pdf

[2/7] 02-06-2026 → ./downloads/eenadu/02-06-2026
...

Done – Success: 7 | Failed: 0
```

---

### Full Month

Format: `MM/YYYY`

```bash
# All of June 2026 (30 editions)
java -jar epaper-eenadu/target/eenadu.jar 06/2026

# All of May 2026 (31 editions)
java -jar epaper-eenadu/target/eenadu.jar 05/2026

# All of April 2026 (30 editions)
java -jar epaper-eenadu/target/eenadu.jar 04/2026
```

**Sample output (month):**
```
[main] Month mode: 06/2026 (30 days)

[1/30] 01-06-2026 → ./downloads/eenadu/01-06-2026
...
[30/30] 30-06-2026 → ./downloads/eenadu/30-06-2026

Done – Success: 30 | Failed: 0
```

---

### Override Credentials at Runtime

```bash
java -jar epaper-eenadu/target/eenadu.jar --user your@email.com --pass yourpassword 01/06/2026

# Works with all date formats
java -jar epaper-eenadu/target/eenadu.jar --user your@email.com --pass yourpassword 06/2026
```

---

## Output

Downloads are saved under the `downloads/eenadu/` folder:

```
downloads/
└── eenadu/
    └── DD-MM-YYYY/
        ├── page_001.png
        ├── page_002.png
        ├── page_003.png
        ├── ...
        └── DD-MM-YYYY EN.pdf
```

**Example** for `01/06/2026`:
```
downloads/
└── eenadu/
    └── 01-06-2026/
        ├── page_001.png
        ├── page_002.png
        ├── ...
        └── 01-06-2026 EN.pdf
```

> Pages are saved as PNG (or JPG if PNG is unavailable). When both PNG and JPG are available they are composited for best quality — sharp text from PNG overlaid on photo-quality JPG base.

---

## Configuration

Settings are in [EenaduConfig.java](src/main/java/com/lucky2kode/epaper/eenadu/EenaduConfig.java):

| Setting | Default | Description |
|---|---|---|
| `USERNAME` | `mohanreddy.tanguturi@gmail.com` | Eenadu ePaper login email |
| `PASSWORD` | `Rishith@2026` | Eenadu ePaper password |
| `EDITION_ID` | `2` | 2 = Hyderabad; check URL for other cities |
| `HEADLESS` | `true` | Run Chrome without visible window |
| `MAX_PAGES` | `60` | Safety cap on pages per edition |
| `PAGE_LOAD_WAIT_MS` | `3000` | Wait time after each page navigation (ms) |
| `CREATE_COMBINED_PDF` | `true` | Merge all pages into one PDF |

### Changing city edition

Edit `EDITION_ID` in `EenaduConfig.java`, rebuild, and run:
```java
public static final int EDITION_ID = 5; // check epaper.eenadu.net URL for your city's eid
```

---

## Run via Unified Runner

You can also run Eenadu through the combined runner JAR (after building the full project):

```bash
# Build all modules
mvn package -q

# Eenadu only — today
java -jar epaper-runner/target/epaper-runner.jar eenadu

# Eenadu only — single date
java -jar epaper-runner/target/epaper-runner.jar eenadu 01/06/2026

# Eenadu only — date range
java -jar epaper-runner/target/epaper-runner.jar eenadu 01/06/2026 07/06/2026

# Eenadu only — full month
java -jar epaper-runner/target/epaper-runner.jar eenadu 06/2026

# All papers — today
java -jar epaper-runner/target/epaper-runner.jar

# All papers — full month
java -jar epaper-runner/target/epaper-runner.jar 06/2026

# Override Eenadu credentials via runner
java -jar epaper-runner/target/epaper-runner.jar --eenadu-user x@y.com --eenadu-pass pw eenadu 01/06/2026
```

---

## Run from Anywhere

The JAR is fully self-contained. Copy it to any machine with Java 17+ and Chrome:

```bash
# Copy once
cp epaper-eenadu/target/eenadu.jar ~/Desktop/

# Run from Desktop — downloads go to ~/Desktop/downloads/eenadu/
cd ~/Desktop
java -jar eenadu.jar 01/06/2026
```

---

## Troubleshooting

**`Login failed – still on login page`**
> Check credentials in `EenaduConfig.java`. Verify your subscription is active at `epaper.eenadu.net`.

**`Could not determine pid`**
> The edition may not be available for that date (future date, no publication). Try a recent past weekday.

**`ChromeDriver error` or `session not created`**
> WebDriverManager automatically downloads the correct ChromeDriver. Ensure Chrome is installed and up to date.

**Pages downloaded but look empty or very small**
> The site may have changed its page image selectors. The downloader will fall back to full-page screenshots automatically.

**Build fails**
> Ensure you are on Java 17+:
> ```bash
> java -version
> ```

**`Unable to access jarfile`**
> Run the build step first, or use the full absolute path to the JAR.
