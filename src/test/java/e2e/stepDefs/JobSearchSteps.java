package e2e.stepDefs;

import e2e.ui.pages.JobResultsPage;
import e2e.ui.pages.JobSearchPage;
import e2e.ui.pages.LoginPage;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Slf4j
public class JobSearchSteps {

    @Value("${jobs.max.pages:99}")  // default 99 = effectively no page limit
    private int maxPages;

    @Value("${jobs.output.path:output/jobs.json}")
    private String outputPath;

    @Value("${jobs.max.per.role:20}")
    private int maxPerRole;

    @Value("${linkedin.username}")
    private String username;

    @Value("${linkedin.password}")
    private String password;

    @Value("${jobs.roles}")
    private String rolesRaw;

    @Value("${jobs.work.type:ALL}")
    private String workType;

    @Autowired
    private LoginPage loginPage;

    @Autowired
    private JobSearchPage jobSearchPage;

    @Autowired
    private JobResultsPage jobResultsPage;

    private final Set<String> seenJobIds = new LinkedHashSet<>();

    @Given("I login to LinkedIn")
    public void iLoginToLinkedIn() {
        loginPage.loginOrLoadSession(username, password);
        log.info("LinkedIn session ready");
    }

    @When("I search and collect jobs filtered by {string}")
    public void iSearchAndCollectJobsFilteredBy(String filter) throws Exception {
        List<String> roles = Arrays.stream(rolesRaw.split(","))
                .map(String::trim)
                .filter(r -> !r.isBlank())
                .toList();

        List<String> urls = jobSearchPage.buildSearchUrls(roles, filter, workType);
        log.info("Built {} search URL(s) — workType: '{}'", urls.size(), workType);

        for (int i = 0; i < urls.size(); i++) {
            String url   = urls.get(i);
            String label = deriveLabel(url);

            log.info("── Search {}/{}: {} ──", i + 1, urls.size(), label);

            boolean loaded = jobSearchPage.navigateTo(url);
            if (!loaded) {
                log.warn("Skipping {} — page failed to load", label);
                continue;
            }

            jobResultsPage.collectJobs(label, filter, maxPerRole, maxPages, seenJobIds);

            // Pause between searches to avoid rate limiting
            if (i < urls.size() - 1) {
                long delay = 20000 + (long)(Math.random() * 20000);
                log.info("Waiting {}ms before next search...", delay);
                Thread.sleep(delay);
            }
        }

        log.info("All searches complete — total unique jobs: {}", seenJobIds.size());
    }

    @Then("the jobs are saved to the output file")
    public void theJobsAreSavedToTheOutputFile() throws Exception {
        jobResultsPage.saveCollectedJobs(outputPath);
        log.info("Jobs saved to: '{}'", outputPath);
    }



    private String deriveLabel(String url) {
        String wt  = url.contains("f_WT=2") ? "Remote"
                : url.contains("f_WT=3") ? "Hybrid"
                : "On-site";
        String loc = url.contains(JobSearchPage.GEO_UNITED_KINGDOM) ? "United Kingdom"
                : url.contains(JobSearchPage.GEO_LONDON_AREA)    ? "London Area"
                : url.contains(JobSearchPage.GEO_GREATER_LONDON) ? "Greater London"
                : "Unknown";
        return wt + " — " + loc;
    }
}