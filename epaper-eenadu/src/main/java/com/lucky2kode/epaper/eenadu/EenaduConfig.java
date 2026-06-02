package com.lucky2kode.epaper.eenadu;

public class EenaduConfig {

    // =========================================================
    //  CREDENTIALS
    // =========================================================
    public static String USERNAME = "mohanreddy.tanguturi@gmail.com";
    public static String PASSWORD = "Rishith@2026";

    // =========================================================
    //  EDITION
    // =========================================================
    /** Edition ID from the URL eid= parameter.  2 = Hyderabad. */
    public static final int EDITION_ID = 2;

    // =========================================================
    //  OUTPUT
    // =========================================================
    /** Base output directory. Paper name and date subfolders are appended automatically. */
    public static final String BASE_OUTPUT_DIR = "./downloads";

    public static final boolean DOWNLOAD_INDIVIDUAL_PAGES = true;
    public static final boolean CREATE_COMBINED_PDF = true;

    // =========================================================
    //  BROWSER
    // =========================================================
    public static final boolean HEADLESS = true;
    public static final int MAX_PAGES = 60;
    public static final long PAGE_LOAD_WAIT_MS = 3000;

    // =========================================================
    //  INTERNAL
    // =========================================================
    public static final String BASE_URL = "https://epaper.eenadu.net";
}
