package e2e.ui.pages;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import org.openqa.selenium.By;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Slf4j
@Component
@Scope("cucumber-glue")
public class JobResultsPage extends BasePage {

    // ── Selectors ─────────────────────────────────────────────────────────────

    private final By jobCardBy = By.cssSelector(
            "li[data-occludable-job-id]"
    );
    private final By jobCardClickableBy = By.cssSelector(
            "div.job-card-container--clickable"
    );
    private final By jobTitleBy = By.cssSelector(
            "h1.t-24.t-bold.inline"
    );
    private final By companyNameBy = By.cssSelector(
            "div.job-details-jobs-unified-top-card__company-name a, "
                    + "span.jobs-unified-top-card__company-name a"
    );
    private final By jobDescriptionBy = By.cssSelector(
            "div.jobs-description__content"
    );
    private final By applyButtonBy = By.cssSelector(
            "div.jobs-apply-button--top-card button, "
                    + "div.jobs-apply-button--top-card a"
    );
    private final By nextPageBy = By.cssSelector(
            "button[aria-label='View next page']"
    );
    private final By premiumBannerCloseBy = By.cssSelector(
            "button[aria-label='Dismiss'], "
                    + "button.msg-overlay-bubble-header__control--close-btn"
    );

    // ── Relevance filter ──────────────────────────────────────────────────────

    private static final List<String> RELEVANT_KEYWORDS = List.of(
            "sdet",
            "test automation",
            "automation engineer",
            "qa engineer",
            "qa automation",
            "engineer in test",
            "automation test",
            "quality assurance engineer",
            "tester",
            "test engineer",            // ← ADD — catches "Test Engineer" roles
            "test lead",                // ← ADD — catches "Automation Test Lead"
            "qa lead",
            "test"
    );

    // ── Internal state ────────────────────────────────────────────────────────

    private final List<ObjectNode> allCollectedJobs = new ArrayList<>();
    private String scrapedAt;

    // ─────────────────────────────────────────────────────────────────────────
    // Public API
    // ─────────────────────────────────────────────────────────────────────────

    public void collectJobs(String label, String filterLabel,
                            int maxJobs, int maxPages, Set<String> seenJobIds) {

        if (scrapedAt == null) {
            scrapedAt = LocalDateTime.now()
                    .format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        }

        if (driver.findElements(jobCardBy).isEmpty()) {
            log.info("  No results for '{}' — skipping", label);
            return;
        }

        int     collected   = 0;
        int     page        = 1;
        boolean hasNextPage = true;

        while (hasNextPage && collected < maxJobs && page <= maxPages) {
            log.info("  Page {} — {}", page, label);

            tryDismiss(premiumBannerCloseBy);

            try {
                waitElements(jobCardBy);
            } catch (Exception e) {
                log.warn("  Cards not found on page {} — stopping", page);
                break;
            }

            debugPageCards(page);

            int totalCards = driver.findElements(jobCardBy).size();
            log.info("  Found {} cards on page {}", totalCards, page);

            for (int i = 0; i < totalCards; i++) {
                if (collected >= maxJobs) break;

                try {
                    // Scroll card into view to force LinkedIn to render it
                    List<WebElement> freshCards = driver.findElements(jobCardBy);
                    if (i >= freshCards.size()) {
                        log.warn("  Card index {} gone — stopping page", i);
                        break;
                    }

                    WebElement card = freshCards.get(i);
                    javascriptExecutor.executeScript(
                            "arguments[0].scrollIntoView({block:'center'," +
                                    "behavior:'smooth'});", card);
                    randomDelay(600, 1000);

                    // Re-fetch after scroll — attributes now populated
                    freshCards = driver.findElements(jobCardBy);
                    if (i >= freshCards.size()) break;
                    card = freshCards.get(i);

                    String jobId = card.getAttribute("data-occludable-job-id");

                    // Wait for jobId if not yet rendered
                    if (jobId == null || jobId.isBlank()) {
                        final int idx = i;
                        try {
                            new WebDriverWait(driver, Duration.ofSeconds(3))
                                    .until(d -> {
                                        List<WebElement> c = d.findElements(jobCardBy);
                                        if (idx >= c.size()) return false;
                                        String id = c.get(idx)
                                                .getAttribute("data-occludable-job-id");
                                        return id != null && !id.isBlank();
                                    });
                            freshCards = driver.findElements(jobCardBy);
                            card  = freshCards.get(i);
                            jobId = card.getAttribute("data-occludable-job-id");
                        } catch (Exception e) {
                            log.info("  Card {} — no jobId after wait, skipping", i);
                            continue;
                        }
                    }

                    if (seenJobIds.contains(jobId)) {
                        log.info("  Duplicate — jobId: {}", jobId);
                        continue;
                    }

                    ObjectNode job = extractJob(card, jobId, label);

                    if (!isTitleRelevant(job.path("title").asText())) {
                        log.info("  Irrelevant title skipped: '{}'",
                                job.path("title").asText());
                        continue;
                    }

                    seenJobIds.add(jobId);
                    allCollectedJobs.add(job);
                    collected++;

                    log.info("  [+{}] {} — {} (jobId: {})",
                            collected,
                            job.path("title").asText(),
                            job.path("company").asText(),
                            jobId);

                    randomDelay(1200, 2500);

                } catch (Exception e) {
                    log.warn("  Skipping card index {} — {}", i, e.getMessage());
                }
            }

            page++;

            // Check page limit BEFORE attempting navigation
            if (page > maxPages) {
                log.info("  Page limit ({}) reached — stopping", maxPages);
                hasNextPage = false;
            } else if (collected < maxJobs) {
                hasNextPage = tryGoToNextPage();
            } else {
                hasNextPage = false;
            }
        }

        log.info("  Collected {} jobs for '{}' — total so far: {}",
                collected, label, allCollectedJobs.size());
    }

    public void saveCollectedJobs(String outputPath) throws IOException {
        ObjectMapper mapper   = new ObjectMapper();
        ObjectNode  root      = mapper.createObjectNode();
        ArrayNode   jobsArray = mapper.createArrayNode();

        allCollectedJobs.forEach(jobsArray::add);

        // Summary breakdown by label
        ObjectNode byLabel = mapper.createObjectNode();
        allCollectedJobs.forEach(job -> {
            String label = job.path("searchedRole").asText("Unknown");
            byLabel.put(label, byLabel.path(label).asInt(0) + 1);
        });

        root.put("scrapedAt",      scrapedAt);
        root.put("totalCollected", allCollectedJobs.size());
        root.set("byWorkType",     byLabel);
        root.set("jobs",           jobsArray);

        File outputFile = new File(outputPath);
        outputFile.getParentFile().mkdirs();
        mapper.writerWithDefaultPrettyPrinter().writeValue(outputFile, root);

        log.info("Saved {} unique jobs → {}", allCollectedJobs.size(), outputPath);
        log.info("Breakdown: {}", byLabel);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Private helpers
    // ─────────────────────────────────────────────────────────────────────────

    private ObjectNode extractJob(WebElement card, String jobId, String label) {
        try {
            javascriptExecutor.executeScript(
                    "arguments[0].scrollIntoView({block:'center'});", card);
            WebElement clickable = card.findElement(jobCardClickableBy);
            jsClick(clickable);

            new WebDriverWait(driver, Duration.ofSeconds(25))
                    .until(ExpectedConditions.visibilityOfElementLocated(jobTitleBy));

        } catch (StaleElementReferenceException e) {
            log.warn("  Stale on click jobId {} — retrying", jobId);
            jsClick(By.cssSelector(
                    "li[data-occludable-job-id='" + jobId
                            + "'] div.job-card-container--clickable"));
            new WebDriverWait(driver, Duration.ofSeconds(25))
                    .until(ExpectedConditions.visibilityOfElementLocated(jobTitleBy));
        }

        // Wait for JD text to load — not just skeleton
        try {
            new WebDriverWait(driver, Duration.ofSeconds(15))
                    .until(d -> {
                        List<WebElement> els = d.findElements(jobDescriptionBy);
                        return !els.isEmpty()
                                && els.get(0).getText() != null
                                && els.get(0).getText().length() > 50;
                    });
        } catch (Exception e) {
            log.warn("  JD text wait timed out for jobId: {}", jobId);
        }

        String title   = safeRead(jobTitleBy,       "Unknown Title");
        String company = safeRead(companyNameBy,    "Unknown Company");
        String jd      = safeRead(jobDescriptionBy, "");
        String link    = extractApplyLink();

        // Derive workType and location from label
        String workType = label.startsWith("Remote")  ? "Remote"
                : label.startsWith("Hybrid")  ? "Hybrid"
                : label.startsWith("On-site") ? "On-site"
                : "Unknown";
        String location = label.contains("United Kingdom") ? "United Kingdom"
                : "London";

        ObjectMapper mapper = new ObjectMapper();
        ObjectNode   job    = mapper.createObjectNode();
        job.put("jobId",        jobId);
        job.put("searchedRole", label);
        job.put("workType",     workType);
        job.put("location",     location);
        job.put("title",        title.strip());
        job.put("company",      company.strip());
        job.put("description",  jd.strip());
        job.put("link",         link);

        return job;
    }

    private String extractApplyLink() {
        try {
            List<WebElement> els = driver.findElements(applyButtonBy);
            if (els.isEmpty()) return driver.getCurrentUrl();
            String href = els.get(0).getAttribute("href");
            return (href != null && !href.isBlank()) ? href : driver.getCurrentUrl();
        } catch (Exception e) {
            return driver.getCurrentUrl();
        }
    }

    private boolean isTitleRelevant(String title) {
        String lower = title.toLowerCase();
        return RELEVANT_KEYWORDS.stream().anyMatch(lower::contains);
    }

    private String safeRead(By by, String fallback) {
        try {
            List<WebElement> els = driver.findElements(by);
            return els.isEmpty() ? fallback : els.get(0).getText();
        } catch (Exception e) {
            log.warn("safeRead failed for {}: {}", by, e.getMessage());
            return fallback;
        }
    }

    private boolean tryGoToNextPage() {
        try {
            javascriptExecutor.executeScript(
                    "window.scrollTo(0, document.body.scrollHeight)");
            randomDelay(800, 1200);

            List<WebElement> btn = driver.findElements(nextPageBy);
            if (btn.isEmpty() || !btn.get(0).isEnabled()) {
                log.info("  No more pages");
                return false;
            }

            String currentUrl = driver.getCurrentUrl();
            jsClick(nextPageBy);
            log.info("  Navigating to next page...");

            new WebDriverWait(driver, Duration.ofSeconds(15))
                    .until(d -> !d.getCurrentUrl().equals(currentUrl));

            javascriptExecutor.executeScript("window.scrollTo(0, 0)");
            randomDelay(1500, 2000);

            log.info("  Next page loaded");
            return true;

        } catch (Exception e) {
            log.warn("  Pagination stopped: {}", e.getMessage());
            return false;
        }
    }

    private void debugPageCards(int page) {
        List<WebElement> cards = driver.findElements(jobCardBy);
        log.info("  ═══ DEBUG PAGE {} — total li: {} ═══", page, cards.size());
        for (int i = 0; i < Math.min(cards.size(), 5); i++) {
            try {
                WebElement card  = cards.get(i);
                String jobId     = card.getAttribute("data-occludable-job-id");
                String text      = card.getText();
                String firstLine = text != null && text.contains("\n")
                        ? text.substring(0, text.indexOf("\n"))
                        : text;
                log.info("  Card [{}] — jobId: '{}' — text: '{}'",
                        i, jobId, firstLine);
            } catch (Exception e) {
                log.info("  Card [{}] — error: {}", i, e.getMessage());
            }
        }
        log.info("  ═══════════════════════════════════════");
    }

    private void randomDelay(int minMs, int maxMs) {
        try {
            long delay = minMs + (long)(Math.random() * (maxMs - minMs));
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public boolean isAt() {
        return wait.until(d -> !driver.findElements(jobCardBy).isEmpty());
    }
}