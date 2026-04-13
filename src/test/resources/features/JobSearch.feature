@UI
Feature: LinkedIn Job Search and Data Collection
  Login to LinkedIn, search for multiple roles across work types
  and collect deduplicated job details for resume generation.

  @JobSearch
  Scenario: Collect jobs for all target roles
    Given I login to LinkedIn
    When I search and collect jobs filtered by "Past 24 hours"
#    When I search and collect jobs filtered by "Past week"
    Then the jobs are saved to the output file