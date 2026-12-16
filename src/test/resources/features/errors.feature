Feature: Invalid MiniJaja programs

  Scenario: An undeclared identifier is rejected
    Given the source program:
      """
      class Errors { main { write(missing); } }
      """
    When I compile it
    Then compilation reports an error containing "missing"

  Scenario: An assignment type mismatch is rejected
    Given the source program:
      """
      class Errors { main { int value = true; } }
      """
    When I compile it
    Then compilation reports an error containing "Type error"

  Scenario: An uninitialized variable read is rejected
    Given the source program:
      """
      class Errors { main { int value; write(value); } }
      """
    When I compile it
    Then compilation reports an error containing "not been initialized"

  Scenario: A method argument type mismatch is rejected
    Given the source program:
      """
      class Errors { int consume(int value) { return value; }; main { write(consume(true)); } }
      """
    When I compile it
    Then compilation reports an error containing "argument 1"

  Scenario: Division by zero is reported during execution
    Given the source program:
      """
      class Errors { main { write(1 / 0); } }
      """
    When I compile and execute it
    Then execution reports an error containing "Division by zero"
