# Sakshi ePaper Downloader

Downloads the Sakshi daily newspaper from `epaper.sakshi.com` as individual page images and a combined PDF.

**No login required. No browser needed.** Uses the Sakshi REST API directly to fetch page image URLs and downloads them over HTTP.

---

## Prerequisites

- Java 17 or higher
- Maven 3.6 or higher
- Internet connection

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

mvn package -pl epaper-common,epaper-sakshi -am -q
```

This produces the fat JAR at:
```
epaper-sakshi/target/sakshi.jar
```

> No browser installation needed — unlike AndhraJyothi, Sakshi uses a direct API.

---

## Step 2 — Run

All commands are run from the `ePapers` root folder.

### Today's Edition

Downloads the current day's newspaper:

```bash
java -jar epaper-sakshi/target/sakshi.jar
```

**Sample output:**
```
=================================================
  Sakshi ePaper Downloader
=================================================
  Dates      : 1 edition(s)
  Edition ID : 99
  Resolution : BEST
  Output dir : ./downloads/sakshi/
=================================================

[1/1] 01-06-2026 → ./downloads/sakshi/01-06-2026
[sakshi] Calling API for 01/06/2026 eid=99
[sakshi] Found 16 pages for "Sakshi"
[sakshi]   [1/16] page_001.jpg
[sakshi]   [2/16] page_002.jpg
...
[sakshi]   [16/16] page_016.jpg
[sakshi] Downloaded 16/16 pages.
[pdf] Saved → ./downloads/sakshi/01-06-2026/01-06-2026 SK.pdf

Done – Success: 1 | Failed: 0
```

---

### Single Date

Format: `DD/MM/YYYY`

```bash
# 1st June 2026
java -jar epaper-sakshi/target/sakshi.jar 01/06/2026

# 14th April 2026
java -jar epaper-sakshi/target/sakshi.jar 14/04/2026

# 1st January 2026
java -jar epaper-sakshi/target/sakshi.jar 01/01/2026
```

---

### Date Range

Format: `DD/MM/YYYY DD/MM/YYYY` (start and end date, both inclusive)

```bash
# 1st June to 7th June 2026 (7 editions)
java -jar epaper-sakshi/target/sakshi.jar 01/06/2026 07/06/2026

# 10th April to 20th April 2026 (11 editions)
java -jar epaper-sakshi/target/sakshi.jar 10/04/2026 20/04/2026

# 1st March to 31st March 2026 (31 editions)
java -jar epaper-sakshi/target/sakshi.jar 01/03/2026 31/03/2026
```

**Sample output (range):**
```
[main] Range mode: 01/06/2026 to 07/06/2026 (7 days)

[1/7] 01-06-2026 → ./downloads/sakshi/01-06-2026
[sakshi] Found 16 pages ...
[pdf] Saved → ./downloads/sakshi/01-06-2026/01-06-2026 SK.pdf

[2/7] 02-06-2026 → ./downloads/sakshi/02-06-2026
...

Done – Success: 7 | Failed: 0
```

---

### Full Month

Format: `MM/YYYY`

```bash
# All of June 2026 (30 editions)
java -jar epaper-sakshi/target/sakshi.jar 06/2026

# All of May 2026 (31 editions)
java -jar epaper-sakshi/target/sakshi.jar 05/2026

# All of April 2026 (30 editions)
java -jar epaper-sakshi/target/sakshi.jar 04/2026
```

**Sample output (month):**
```
[main] Month mode: 06/2026 (30 days)

[1/30] 01-06-2026 → ./downloads/sakshi/01-06-2026
...
[30/30] 30-06-2026 → ./downloads/sakshi/30-06-2026

Done – Success: 30 | Failed: 0
```

---

## Output

Downloads are saved under the `downloads/sakshi/` folder:

```
downloads/
└── sakshi/
    └── DD-MM-YYYY/
        ├── page_001.jpg
        ├── page_002.jpg
        ├── page_003.jpg
        ├── ...
        └── DD-MM-YYYY SK.pdf
```

**Example** for `01/06/2026`:
```
downloads/
└── sakshi/
    └── 01-06-2026/
        ├── page_001.jpg
        ├── page_002.jpg
        ├── ...
        └── 01-06-2026 SK.pdf
```

---

## Configuration

Settings are in [SakshiConfig.java](src/main/java/com/lucky2kode/epaper/sakshi/SakshiConfig.java):

| Setting | Default | Description |
|---|---|---|
| `EDITION_ID` | `99` | Andhra Pradesh main edition |
| `RESOLUTION` | `BEST` | Image quality: `BEST`, `HIGH`, `MEDIUM`, `LOW` |
| `CREATE_COMBINED_PDF` | `true` | Merge all pages into one PDF |
| `BASE_OUTPUT_DIR` | `./downloads` | Root output folder |

### Changing resolution

Edit `SakshiConfig.java` and rebuild:
```java
public static final PageInfo.Resolution RESOLUTION = PageInfo.Resolution.HIGH; // faster download
```

---

## Run via Unified Runner

You can also run Sakshi through the combined runner JAR (after building the full project):

```bash
# Build all modules
mvn package -q

# Sakshi only — today
java -jar epaper-runner/target/epaper-runner.jar sakshi

# Sakshi only — single date
java -jar epaper-runner/target/epaper-runner.jar sakshi 01/06/2026

# Sakshi only — date range
java -jar epaper-runner/target/epaper-runner.jar sakshi 01/06/2026 07/06/2026

# Sakshi only — full month
java -jar epaper-runner/target/epaper-runner.jar sakshi 06/2026

# All papers together — today
java -jar epaper-runner/target/epaper-runner.jar

# All papers together — full month
java -jar epaper-runner/target/epaper-runner.jar 06/2026
```

---

## Run from anywhere

The JAR is fully self-contained. Copy it to any machine with Java 17+:

```bash
# Copy once
cp epaper-sakshi/target/sakshi.jar ~/Desktop/

# Run from Desktop — downloads go to ~/Desktop/downloads/sakshi/
cd ~/Desktop
java -jar sakshi.jar 01/06/2026
```

---

## Troubleshooting

**`No pages found for DD/MM/YYYY`**
> The edition is not available for that date (future date, public holiday, or the paper was not published). Try a recent past weekday.

**`API returned HTTP 4xx/5xx`**
> Temporary site issue. Wait a few minutes and retry.

**`Build fails`**
> Ensure you are on Java 17+:
> ```bash
> java -version
> ```

**`Unable to access jarfile`**
> Run the build step first, or use the full absolute path to the JAR.
