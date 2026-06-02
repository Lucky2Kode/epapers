package com.lucky2kode.epaper.eenadu;

import com.lucky2kode.epaper.common.EpaperDownloader;
import com.lucky2kode.epaper.common.PdfUtils;
import io.github.bonigarcia.wdm.WebDriverManager;
import org.openqa.selenium.*;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.WebDriverWait;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Downloads editions from epaper.eenadu.net via Selenium + ChromeDriver.
 * Implements EpaperDownloader so it can be driven by the unified runner.
 */
public class EenaduDownloader implements EpaperDownloader {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int MIN_VALID_IMAGE_BYTES = 50_000;

    private WebDriver driver;
    private WebDriverWait wait;
    private String cookieHeader = "";

    // ------------------------------------------------------------------
    // EpaperDownloader contract
    // ------------------------------------------------------------------

    @Override
    public String getName() { return "eenadu"; }

    @Override
    public void setup() {
        WebDriverManager.chromedriver().setup();
        ChromeOptions options = new ChromeOptions();
        if (EenaduConfig.HEADLESS) options.addArguments("--headless=new");
        options.addArguments("--no-sandbox", "--disable-dev-shm-usage",
                "--window-size=1920,1080", "--disable-blink-features=AutomationControlled",
                "--disable-extensions", "--disable-gpu");
        options.setExperimentalOption("excludeSwitches", List.of("enable-automation"));
        options.setExperimentalOption("useAutomationExtension", false);

        driver = new ChromeDriver(options);
        ((JavascriptExecutor) driver).executeScript(
                "Object.defineProperty(navigator,'webdriver',{get:()=>undefined})");
        wait = new WebDriverWait(driver, Duration.ofSeconds(30));
        System.out.println("[eenadu] ChromeDriver ready (headless=" + EenaduConfig.HEADLESS + ")");
    }

    @Override
    public void teardown() {
        if (driver != null) {
            driver.quit();
            System.out.println("[eenadu] Browser closed.");
        }
    }

    @Override
    public boolean login() {
        try {
            System.out.println("[eenadu] Opening login page…");
            driver.get(EenaduConfig.BASE_URL + "/Login/Login");
            sleep(2500);

            // The page has two tabs: #login (registration) and #register (actual login form).
            // We click the #register tab anchor to expose the login fields.
            String tabSwitch = (String) ((JavascriptExecutor) driver).executeScript(
                    "var found = null;" +
                    "document.querySelectorAll('a, li[data-target], button[data-target]').forEach(function(el){" +
                    "  var t = el.getAttribute('href') || el.getAttribute('data-target') || '';" +
                    "  if(t === '#register') found = el;" +
                    "});" +
                    "if(found){ found.click(); return 'switched via ' + found.id; }" +
                    "if(typeof $!='undefined' && $.fn.tab){" +
                    "  try{ $('a[href=\"#register\"]').tab('show'); return 'Bootstrap tab() called'; }catch(e){}" +
                    "}" +
                    "return 'tab-not-found';"
            );
            System.out.println("[eenadu] Tab switch: " + tabSwitch);
            sleep(1000);

            String csrfToken = (String) ((JavascriptExecutor) driver).executeScript(
                    "var t=document.querySelector('input[name=\"__RequestVerificationToken\"]');" +
                    "return t?t.value:'';"
            );
            System.out.println("[eenadu] CSRF token present: " + !csrfToken.isEmpty());

            // POST login using fetch() inside the browser so session cookies and CSRF are handled automatically.
            String fetchResult = (String) ((JavascriptExecutor) driver).executeAsyncScript(
                    "var done=arguments[arguments.length-1];" +
                    "var fd=new URLSearchParams();" +
                    "fd.append('Email',arguments[0]);" +
                    "fd.append('Password',arguments[1]);" +
                    "fd.append('IsRemember','false');" +
                    "fd.append('hiddenTab','login');" +
                    "if(arguments[2]) fd.append('__RequestVerificationToken',arguments[2]);" +
                    "fetch('/Login/Login',{method:'POST'," +
                    "  headers:{'Content-Type':'application/x-www-form-urlencoded'}," +
                    "  body:fd.toString(),redirect:'follow'})" +
                    ".then(function(r){done(r.status+'|'+r.url);})" +
                    ".catch(function(e){done('error|'+e);});",
                    EenaduConfig.USERNAME, EenaduConfig.PASSWORD, csrfToken
            );
            System.out.println("[eenadu] fetch() result: " + fetchResult);

            String landingUrl = fetchResult != null && fetchResult.contains("|")
                    ? fetchResult.split("\\|", 2)[1] : "";
            if (!landingUrl.isBlank() && !landingUrl.toLowerCase().contains("/login/login")) {
                driver.get(landingUrl);
                sleep(2000);
                cookieHeader = buildCookieHeader();
                return true;
            }

            driver.get(EenaduConfig.BASE_URL + "/Home/LandingPage");
            sleep(5500);

            try {
                List<WebElement> errors = driver.findElements(By.cssSelector(
                        ".validation-summary-errors,.field-validation-error,.alert-danger," +
                        "[class*='error' i],[id*='error' i]"));
                for (WebElement err : errors) {
                    String msg = err.getText().trim();
                    if (!msg.isBlank()) System.err.println("[eenadu] Page error: " + msg);
                }
            } catch (Exception ignored) { }

            String currentUrl = driver.getCurrentUrl();
            if (currentUrl != null && currentUrl.toLowerCase().contains("/login/login")) {
                System.err.println("[eenadu] Login FAILED – still on login page.");
                return false;
            }

            System.out.println("[eenadu] Login successful.");
            cookieHeader = buildCookieHeader();
            return true;

        } catch (Exception e) {
            System.err.println("[eenadu] Login exception: " + e.getMessage());
            return false;
        }
    }

    @Override
    public List<File> downloadEdition(LocalDate date, String outputDir) {
        String dateStr = date.format(DATE_FMT);
        System.out.println("[eenadu] Downloading edition: " + dateStr + " → " + outputDir);

        List<String> pageUrls = extractPageImageUrls(dateStr);
        List<File> imageFiles;

        if (pageUrls.isEmpty()) {
            System.out.println("[eenadu] No image URLs – falling back to screenshots.");
            imageFiles = takeScreenshots(EenaduConfig.MAX_PAGES, outputDir, dateStr);
        } else {
            System.out.println("[eenadu] Found " + pageUrls.size() + " page(s).");
            imageFiles = EenaduConfig.DOWNLOAD_INDIVIDUAL_PAGES
                    ? downloadImages(pageUrls, outputDir)
                    : List.of();
        }

        if (EenaduConfig.CREATE_COMBINED_PDF && !imageFiles.isEmpty()) {
            String safeDate = dateStr.replace("/", "-");
            String pdfPath = Paths.get(outputDir, safeDate + " EN.pdf").toString();
            PdfUtils.createCombinedPdf(imageFiles, pdfPath);
        }

        return imageFiles;
    }

    // ------------------------------------------------------------------
    // Page discovery
    // ------------------------------------------------------------------

    public int discoverFirstPageId(String date) {
        System.out.println("[eenadu] Finding pid for date=" + date + " eid=" + EenaduConfig.EDITION_ID);

        String[] apiSuffixes = {
                "/Home/GetAllPagesByDate?date=" + date + "&eid=" + EenaduConfig.EDITION_ID,
                "/Home/GetEditionPages?date="   + date + "&eid=" + EenaduConfig.EDITION_ID,
                "/Home/GetPageList?date="        + date + "&eid=" + EenaduConfig.EDITION_ID,
                "/Home/GetFirstPage?date="       + date + "&eid=" + EenaduConfig.EDITION_ID,
                "/Home/LoadEdition?date="        + date + "&eid=" + EenaduConfig.EDITION_ID,
                "/Home/GetPagesByEdDate?EdDate=" + date + "&eid=" + EenaduConfig.EDITION_ID,
        };

        for (String suffix : apiSuffixes) {
            try {
                String result = (String) ((JavascriptExecutor) driver).executeScript(
                        "try{var xhr=new XMLHttpRequest();" +
                        "xhr.open('GET','" + EenaduConfig.BASE_URL + suffix + "',false);" +
                        "xhr.send(null);return xhr.status+'|'+xhr.responseText;}" +
                        "catch(e){return '-1|'+e;}"
                );
                if (result == null || result.startsWith("-1|")) continue;
                int sep = result.indexOf('|');
                int status = Integer.parseInt(result.substring(0, sep));
                String body = result.substring(sep + 1);
                if (status != 200 || body.isBlank()) continue;

                System.out.println("[eenadu] API hit: " + suffix.split("\\?")[0]
                        + " → " + body.substring(0, Math.min(80, body.length())));

                java.util.regex.Matcher m = java.util.regex.Pattern
                        .compile("(?i)\"?(?:pid|PageId|page_id)\"?\\s*[=:]\\s*(\\d+)")
                        .matcher(body);
                if (m.find()) return Integer.parseInt(m.group(1));

                m = java.util.regex.Pattern.compile("\\b(\\d{6,})\\b").matcher(body);
                if (m.find()) return Integer.parseInt(m.group(1));

            } catch (Exception ignored) { }
        }

        // Navigate without pid; site may redirect to the correct URL
        try {
            driver.get(String.format("%s/Home/Index?date=%s&eid=%d",
                    EenaduConfig.BASE_URL, date, EenaduConfig.EDITION_ID));
            sleep(EenaduConfig.PAGE_LOAD_WAIT_MS);

            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("[?&]pid=(\\d+)").matcher(driver.getCurrentUrl());
            if (m.find()) return Integer.parseInt(m.group(1));

            m = java.util.regex.Pattern
                    .compile("(?i)[?&\"'=:]pid[\"'=:](\\d+)").matcher(driver.getPageSource());
            if (m.find()) return Integer.parseInt(m.group(1));

            for (String sel : new String[]{"a[href*='pid=']","a[onclick*='pid=']","[data-pid]"}) {
                for (WebElement el : driver.findElements(By.cssSelector(sel))) {
                    for (String attr : new String[]{"href","onclick","data-pid"}) {
                        String val = el.getAttribute(attr);
                        if (val == null) continue;
                        m = java.util.regex.Pattern.compile("(?:pid=|:\\s*)(\\d{5,})").matcher(val);
                        if (m.find()) return Integer.parseInt(m.group(1));
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[eenadu] pid discovery navigation error: " + e.getMessage());
        }

        System.err.println("[eenadu] Could not determine pid.");
        return -1;
    }

    public List<String> extractPageImageUrls(String date) {
        List<String> imageUrls = new ArrayList<>();
        try {
            int firstPid = discoverFirstPageId(date);
            if (firstPid == -1) return imageUrls;

            driver.get(String.format("%s/Home/Index?date=%s&eid=%d&pid=%d",
                    EenaduConfig.BASE_URL, date, EenaduConfig.EDITION_ID, firstPid));
            sleep(EenaduConfig.PAGE_LOAD_WAIT_MS);

            List<String> pidLinks = collectPagePids(date);
            if (!pidLinks.isEmpty()) {
                System.out.println("[eenadu] Thumbnail strip found: " + pidLinks.size() + " pages.");
                for (int i = 0; i < Math.min(pidLinks.size(), EenaduConfig.MAX_PAGES); i++) {
                    System.out.printf("[eenadu] Page %d/%d…%n", i + 1, pidLinks.size());
                    driver.get(pidLinks.get(i));
                    sleep(EenaduConfig.PAGE_LOAD_WAIT_MS);
                    String url = extractCurrentPageImageUrl();
                    if (url != null) {
                        imageUrls.add(url);
                        System.out.println("[eenadu]   → " + url.substring(0, Math.min(80, url.length())));
                    }
                }
                return imageUrls;
            }

            // No thumbnail strip; use NextPage() JS navigation
            int total = detectTotalPageCount();
            System.out.println("[eenadu] Navigating via NextPage(), total pages ≈ " + total);

            String first = extractCurrentPageImageUrl();
            if (first != null) imageUrls.add(first);

            for (int i = 2; i <= Math.min(total, EenaduConfig.MAX_PAGES); i++) {
                ((JavascriptExecutor) driver).executeScript("if(typeof NextPage==='function') NextPage();");
                sleep(EenaduConfig.PAGE_LOAD_WAIT_MS);
                String url = extractCurrentPageImageUrl();
                if (url == null) break;
                if (url.equals(imageUrls.get(imageUrls.size() - 1))) break; // last page
                imageUrls.add(url);
            }
        } catch (Exception e) {
            System.err.println("[eenadu] extractPageImageUrls error: " + e.getMessage());
        }
        return imageUrls;
    }

    private List<String> collectPagePids(String date) {
        List<String> urls = new ArrayList<>();
        String[] selectors = {
                "a[onclick*='pid=']", "a[href*='pid=']",
                "[class*='pagestrip' i] a", "[id*='pagestrip' i] a",
                "[class*='thumb' i] a", "[id*='thumb' i] a",
                ".page-list a", "#pageList a"
        };
        try {
            for (String sel : selectors) {
                List<WebElement> links = driver.findElements(By.cssSelector(sel));
                if (links.size() > 1) {
                    for (WebElement link : links) {
                        String pageUrl = resolvePageUrl(link.getAttribute("href"),
                                link.getAttribute("onclick"), date);
                        if (pageUrl != null && !urls.contains(pageUrl)) urls.add(pageUrl);
                    }
                    if (!urls.isEmpty()) break;
                }
            }
        } catch (Exception e) {
            System.err.println("[eenadu] collectPagePids: " + e.getMessage());
        }
        return urls;
    }

    private String resolvePageUrl(String href, String onclick, String date) {
        if (href != null && href.contains("pid="))
            return href.startsWith("http") ? href : EenaduConfig.BASE_URL + href;
        if (onclick != null && onclick.contains("pid=")) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("pid=(\\d+)").matcher(onclick);
            if (m.find())
                return String.format("%s/Home/Index?date=%s&eid=%d&pid=%s",
                        EenaduConfig.BASE_URL, date, EenaduConfig.EDITION_ID, m.group(1));
        }
        return null;
    }

    private int detectTotalPageCount() {
        try {
            String[] selectors = {"#totalPages","#TotalPages","[id*='totalpages' i]",
                    "[class*='totalpages' i]","[id*='pagecount' i]",".page-counter","#pageCounter"};
            for (String sel : selectors) {
                List<WebElement> els = driver.findElements(By.cssSelector(sel));
                if (!els.isEmpty()) {
                    String text = els.get(0).getText().trim().replaceAll("[^0-9]", "");
                    if (!text.isEmpty()) return Integer.parseInt(text);
                }
            }
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("(?i)(?:page\\s+\\d+\\s+of\\s+|\\d+\\s*/\\s*)(\\d+)")
                    .matcher(driver.findElement(By.tagName("body")).getText());
            if (m.find()) return Integer.parseInt(m.group(1));
        } catch (Exception ignored) { }
        return EenaduConfig.MAX_PAGES;
    }

    private String extractCurrentPageImageUrl() {
        // 1. Known element IDs: imgmain2 = PNG (lossless), imgmain1 = JPG
        for (String id : new String[]{"imgmain2", "imgmain1"}) {
            try {
                List<WebElement> els = driver.findElements(By.id(id));
                if (!els.isEmpty()) {
                    String src = els.get(0).getAttribute("src");
                    if (isValidPageImageUrl(src)) return src;
                }
            } catch (Exception ignored) { }
        }

        // 2. Broad selector sweep
        for (String sel : new String[]{
                "#PageImg","#pageImg","#ImgCurrentPage","#imgCurrentPage",
                "#currentPageImg","#MainPageImg","img[id*='page'][id*='img' i]",
                "img[id*='pageImage' i]",".main-page img","#mainPage img",
                "#pageContainer img","#viewer img","img[src*='/Pages/' i]",
                "img[src*='/page_' i]","img[class*='mainpage' i]"}) {
            try {
                List<WebElement> els = driver.findElements(By.cssSelector(sel));
                if (!els.isEmpty()) {
                    String src = els.get(0).getAttribute("src");
                    if (isValidPageImageUrl(src)) return src;
                }
            } catch (Exception ignored) { }
        }

        // 3. JS scan: prefer PNG over JPG when same pixel area
        try {
            String src = (String) ((JavascriptExecutor) driver).executeScript(
                    "var imgs=document.querySelectorAll('img');" +
                    "var bestPng=null,bestJpg=null,maxPng=0,maxJpg=0;" +
                    "for(var i=0;i<imgs.length;i++){" +
                    "  var area=(imgs[i].naturalWidth||imgs[i].width)*(imgs[i].naturalHeight||imgs[i].height);" +
                    "  if(!imgs[i].src)continue;" +
                    "  if(imgs[i].src.toLowerCase().endsWith('.png')&&area>maxPng){maxPng=area;bestPng=imgs[i].src;}" +
                    "  else if(area>maxJpg){maxJpg=area;bestJpg=imgs[i].src;}" +
                    "}return bestPng||bestJpg;"
            );
            if (isValidPageImageUrl(src)) return src;
        } catch (Exception ignored) { }

        // 4. Canvas toDataURL fallback
        try {
            String dataUrl = (String) ((JavascriptExecutor) driver).executeScript(
                    "var cs=document.querySelectorAll('canvas'),best=null,max=0;" +
                    "for(var i=0;i<cs.length;i++){var a=cs[i].width*cs[i].height;if(a>max){max=a;best=cs[i];}}" +
                    "return best?best.toDataURL('image/png'):null;"
            );
            if (dataUrl != null && dataUrl.startsWith("data:image")) return dataUrl;
        } catch (Exception ignored) { }

        return null;
    }

    private boolean isValidPageImageUrl(String src) {
        if (src == null || src.isBlank()) return false;
        String lower = src.toLowerCase();
        if (lower.contains("placeholder") || lower.contains("logo") ||
            lower.contains("button") || lower.contains("icon") ||
            lower.contains("thumbnail") || lower.contains("thumb") ||
            lower.contains("favicon") || lower.contains("loading")) return false;
        return lower.startsWith("http") || lower.startsWith("data:image");
    }

    // ------------------------------------------------------------------
    // Download
    // ------------------------------------------------------------------

    public List<File> downloadImages(List<String> imageUrls, String outputDir) {
        List<File> downloaded = new ArrayList<>();
        Path dir = Paths.get(outputDir);
        try { Files.createDirectories(dir); }
        catch (IOException e) { System.err.println("[eenadu] Cannot create dir: " + e.getMessage()); return downloaded; }

        HttpClient http = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.ALWAYS)
                .connectTimeout(Duration.ofSeconds(30)).build();

        for (int i = 0; i < imageUrls.size(); i++) {
            System.out.printf("[eenadu] Page %d/%d%n", i + 1, imageUrls.size());
            try {
                File saved = downloadPageWithFallback(imageUrls.get(i), i + 1, dir, http);
                if (saved != null) downloaded.add(saved);
            } catch (Exception e) {
                System.err.printf("[eenadu] Error page %d: %s%n", i + 1, e.getMessage());
            }
        }
        return downloaded;
    }

    private File downloadPageWithFallback(String primaryUrl, int pageNum,
                                          Path dir, HttpClient http) throws Exception {
        // Canvas data URL
        if (primaryUrl.startsWith("data:image")) {
            byte[] bytes = java.util.Base64.getDecoder()
                    .decode(primaryUrl.substring(primaryUrl.indexOf(',') + 1));
            Path out = dir.resolve(String.format("page_%03d.png", pageNum));
            Files.write(out, bytes);
            return out.toFile();
        }

        // For _hr.png URLs also fetch the paired _hr.jpg for compositing
        String jpgUrl = primaryUrl.toLowerCase().endsWith("_hr.png")
                ? primaryUrl.substring(0, primaryUrl.length() - 4) + ".jpg" : null;

        byte[] pngBytes = httpFetch(primaryUrl, http);
        byte[] jpgBytes = jpgUrl != null ? httpFetch(jpgUrl, http) : null;

        boolean pngOk = pngBytes != null && pngBytes.length >= MIN_VALID_IMAGE_BYTES;
        boolean jpgOk = jpgBytes != null && jpgBytes.length >= MIN_VALID_IMAGE_BYTES;

        System.out.printf("[eenadu]   PNG: %s  JPG: %s%n",
                pngBytes != null ? pngBytes.length + "b" + (pngOk ? "" : " (too small)") : "n/a",
                jpgBytes != null ? jpgBytes.length + "b" + (jpgOk ? "" : " (too small)") : "n/a");

        Path outPath = dir.resolve(String.format("page_%03d.png", pageNum));

        if (pngOk && jpgOk) {
            try {
                BufferedImage jpgImg = ImageIO.read(new java.io.ByteArrayInputStream(jpgBytes));
                BufferedImage pngImg = ImageIO.read(new java.io.ByteArrayInputStream(pngBytes));
                if (jpgImg != null && pngImg != null) {
                    int w = jpgImg.getWidth(), h = jpgImg.getHeight();
                    BufferedImage composite = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                    java.awt.Graphics2D g = composite.createGraphics();
                    g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
                            java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    g.setRenderingHint(java.awt.RenderingHints.KEY_RENDERING,
                            java.awt.RenderingHints.VALUE_RENDER_QUALITY);
                    g.drawImage(jpgImg, 0, 0, null);   // base layer: photos
                    g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER));
                    g.drawImage(pngImg, 0, 0, w, h, null); // overlay: sharp text
                    g.dispose();
                    ImageIO.write(composite, "png", outPath.toFile());
                    return outPath.toFile();
                }
            } catch (Exception e) {
                System.err.println("[eenadu] Composite failed, falling back to PNG: " + e.getMessage());
            }
        }

        if (pngOk) { Files.write(outPath, pngBytes); return outPath.toFile(); }

        if (jpgOk) {
            Path jpgOut = dir.resolve(String.format("page_%03d.jpg", pageNum));
            Files.write(jpgOut, jpgBytes);
            return jpgOut.toFile();
        }

        System.err.printf("[eenadu] Both layers unavailable for page %d.%n", pageNum);
        return null;
    }

    private byte[] httpFetch(String url, HttpClient http) {
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Cookie", cookieHeader)
                    .header("User-Agent",
                            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) " +
                            "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36")
                    .header("Referer", EenaduConfig.BASE_URL)
                    .GET().timeout(Duration.ofSeconds(60)).build();
            HttpResponse<byte[]> resp = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
            return resp.statusCode() == 200 ? resp.body() : null;
        } catch (Exception e) { return null; }
    }

    // ------------------------------------------------------------------
    // Screenshot fallback
    // ------------------------------------------------------------------

    public List<File> takeScreenshots(int totalPages, String outputDir, String date) {
        List<File> screenshots = new ArrayList<>();
        Path dir = Paths.get(outputDir);
        try { Files.createDirectories(dir); }
        catch (IOException e) { System.err.println("[eenadu] Cannot create dir: " + e.getMessage()); return screenshots; }

        // Navigate to the edition first
        int firstPid = discoverFirstPageId(date);
        if (firstPid != -1) {
            driver.get(String.format("%s/Home/Index?date=%s&eid=%d&pid=%d",
                    EenaduConfig.BASE_URL, date, EenaduConfig.EDITION_ID, firstPid));
            sleep(EenaduConfig.PAGE_LOAD_WAIT_MS);
        }

        System.out.println("[eenadu] Capturing " + totalPages + " screenshots…");
        for (int i = 0; i < totalPages; i++) {
            Path out = dir.resolve(String.format("page_%03d.png", i + 1));
            try {
                File tmp = ((TakesScreenshot) driver).getScreenshotAs(OutputType.FILE);
                Files.copy(tmp.toPath(), out, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                screenshots.add(out.toFile());
                if (i < totalPages - 1) {
                    ((JavascriptExecutor) driver).executeScript("if(typeof NextPage==='function') NextPage();");
                    sleep(EenaduConfig.PAGE_LOAD_WAIT_MS);
                }
            } catch (Exception e) {
                System.err.println("[eenadu] Screenshot error page " + (i + 1) + ": " + e.getMessage());
            }
        }
        return screenshots;
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private String buildCookieHeader() {
        Set<Cookie> cookies = driver.manage().getCookies();
        StringBuilder sb = new StringBuilder();
        for (Cookie c : cookies) {
            if (sb.length() > 0) sb.append("; ");
            sb.append(c.getName()).append("=").append(c.getValue());
        }
        return sb.toString();
    }

    private void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) { }
    }
}
