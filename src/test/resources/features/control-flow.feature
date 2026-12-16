Feature: Control flow

  Scenario: The true branch is executed
    Given the source program:
      """
      class Branch { main { if (true) { write(1); } else { write(2); }; } }
      """
    When I compile and execute it
    Then the output contains "1"

  Scenario: A while loop repeats until its condition becomes false
    Given the source program:
      """
      class Loop { main { int index = 0; while (3 > index) { write(index); index++; }; } }
      """
    When I compile and execute it
    Then the output contains "012"

  Scenario: The else branch is executed
    Given the source program:
      """
      class Branch { main { if (false) { write(1); } else { write(2); }; } }
      """
    When I compile and execute it
    Then the output contains "2"

  Scenario: Boolean logic selects the expected branch
    Given the source program:
      """
      class Branch { main { if ((true && !false) || false) { write(3); } else { write(4); }; } }
      """
    When I compile and execute it
    Then the output contains "3"
