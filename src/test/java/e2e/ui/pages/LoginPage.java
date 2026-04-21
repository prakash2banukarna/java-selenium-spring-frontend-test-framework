package e2e.ui.pages;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import org.openqa.selenium.By;
import org.openqa.selenium.Cookie;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.FindBy;
import org.openqa.selenium.support.How;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import java.io.File;

@Slf4j
@Component
@Scope("cucumber-glue")
public class LoginPage extends BasePage {

    @FindBy(how = How.ID, using = "username")
    private WebElement usernameField;

    @FindBy(how = How.ID, using = "password")
    private WebElement passwordField;

    private static final String COOKIES_FILE = "output/linkedin_session.json";


    private final By submitButtonBy = By.cssSelector("button[type='submit']");


    public LoginPage loginOrLoadSession(String username, String password) {
        driver.get("https://www.linkedin.com");

        // Try loading saved cookies first
        if (loadCookies()) {
            driver.navigate().refresh();
            // Check if still logged in
            if (!driver.getCurrentUrl().contains("login")) {
                log.info("Session restored from cookies — skipping login");
                return this;
            }
            log.info("Saved session expired — logging in fresh");
        }

        // Fresh login
        login(username, password);

        // Save cookies for next run
        saveCookies();
        return this;
    }

    private void saveCookies() {
        try {
            ObjectMapper mapper = new ObjectMapper();
            ArrayNode arr = mapper.createArrayNode();
            for (Cookie c : driver.manage().getCookies()) {
                ObjectNode node = mapper.createObjectNode();
                node.put("name",   c.getName());
                node.put("value",  c.getValue());
                node.put("domain", c.getDomain() != null ? c.getDomain() : "");
                node.put("path",   c.getPath()   != null ? c.getPath()   : "/");
                arr.add(node);
            }
            new File("output").mkdirs();
            mapper.writerWithDefaultPrettyPrinter()
                    .writeValue(new File(COOKIES_FILE), arr);
            log.info("Session cookies saved to {}", COOKIES_FILE);
        } catch (Exception e) {
            log.warn("Could not save cookies: {}", e.getMessage());
        }
    }

    private boolean loadCookies() {
        try {
            File f = new File(COOKIES_FILE);
            if (!f.exists()) return false;

            ObjectMapper mapper = new ObjectMapper();
            ArrayNode arr = (ArrayNode) mapper.readTree(f);
            driver.get("https://www.linkedin.com");

            for (var node : arr) {
                try {
                    driver.manage().addCookie(new Cookie(
                            node.get("name").asText(),
                            node.get("value").asText(),
                            node.get("domain").asText(),
                            node.get("path").asText(),
                            null
                    ));
                } catch (Exception ignored) {}
            }
            log.info("Loaded {} cookies from session file", arr.size());
            return true;
        } catch (Exception e) {
            log.warn("Could not load cookies: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Navigates to LinkedIn login page, enters credentials and submits.
     * Waits until the feed/nav is visible to confirm login succeeded.
     */
    public LoginPage login(String username, String password) {
        driver.get("https://www.linkedin.com/login");
        log.info("Navigated to LinkedIn login page");

        waitElement(usernameField);
        writeText(usernameField, username);
        writeText(passwordField, password);
        jsClick(submitButtonBy);
        log.info("Credentials submitted — waiting for redirect");

        // Wait until URL no longer contains 'login' — works for any landing page
        wait.until(d -> !d.getCurrentUrl().contains("login"));
        log.info("Login confirmed — landed on: {}", driver.getCurrentUrl());

        return this;
    }

    @Override
    public boolean isAt() {
        return wait.until(d -> usernameField.isDisplayed());
    }
}