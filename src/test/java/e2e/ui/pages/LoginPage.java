package e2e.ui.pages;

import lombok.extern.slf4j.Slf4j;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.FindBy;
import org.openqa.selenium.support.How;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Scope("cucumber-glue")
public class LoginPage extends BasePage {

    @FindBy(how = How.ID, using = "username")
    private WebElement usernameField;

    @FindBy(how = How.ID, using = "password")
    private WebElement passwordField;

    private final By submitButtonBy = By.cssSelector("button[type='submit']");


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