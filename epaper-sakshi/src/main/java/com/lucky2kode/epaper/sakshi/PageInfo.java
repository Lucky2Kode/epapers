package com.lucky2kode.epaper.sakshi;

public class PageInfo {

    private int    pageId;
    private String pageNo;
    private String pageNumber;
    private String editionId;
    private String editionDate;
    private String editionName;

    // Image URLs by resolution (best → lowest)
    private String xxHighResolution;    // Full resolution (best)
    private String xHighResolution;     // High resolution
    private String xHighResolutionPng;  // High resolution PNG
    private String highResolution;      // Medium resolution
    private String lowResolution;       // Thumbnail

    // --- Getters & Setters ---

    public int    getPageId()     { return pageId; }
    public void   setPageId(int v)      { pageId = v; }

    public String getPageNo()     { return pageNo; }
    public void   setPageNo(String v)   { pageNo = v; }

    public String getPageNumber() { return pageNumber; }
    public void   setPageNumber(String v) { pageNumber = v; }

    public String getEditionId()  { return editionId; }
    public void   setEditionId(String v) { editionId = v; }

    public String getEditionDate() { return editionDate; }
    public void   setEditionDate(String v) { editionDate = v; }

    public String getEditionName() { return editionName; }
    public void   setEditionName(String v) { editionName = v; }

    public String getXxHighResolution()    { return xxHighResolution; }
    public void   setXxHighResolution(String v)   { xxHighResolution = v; }

    public String getXHighResolution()     { return xHighResolution; }
    public void   setXHighResolution(String v)    { xHighResolution = v; }

    public String getXHighResolutionPng()  { return xHighResolutionPng; }
    public void   setXHighResolutionPng(String v) { xHighResolutionPng = v; }

    public String getHighResolution()      { return highResolution; }
    public void   setHighResolution(String v)     { highResolution = v; }

    public String getLowResolution()       { return lowResolution; }
    public void   setLowResolution(String v)      { lowResolution = v; }

    /** Returns the best available URL for the requested quality, falling back to lower. */
    public String getImageUrl(Resolution resolution) {
        return switch (resolution) {
            case BEST   -> firstNonEmpty(xxHighResolution, xHighResolution, highResolution, lowResolution);
            case HIGH   -> firstNonEmpty(xHighResolution, xxHighResolution, highResolution, lowResolution);
            case MEDIUM -> firstNonEmpty(highResolution, xHighResolution, xxHighResolution, lowResolution);
            case LOW    -> firstNonEmpty(lowResolution, highResolution, xHighResolution, xxHighResolution);
        };
    }

    private static String firstNonEmpty(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v;
        }
        return null;
    }

    public enum Resolution { BEST, HIGH, MEDIUM, LOW }

    @Override
    public String toString() {
        return String.format("Page[id=%d, no=%s, edition=%s, date=%s]",
                pageId, pageNo, editionName, editionDate);
    }
}
