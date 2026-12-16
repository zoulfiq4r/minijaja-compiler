Feature: Multi-class MiniJaja projects

  Scenario: A class can call a method declared in another class
    When I compile and execute the project:
      """
      class Entry { main { write(doubleValue(6)); } }
      class Helpers { int doubleValue(int value) { return value * 2; }; main { } }
      """
    Then compilation succeeds
    And the output contains "12"

  Scenario: Each class definition is retained in generated JajaCode
    Given the source program:
      """
      class Entry { main { write(2); } }
      class Helpers { int identity(int value) { return value; }; main { } }
      """
    When I compile and execute it
    Then compilation succeeds
    And the output contains "2"
    And the compiled project contains class "Entry"
    And the compiled project contains class "Helpers"

  Scenario: Duplicate class names are rejected
    Given the source program:
      """
      class Entry { main { } }
      class Entry { main { } }
      """
    When I compile it
    Then compilation reports an error containing "declared more than once"
