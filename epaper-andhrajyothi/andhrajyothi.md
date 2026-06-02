# AndhraJyothi ePaper Downloader

Downloads the Andhra Jyothi daily newspaper from `epaper.andhrajyothy.com` as individual page images and a combined PDF.

**No login required.** The newspaper viewer is publicly accessible.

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

mvn package -pl epaper-common,epaper-andhrajyothi -am -q
```

This produces the fat JAR at:
```
epaper-andhrajyothi/target/andhrajyothi.jar
```

---

## Step 2 — Install Chromium (One-time only)

Playwright needs a Chromium browser binary. Install it once:

```bash
cd "/Users/swethatanguturi/Desktop/Amigos/Tech సాంకేతికత/Tech 3 సాంకేతికత/Projects/ePapers"

mvn exec:java@install-browsers -pl epaper-andhrajyothi
```

> You only need to do this once. Re-run only if you upgrade the Playwright version.

---

## Step 3 — Run

All commands are run from the `ePapers` root folder.

### Today's Edition

```bash
java -jar epaper-andhrajyothi/target/andhrajyothi.jar
```

---

### Single Date

Format: `DD/MM/YYYY`

```bash
# 2nd May 2026
java -jar epaper-andhrajyothi/target/andhrajyothi.jar 02/05/2026

# 1st June 2026
java -jar epaper-andhrajyothi/target/andhrajyothi.jar 01/06/2026

# 14th April 2026
java -jar epaper-andhrajyothi/target/andhrajyothi.jar 14/04/2026
```

---

### Date Range

Format: `DD/MM/YYYY DD/MM/YYYY` (start and end date, both inclusive)

```bash
# 1st May to 7th May 2026 (7 editions)
java -jar epaper-andhrajyothi/target/andhrajyothi.jar 01/05/2026 07/05/2026

# 10th April to 20th April 2026 (11 editions)
java -jar epaper-andhrajyothi/target/andhrajyothi.jar 10/04/2026 20/04/2026

# 1st March to 31st March 2026 (31 editions)
java -jar epaper-andhrajyothi/target/andhrajyothi.jar 01/03/2026 31/03/2026
```

---

### Full Month

Format: `MM/YYYY`

```bash
# All of June 2026 (30 editions)
java -jar epaper-andhrajyothi/target/andhrajyothi.jar 06/2026

# All of May 2026 (31 editions)
java -jar epaper-andhrajyothi/target/andhrajyothi.jar 05/2026

# All of April 2026 (30 editions)
java -jar epaper-andhrajyothi/target/andhrajyothi.jar 04/2026
```

---

## Output

Downloads are saved under the `downloads/andhrajyothi/` folder:

```
downloads/
└── andhrajyothi/
    └── DD-MM-YYYY/
        ├── page_0001.jpg
        ├── page_0002.jpg
        ├── page_0003.jpg
        ├── ...
        └── DD-MM-YYYY AJ.pdf
```

**Example** for `01/06/2026`:
```
downloads/
└── andhrajyothi/
    └── 01-06-2026/
        ├── page_0001.jpg
        ├── page_0002.jpg
        ├── ...
        └── 01-06-2026 AJ.pdf
```

---

## Configuration

Settings are in [AndhraJyothiConfig.java](src/main/java/com/lucky2kode/epaper/andhrajyothi/AndhraJyothiConfig.java):

| Setting | Default | Description |
|---|---|---|
| `EDITION_ID` | `182` | Hyderabad / main edition |
| `HEADLESS` | `true` | Run browser without visible window |
| `DEVICE_SCALE_FACTOR` | `1.5` | Screenshot quality (use `2.0` for sharper images, slower) |
| `VIEWPORT_WIDTH` | `1920` | Browser width in pixels |
| `VIEWPORT_HEIGHT` | `1080` | Browser height in pixels |
| `MAX_PAGES` | `200` | Safety cap on pages per edition |
| `CREATE_COMBINED_PDF` | `true` | Merge all pages into one PDF |

---

## Run via Unified Runner

You can also run AndhraJyothi through the combined runner JAR (after building the full project):

```bash
# Build all modules
mvn package -q

# AndhraJyothi only — today
java -jar epaper-runner/target/epaper-runner.jar andhrajyothi

# AndhraJyothi only — single date
java -jar epaper-runner/target/epaper-runner.jar andhrajyothi 01/06/2026

# AndhraJyothi only — date range
java -jar epaper-runner/target/epaper-runner.jar andhrajyothi 01/06/2026 07/06/2026

# AndhraJyothi only — full month
java -jar epaper-runner/target/epaper-runner.jar andhrajyothi 06/2026

# All papers — today
java -jar epaper-runner/target/epaper-runner.jar

# All papers — full month
java -jar epaper-runner/target/epaper-runner.jar 06/2026
```

---

## Run from Anywhere

The JAR is fully self-contained. Copy it to any machine with Java 17+:

```bash
# Copy once
cp epaper-andhrajyothi/target/andhrajyothi.jar ~/Desktop/

# Install Chromium on the target machine (one-time)
java -cp ~/Desktop/andhrajyothi.jar com.microsoft.playwright.CLI install chromium

# Run from Desktop — downloads go to ~/Desktop/downloads/andhrajyothi/
cd ~/Desktop
java -jar andhrajyothi.jar 01/06/2026
```

---

## Troubleshooting

**`Error: Unable to access jarfile`**
> Run the build step first:
> ```bash
> mvn package -pl epaper-common,epaper-andhrajyothi -am -q
> ```

**`Error: Executable doesn't exist` or `Playwright: browser not found`**
> Run the Chromium install step:
> ```bash
> mvn exec:java@install-browsers -pl epaper-andhrajyothi
> ```

**`Could not find '1: Page' element`**
> The edition is not available for that date (future date, public holiday, or site issue). Try a recent past date.

**`No pages captured`**
> Same as above — check the date is valid and the site is accessible.

**Pages look blurry**
> Increase `DEVICE_SCALE_FACTOR` to `2.0` in `AndhraJyothiConfig.java` and rebuild.

**Build fails**
> Ensure you are on Java 17+:
> ```bash
> java -version
> ```
