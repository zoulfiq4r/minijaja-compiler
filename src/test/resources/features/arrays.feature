Feature: Arrays

  Scenario: An array initializer provides values
    Given the source program:
      """
      class Arrays { main { int values[3] = [4,5,6]; write(values[1]); } }
      """
    When I compile and execute it
    Then the output contains "5"

  Scenario: Array length is available
    Given the source program:
      """
      class Arrays { main { int values[4]; write(length(values)); } }
      """
    When I compile and execute it
    Then the output contains "4"

  Scenario: Assigning an array identifier aliases its storage
    Given the source program:
      """
      class Arrays { main { int first[2]; int second[2]; second[0] = 8; first = second; write(first[0]); } }
      """
    When I compile and execute it
    Then the output contains "8"

  Scenario: An array element can be updated
    Given the source program:
      """
      class Arrays { main { int values[2]; values[0] = 3; values[0] += 4; write(values[0]); } }
      """
    When I compile and execute it
    Then the output contains "7"
