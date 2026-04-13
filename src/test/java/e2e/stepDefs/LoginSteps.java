package e2e.stepDefs;

import e2e.ui.pages.HomePage;
import e2e.ui.pages.LoginPage;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.When;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

@Slf4j
public class LoginSteps {

    @Value("${browser:chrome}")
    private String browser;

    @Autowired
    private HomePage homePage;

    @Autowired
    private LoginPage loginPage;



    /**
     * Navigates to SauceDemo login page via HomePage.
     * HomePage.goToHomePage() opens the URL from application.url property.
     */
    @Given("I am on the linkedin login page")
    public void iAmOnTheLinkedinLoginPage() {
        homePage.goToHomePage();
        log.info("Navigated to linkedin login page — browser: {}", browser);
    }

    /**
     * Enters username and password into the login form.
     * Empty strings simulate empty field scenarios.
     */
    @When("I try to login with {string} and {string}")
    public void iTryToLoginWith(String username, String password) {
        loginPage.login(username, password);
        log.info("Login attempted — username: '{}'", username);
    }


}