package com.lucky2kode.epaper.andhrajyothi;

public class AndhraJyothiConfig {

    // =========================================================
    //  EDITION  –  182 = default (Hyderabad / main) edition
    // =========================================================
    public static final int EDITION_ID = 182;

    // =========================================================
    //  OUTPUT
    // =========================================================
    /** Base output directory. Paper name and date subfolders are appended automatically. */
    public static final String BASE_OUTPUT_DIR = "./downloads";

    public static final boolean CREATE_COMBINED_PDF = true;

    // =========================================================
    //  BROWSER / CAPTURE
    // =========================================================
    public static final boolean HEADLESS = true;

    /** Device pixel ratio – 1.5 = good balance of speed and quality; 2.0 = maximum sharpness. */
    public static final double DEVICE_SCALE_FACTOR = 1.5;

    public static final int VIEWPORT_WIDTH  = 1920;
    public static final int VIEWPORT_HEIGHT = 1080;

    /** Safety cap on page turns per edition. */
    public static final int MAX_PAGES = 200;

    // =========================================================
    //  INTERNAL
    // =========================================================
    public static final String BASE_URL = "https://epaper.andhrajyothy.com";
}
