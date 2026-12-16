Feature: Variables and constants

  Scenario: An initialized variable can be read
    Given the source program:
      """
      class Variables { main { int value = 7; write(value); } }
      """
    When I compile and execute it
    Then the output contains "7"

  Scenario: An assigned variable can be read
    Given the source program:
      """
      class Variables { main { int value; value = 9; write(value); } }
      """
    When I compile and execute it
    Then the output contains "9"

  Scenario: A boolean variable stores a condition
    Given the source program:
      """
      class Variables { main { boolean ready = 3 > 2; write(ready); } }
      """
    When I compile and execute it
    Then the output contains "true"

  Scenario: A constant initializer is preserved
    Given the source program:
      """
      class Variables { main { final int limit = 5; write(limit); } }
      """
    When I compile and execute it
    Then the output contains "5"
