package com.lucky2kode.epaper.sakshi;

public class SakshiConfig {

    // =========================================================
    //  EDITION  —  99 = Andhra Pradesh Main edition
    // =========================================================
    public static final String EDITION_ID = "99";

    // =========================================================
    //  OUTPUT
    // =========================================================
    public static final String BASE_OUTPUT_DIR = "./downloads";
    public static final boolean CREATE_COMBINED_PDF = true;

    // =========================================================
    //  IMAGE QUALITY
    // =========================================================
    /** Download resolution: BEST, HIGH, MEDIUM, LOW */
    public static final PageInfo.Resolution RESOLUTION = PageInfo.Resolution.BEST;

    // =========================================================
    //  INTERNAL
    // =========================================================
    public static final String API_URL  = "https://epaper.sakshi.com/Home/GetAllpagespost";
    public static final String BASE_URL = "https://epaper.sakshi.com/";
}
