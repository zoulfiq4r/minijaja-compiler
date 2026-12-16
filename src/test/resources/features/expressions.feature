Feature: Logical and comparison expressions

  Scenario: Equality compares integer values
    When I evaluate expression "4 + 2 == 6"
    Then the output contains "Result: true"

  Scenario: Greater than compares integer values
    When I evaluate expression "7 > 3"
    Then the output contains "Result: true"

  Scenario: Logical conjunction combines booleans
    When I evaluate expression "true && false"
    Then the output contains "Result: false"

  Scenario: Logical negation changes a boolean
    When I evaluate expression "!false"
    Then the output contains "Result: true"
