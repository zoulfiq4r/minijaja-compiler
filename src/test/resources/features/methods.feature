Feature: Methods

  Scenario: A method receives an argument
    Given the source program:
      """
      class Methods { int plusOne(int value) { return value + 1; }; main { write(plusOne(4)); } }
      """
    When I compile and execute it
    Then the output contains "5"

  Scenario: A method returns a value
    Given the source program:
      """
      class Methods { int answer() { return 42; }; main { write(answer()); } }
      """
    When I compile and execute it
    Then the output contains "42"

  Scenario: Nested method calls return values
    Given the source program:
      """
      class Methods { int twice(int value) { return value * 2; }; int fourTimes(int value) { return twice(twice(value)); }; main { write(fourTimes(3)); } }
      """
    When I compile and execute it
    Then the output contains "12"

  Scenario: A method can update a class field
    Given the source program:
      """
      class Methods { int shared = 1; void update() { shared = 6; }; main { update(); write(shared); } }
      """
    When I compile and execute it
    Then the output contains "6"
