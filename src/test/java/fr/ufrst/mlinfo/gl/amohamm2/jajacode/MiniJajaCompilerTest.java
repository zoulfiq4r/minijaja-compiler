package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import fr.ufrst.mlinfo.gl.amohamm2.semantics.MiniJajaSemanticException;
import org.junit.jupiter.api.Test;

import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MiniJajaCompilerTest {

    @Test
    void compiledProgramMatchesAstInterpreterForArraysMethodsAndControlFlow() throws Exception {
        String source = """
                class Complete {
                  int values[3];
                  final int limit = 3;
                  int twice(int value) {
                    return value * 2;
                  };
                  void print(int value) {
                    writeln(value);
                  };
                  main {
                    int size = length(values);
                    values[0] = size;
                    values[0] += 1;
                    values[0]++;
                    if (values[0] > limit) {
                      print(twice(values[0]));
                    } else {
                      write("wrong");
                    };
                    while (values[0] > 0) {
                      values[0] += -1;
                    };
                  }
                }
                """;

        String interpreted = String.valueOf(new MiniJajaParser(new StringReader(source))
                .parseProgram().evaluate());
        JajaCodeProgram compiled = new MiniJajaCompiler().compile(source);
        String executed = String.valueOf(new JajaCodeInterpreter().execute(compiled));

        assertEquals(interpreted, executed);
        assertEquals("10" + System.lineSeparator(), executed);
    }

    @Test
    void compiledProgramMatchesAstInterpreterForScalarCallsAndElseBranch() throws Exception {
        String source = """
                class Branches {
                  int count = 1;
                  int add(int left, int right) {
                    return left + right;
                  };
                  main {
                    count = add(count, 1);
                    if (count > 5) {
                      write("bad");
                    } else {
                      write("ok");
                    };
                  }
                }
                """;

        String interpreted = String.valueOf(new MiniJajaParser(new StringReader(source))
                .parseProgram().evaluate());
        String executed = String.valueOf(new JajaCodeInterpreter().execute(
                new MiniJajaCompiler().compile(source)));

        assertEquals(interpreted, executed);
        assertEquals("ok", executed);
    }

    @Test
    void compiledProgramMatchesAstInterpreterForRecursiveMethods() throws Exception {
        String source = """
                class Recursion {
                  int sum(int number) {
                    if (number > 0) {
                      return number + sum(number - 1);
                    } else {
                      return 0;
                    };
                  };
                  main {
                    int result = sum(4);
                    writeln(result);
                  }
                }
                """;

        String interpreted = String.valueOf(new MiniJajaParser(new StringReader(source))
                .parseProgram().evaluate());
        String executed = String.valueOf(new JajaCodeInterpreter().execute(
                new MiniJajaCompiler().compile(source)));

        assertEquals(interpreted, executed);
        assertEquals("10" + System.lineSeparator(), executed);
    }

    @Test
    void rejectsForwardFieldReferencesThatTheInterpreterCannotExecute() {
        String source = """
                class Fields {
                  int first = second;
                  int second = 1;
                  main { }
                }
                """;

        assertThrows(MiniJajaSemanticException.class,
                () -> new MiniJajaCompiler().compile(source));
    }

    @Test
    void rejectsReadsBeforeInitializationIncludingSelfAssignment() {
        String readBeforeAssignment = """
                class Uninitialized {
                  main {
                    int value;
                    writeln(value);
                  }
                }
                """;
        String selfAssignment = """
                class SelfAssignment {
                  main {
                    int value;
                    value = value;
                  }
                }
                """;

        MiniJajaSemanticException readError = assertThrows(MiniJajaSemanticException.class,
                () -> new MiniJajaCompiler().compile(readBeforeAssignment));
        assertTrue(readError.getMessage().contains("'value'"));
        assertThrows(MiniJajaSemanticException.class,
                () -> new MiniJajaCompiler().compile(selfAssignment));
    }

    @Test
    void reportsTheVariableNameForReadsBeforeInitializationInEveryExpressionContext() {
        String[][] cases = {
                {"class ArithmeticRead { main { int value; int result = value + 1; } }", "value"},
                {"class ConditionRead { main { int value; if (value > 0) { } else { }; } }", "value"},
                {"class ReturnRead { int read() { int value; return value; }; main { } }", "value"},
                {"class ArgumentRead { int identity(int value) { return value; }; main { int value; identity(value); } }", "value"},
                {"class IndexRead { int values[2]; main { int index; write(values[index]); } }", "index"}
        };

        for (String[] testCase : cases) {
            String source = testCase[0];
            String identifier = testCase[1];
            MiniJajaSemanticException error = assertThrows(MiniJajaSemanticException.class,
                    () -> new MiniJajaCompiler().compile(source), source);
            assertTrue(error.getMessage().contains("'" + identifier + "'"),
                    () -> "The diagnostic should name the uninitialized variable: " + error.getMessage());
        }
    }

    @Test
    void acceptsAssignmentBeforeReadAndPrintsAssignedValue() throws Exception {
        String source = "class Assigned { main { int x; x = 4; write(x); } }";

        String output = String.valueOf(new JajaCodeInterpreter().execute(
                new MiniJajaCompiler().compile(source)));

        assertEquals("4", output);
    }

    @Test
    void rejectsReadsAfterAssignmentInOnlyOneIfElseBranch() {
        String source = """
                class OneElseBranch {
                  main {
                    int value;
                    if (true) { value = 1; } else { };
                    write(value);
                  }
                }
                """;

        assertThrows(MiniJajaSemanticException.class,
                () -> new MiniJajaCompiler().compile(source));
    }

    @Test
    void rejectsReadAfterAssignmentOnlyInsideWhileLoop() {
        String source = """
                class LoopInitialization {
                  main {
                    int value;
                    while (false) { value = 1; };
                    write(value);
                  }
                }
                """;

        MiniJajaSemanticException error = assertThrows(MiniJajaSemanticException.class,
                () -> new MiniJajaCompiler().compile(source));
        assertTrue(error.getMessage().contains("'value'"));
    }

    @Test
    void mergesInitializationFromTheOnlyIfElsePathThatContinues() throws Exception {
        String source = """
                class ReturningBranch {
                  int choose(boolean stop) {
                    int value;
                    if (stop) { return 7; } else { value = 4; };
                    return value;
                  };
                  main { int result = choose(false); write(result); }
                }
                """;

        String output = String.valueOf(new JajaCodeInterpreter().execute(
                new MiniJajaCompiler().compile(source)));

        assertEquals("4", output);
    }

    @Test
    void tracksInitializationAcrossAssignmentsParametersAndBranches() throws Exception {
        String source = """
                class Initialized {
                  int choose(int input) {
                    int result;
                    if (input > 0) {
                      result = input;
                    } else {
                      result = 0;
                    };
                    return result;
                  };
                  main {
                    int value;
                    value = choose(3);
                    writeln(value);
                  }
                }
                """;

        String executed = String.valueOf(new JajaCodeInterpreter().execute(
                new MiniJajaCompiler().compile(source)));

        assertEquals("3" + System.lineSeparator(), executed);
    }

    @Test
    void rejectsInitializationThatOnlyOccursInOneBranchOrDuringCompoundUpdate() {
        String oneBranch = """
                class OneBranch {
                  main {
                    int value;
                    if (true) {
                      value = 1;
                    };
                    writeln(value);
                  }
                }
                """;
        String compoundUpdate = """
                class CompoundUpdate {
                  main {
                    int value;
                    value += 1;
                  }
                }
                """;

        assertThrows(MiniJajaSemanticException.class,
                () -> new MiniJajaCompiler().compile(oneBranch));
        assertThrows(MiniJajaSemanticException.class,
                () -> new MiniJajaCompiler().compile(compoundUpdate));
    }

    @Test
    void rejectsReadsBeforeInitializationOfConstants() {
        String uninitializedRead = """
                class UninitializedConstant {
                  final int limit;
                  main { writeln(limit); }
                }
                """;
        String selfAssignment = """
                class ConstantSelfAssignment {
                  main {
                    final boolean ready;
                    ready = ready;
                  }
                }
                """;

        assertThrows(MiniJajaSemanticException.class,
                () -> new MiniJajaCompiler().compile(uninitializedRead));
        assertThrows(MiniJajaSemanticException.class,
                () -> new MiniJajaCompiler().compile(selfAssignment));
    }

    @Test
    void acceptsConstantsInitializedAtDeclarationOrOnFirstAssignment() throws Exception {
        String source = """
                class InitializedConstants {
                  final int start = 3;
                  main {
                    final boolean ready;
                    int result = start;
                    ready = true;
                    if (ready) {
                      result += 1;
                    };
                    writeln(result);
                  }
                }
                """;

        String output = String.valueOf(new JajaCodeInterpreter().execute(
                new MiniJajaCompiler().compile(source)));

        assertEquals("4" + System.lineSeparator(), output);
    }
}
