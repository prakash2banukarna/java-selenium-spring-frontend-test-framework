package e2e.ui.pages;

import lombok.extern.slf4j.Slf4j;
import org.openqa.selenium.By;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@Scope("cucumber-glue")
public class JobSearchPage extends BasePage {

    private static final Map<String, String> DATE_FILTER_MAP = Map.of(
            "Past 24 hours", "r86400",
            "Past week",     "r604800",
            "Past month",    "r2592000"
    );

    // Work type codes
    private static final String WT_REMOTE = "2";
    private static final String WT_HYBRID = "3";
    private static final String WT_ONSITE = "1";

    // GeoIds — public so JobSearchSteps can use for labelling
    public static final String GEO_UNITED_KINGDOM = "101165590";
    public static final String GEO_LONDON_AREA    = "90009496";
    public static final String GEO_GREATER_LONDON = "102257491";

    private final By jobCardBy = By.cssSelector("li[data-occludable-job-id]");

    /**
     * Builds all search URLs based on work type.
     * Remote  → United Kingdom
     * Hybrid  → London Area + Greater London
     * Onsite  → London Area + Greater London
     * All     → all of the above (5 URLs total)
     */
    public List<String> buildSearchUrls(List<String> roles,
                                        String dateFilter,
                                        String workType) {
        String tpr           = DATE_FILTER_MAP.getOrDefault(dateFilter, "r86400");
        String combinedRoles = URLEncoder.encode(
                String.join(" OR ", roles), StandardCharsets.UTF_8);

        List<String> urls = new ArrayList<>();

        switch (workType.toUpperCase()) {
            case "REMOTE" ->
                    urls.add(buildUrl(combinedRoles, tpr, WT_REMOTE, GEO_UNITED_KINGDOM));

            case "HYBRID" -> {
                urls.add(buildUrl(combinedRoles, tpr, WT_HYBRID, GEO_LONDON_AREA));
                urls.add(buildUrl(combinedRoles, tpr, WT_HYBRID, GEO_GREATER_LONDON));
            }

            case "ONSITE" -> {
                urls.add(buildUrl(combinedRoles, tpr, WT_ONSITE, GEO_LONDON_AREA));
                urls.add(buildUrl(combinedRoles, tpr, WT_ONSITE, GEO_GREATER_LONDON));
            }

            default -> {
                // ALL
                urls.add(buildUrl(combinedRoles, tpr, WT_REMOTE, GEO_UNITED_KINGDOM));
                urls.add(buildUrl(combinedRoles, tpr, WT_HYBRID, GEO_LONDON_AREA));
                urls.add(buildUrl(combinedRoles, tpr, WT_HYBRID, GEO_GREATER_LONDON));
                urls.add(buildUrl(combinedRoles, tpr, WT_ONSITE, GEO_LONDON_AREA));
                urls.add(buildUrl(combinedRoles, tpr, WT_ONSITE, GEO_GREATER_LONDON));
            }
        }

        log.info("Built {} URL(s) for workType: '{}'", urls.size(), workType);
        return urls;
    }

    /**
     * Navigates to a URL with retry on 429.
     * Returns true if page loaded successfully, false if failed after retries.
     */
    public boolean navigateTo(String url) {
        int attempts = 0;

        while (attempts < 3) {
            driver.get(url);
            log.info("Navigated (attempt {}) — {}", attempts + 1, url);

            if (driver.getPageSource().contains("HTTP ERROR 429")
                    || driver.getPageSource().contains("This page isn't working")) {
                attempts++;
                long wait = 30000 + (long)(Math.random() * 30000);
                log.warn("Rate limited (429) — waiting {}ms before retry...", wait);
                try { Thread.sleep(wait); }
                catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                continue;
            }

            try {
                waitElements(jobCardBy);
                log.info("Job results loaded");
                return true;
            } catch (Exception e) {
                log.warn("No cards found for this URL — skipping");
                return false;
            }
        }

        log.error("Failed after 3 attempts — skipping URL");
        return false;
    }

    private String buildUrl(String encodedKeywords, String tpr,
                            String workType, String geoId) {
        // Use new search-results endpoint LinkedIn switched to
        return "https://www.linkedin.com/jobs/search-results/"
                + "?keywords="  + encodedKeywords
                + "&f_TPR="     + tpr
                + "&f_WT="      + workType
                + "&geoId="     + geoId
                + "&origin=JOB_SEARCH_PAGE_JOB_FILTER";
    }

    @Override
    public boolean isAt() {
        return wait.until(d -> !driver.findElements(jobCardBy).isEmpty());
    }
}