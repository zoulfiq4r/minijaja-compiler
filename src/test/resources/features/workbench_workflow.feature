Feature: MiniJaja workbench document workflows

  Scenario: Compile a program and run it in the console
    Given document "answers" contains:
      """
      class Answers { main { int answer = 6 * 7; write(answer); } }
      """
    When I compile document "answers"
    Then the last action for "answers" succeeds in "CONSOLE"
    When I run document "answers"
    Then the last action for "answers" succeeds in "CONSOLE"
    And its output contains "42"

  Scenario: Running before compilation is reported in Problems
    Given document "new" contains:
      """
      class NewProgram { main { write(1); } }
      """
    When I run document "new"
    Then the last action for "new" fails in "PROBLEMS"
    And its output contains "Compile this document"

  Scenario: Editing source or failing compilation invalidates the compiled program
    Given document "edited" contains:
      """
      class Editable { main { int value = 1; write(value); } }
      """
    When I compile document "edited"
    Then the last action for "edited" succeeds in "CONSOLE"
    When I change document "edited" to:
      """
      class Editable { main { int value = 2; write(value); } }
      """
    And I run document "edited"
    Then the last action for "edited" fails in "PROBLEMS"
    When I compile document "edited"
    Then the last action for "edited" succeeds in "CONSOLE"
    When I change document "edited" to:
      """
      class Broken { main { write(1 +); } }
      """
    And I compile document "edited"
    Then the last action for "edited" fails in "PROBLEMS"
    And its output contains "Syntax error:"
    When I change document "edited" to:
      """
      class Editable { main { int value = 2; write(value); } }
      """
    And I run document "edited"
    Then the last action for "edited" fails in "PROBLEMS"

  Scenario: Expressions and full programs use distinct actions and route errors to Problems
    Given document "expression" contains:
      """
      2 + 3 * 4
      """
    When I evaluate document "expression"
    Then the last action for "expression" succeeds in "CONSOLE"
    And its output contains "Result: 14"
    When I change document "expression" to:
      """
      class NotAnExpression { main { write(14); } }
      """
    And I evaluate document "expression"
    Then the last action for "expression" fails in "PROBLEMS"
    And its output contains "not a full MiniJaja program"
    When I change document "expression" to:
      """
      1 / 0
      """
    And I evaluate document "expression"
    Then the last action for "expression" fails in "PROBLEMS"
    And its output contains "Division by zero"

  Scenario: Compiled programs remain isolated between documents
    Given document "first" contains:
      """
      class First { main { int value = 1; write(value); } }
      """
    And document "second" contains:
      """
      class Second { main { int value = 2; write(value); } }
      """
    When I compile document "first"
    Then the last action for "first" succeeds in "CONSOLE"
    When I compile document "second"
    Then the last action for "second" succeeds in "CONSOLE"
    When I run document "first"
    Then the last action for "first" succeeds in "CONSOLE"
    And its output contains "1"
    When I run document "second"
    Then the last action for "second" succeeds in "CONSOLE"
    And its output contains "2"

  Scenario: Inspect generated instructions after compiling a document
    Given document "inspect" contains:
      """
      class Inspect { main { write("ready"); } }
      """
    When I inspect generated JajaCode for document "inspect"
    Then the last action for "inspect" fails in "PROBLEMS"
    And its output contains "Compile this document"
    When I compile document "inspect"
    And I inspect generated JajaCode for document "inspect"
    Then the last action for "inspect" succeeds in "CONSOLE"
    And its output contains "Generated JajaCode:"
    And its output contains "push(ready)"

  Scenario: A runtime failure in a valid program is routed to Problems
    Given document "runtime" contains:
      """
      class RuntimeFailure { main { int answer = 42 / 0; write(answer); } }
      """
    When I compile document "runtime"
    Then the last action for "runtime" succeeds in "CONSOLE"
    When I run document "runtime"
    Then the last action for "runtime" fails in "PROBLEMS"
    And its output contains "Division by zero"
