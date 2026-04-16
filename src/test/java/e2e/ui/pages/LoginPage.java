package e2e.ui.pages;

import lombok.extern.slf4j.Slf4j;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.FindBy;
import org.openqa.selenium.support.How;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Slf4j
@Component
@Scope("cucumber-glue")
public class LoginPage extends BasePage {

    @FindBy(how = How.ID, using = "username")
    private WebElement usernameField;

    @FindBy(how = How.ID, using = "password")
    private WebElement passwordField;

    private final By submitButtonBy    = By.cssSelector("button[type='submit']");

    // Cookie consent — full page accept button
    private final By cookieAcceptBy    = By.cssSelector(
            "button[action-type='ACCEPT'], "
                    + "button[data-tracking-control-name='ga-cookie.consent.accept.v3']"
    );

    // "Continue as X" — dismiss to get to email/password form
    private final By notYouLinkBy      = By.cssSelector(
            "a[data-tracking-control-name='auth_front_continue-as-member_not-you-link'], "
                    + "button[data-tracking-control-name='continue_as_member-not_you']"
    );

    public LoginPage login(String username, String password) {
        driver.get("https://www.linkedin.com/login");
        log.info("Navigated to LinkedIn login page");

        // Dismiss cookie consent if it appears — can block the form
        tryDismiss(cookieAcceptBy);

        // If LinkedIn shows "Continue as X" click Not You to get to the form
        tryDismiss(notYouLinkBy);

        // Increase wait to 25s — LinkedIn login form can be slow
        try {
            new WebDriverWait(driver, Duration.ofSeconds(25))
                    .until(ExpectedConditions.visibilityOf(usernameField));
        } catch (Exception e) {
            // Take a screenshot-friendly log of what page we're actually on
            log.warn("Username field not found — current URL: {}", driver.getCurrentUrl());
            log.warn("Page title: {}", driver.getTitle());
            throw e;
        }

        usernameField.clear();
        writeText(usernameField, username);
        writeText(passwordField, password);
        jsClick(submitButtonBy);
        log.info("Credentials submitted");

        wait.until(d -> !d.getCurrentUrl().contains("login"));
        log.info("Login confirmed — landed on: {}", driver.getCurrentUrl());

        return this;
    }

    @Override
    public boolean isAt() {
        return wait.until(d -> usernameField.isDisplayed());
    }
}