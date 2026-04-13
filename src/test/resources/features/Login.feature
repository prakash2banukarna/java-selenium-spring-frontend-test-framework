@UI
Feature: LinkedIn
  Validate login behaviour on SauceDemo using Selenium Page Object Model

  Background:
    Given I am on the linkedin login page

  @SuccessfulLogin
  Scenario Outline: Successful login with valid credentials
    When I try to login with "<username>" and "<password>"
#    Then I should be redirected to the inventory page
#    And the inventory page title should be "Products"

    Examples:
      | username      | password     |
      | standard_user | secret_sauce |