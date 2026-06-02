package com.lucky2kode.epaper.sakshi;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Calls the Sakshi ePaper API to retrieve all page metadata for an edition.
 * POST /Home/GetAllpagespost → JSON array of page image URLs (no login required).
 */
public class SakshiApiClient {

    private final HttpClient httpClient;

    public SakshiApiClient() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(30))
                .followRedirects(HttpClient.Redirect.ALWAYS)
                .build();
    }

    /**
     * @param editionId   e.g. "99" (Andhra Pradesh Main)
     * @param editionDate e.g. "01/06/2026" (DD/MM/YYYY)
     * @return ordered list of {@link PageInfo} objects
     */
    public List<PageInfo> getAllPages(String editionId, String editionDate) throws Exception {
        String body = String.format(
                "{\"editionid\":\"%s\",\"editiondate\":\"%s\",\"email\":\"\"}",
                editionId, editionDate);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(SakshiConfig.API_URL))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json, text/javascript, */*; q=0.01")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Referer", SakshiConfig.BASE_URL)
                .header("User-Agent",
                        "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) "
                        + "AppleWebKit/537.36 Chrome/120.0 Safari/537.36")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        System.out.println("[sakshi] Calling API for " + editionDate + " eid=" + editionId);
        HttpResponse<String> response =
                httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new RuntimeException(
                    "[sakshi] API returned HTTP " + response.statusCode() + ": " + response.body());
        }

        String responseBody = response.body().trim();
        if (responseBody.isEmpty() || responseBody.equals("null")) {
            throw new RuntimeException(
                    "[sakshi] API returned empty response – check edition ID and date.");
        }

        return parsePages(responseBody);
    }

    private List<PageInfo> parsePages(String json) {
        List<PageInfo> pages = new ArrayList<>();

        JSONArray arr;
        try {
            arr = new JSONArray(json);
        } catch (Exception e) {
            JSONObject wrapper = new JSONObject(json);
            String key = wrapper.keys().hasNext() ? wrapper.keys().next() : null;
            if (key == null) throw new RuntimeException(
                    "[sakshi] Unexpected JSON: " + json.substring(0, Math.min(200, json.length())));
            arr = wrapper.getJSONArray(key);
        }

        for (int i = 0; i < arr.length(); i++) {
            JSONObject obj = arr.getJSONObject(i);
            PageInfo p = new PageInfo();
            p.setPageId(obj.optInt("PageId", 0));
            p.setPageNo(obj.optString("PageNo", String.valueOf(i + 1)));
            p.setPageNumber(obj.optString("PageNumber", "Page " + (i + 1)));
            p.setEditionId(obj.optString("EditionID", ""));
            p.setEditionDate(obj.optString("EditionDate", ""));
            p.setEditionName(obj.optString("EditionName", "").trim());
            p.setXxHighResolution(obj.optString("XXHighResolution", ""));
            p.setXHighResolution(obj.optString("XHighResolution", ""));
            p.setXHighResolutionPng(obj.optString("XHighResolutionPNG", ""));
            p.setHighResolution(obj.optString("HighResolution", ""));
            p.setLowResolution(obj.optString("LowResolution", ""));
            pages.add(p);
        }
        return pages;
    }
}
