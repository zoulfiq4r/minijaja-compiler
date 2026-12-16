Feature: Arithmetic expressions

  Scenario: Multiplication has precedence over addition
    Given the source program:
      """
      class Arithmetic { main { write(2 + 3 * 4); } }
      """
    When I compile and execute it
    Then compilation succeeds
    And the output contains "14"

  Scenario: Parentheses change arithmetic precedence
    Given the source program:
      """
      class Arithmetic { main { write((2 + 3) * 4); } }
      """
    When I compile and execute it
    Then the output contains "20"

  Scenario: Unary minus is evaluated
    Given the source program:
      """
      class Arithmetic { main { write(-8 + 3); } }
      """
    When I compile and execute it
    Then the output contains "-5"

  Scenario: Integer division truncates toward zero
    Given the source program:
      """
      class Arithmetic { main { write(9 / 2); } }
      """
    When I compile and execute it
    Then the output contains "4"
