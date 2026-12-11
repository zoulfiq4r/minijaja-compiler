package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opentest4j.AssertionFailedError;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ResultComparisonHelperTest {

    private final ResultComparisonHelper helper = new ResultComparisonHelper();

    @Test
    void verifiesFullProgramParityWithExpectedOutput() {
        String source = """
                class ParitySmoke {
                  int compute(int x, int y) {
                    return (x + y) * 2;
                  };
                  main {
                    int value = compute(3, 4);
                    writeln(value);
                  }
                }
                """;

        ExecutionComparisonResult result = helper.assertProgramParity(
                source, "14" + System.lineSeparator());

        assertEquals(JajaCodeProgram.Kind.PROGRAM, result.kind());
        assertTrue(result.matched());
        assertNotNull(result.generatedProgram());
        assertTrue(result.formattedReport().startsWith("[MATCH]"));
    }

    @Test
    void verifiesProgramFileParityFromDisk(@TempDir Path tempDir) throws Exception {
        Path mjjFile = tempDir.resolve("sample.mjj");
        Files.writeString(mjjFile, """
                class FileParity {
                  main {
                    int n = 5;
                    int acc = 1;
                    while (n > 1) {
                      acc = acc * n;
                      n += -1;
                    };
                    write(acc);
                  }
                }
                """);

        ExecutionComparisonResult result = helper.assertProgramFileParity(mjjFile, "120");
        assertTrue(result.matched());
    }

    @Test
    void verifiesExpressionParityAndBatchProgramParity() {
        helper.assertExpressionParity("(10 + 5) * 2 - 4 / 2", 28);
        helper.assertExpressionParity("9 > 3 && !(2 > 5)", true);

        helper.assertAllProgramsMatch(List.of(
                """
                class EmptyMain {
                  main { }
                }
                """,
                """
                class Echo {
                  main {
                    write("ok");
                  }
                }
                """
        ));
    }

    @Test
    void verifiesBothRuntimesFailTogetherOnSemanticAndRuntimeErrors() {
        String uninitializedRead = """
                class Uninitialized {
                  main {
                    int x;
                    writeln(x);
                  }
                }
                """;
        String divisionByZero = """
                class DivZero {
                  main {
                    int x = 10 / 0;
                    writeln(x);
                  }
                }
                """;

        ExecutionComparisonResult semanticFailure = helper.assertBothProgramsFail(uninitializedRead);
        assertTrue(semanticFailure.matched());
        assertTrue(semanticFailure.miniJajaError().contains("MiniJajaSemanticException"));
        assertTrue(semanticFailure.jajaCodeError().contains("MiniJajaSemanticException"));

        ExecutionComparisonResult runtimeFailure = helper.assertBothProgramsFail(divisionByZero);
        assertTrue(runtimeFailure.matched());
        assertTrue(runtimeFailure.miniJajaError().contains("ArithmeticException"));
        assertTrue(runtimeFailure.jajaCodeError().contains("ArithmeticException"));

        helper.assertBothExpressionsFail("10 / (3 - 3)");
    }

    @Test
    void detectsAndFormatsSimulatedMismatches() {
        JajaCodeProgram wrongProgram = new JajaCodeProgram(List.of(
                JajaCodeInstruction.push("999"),
                JajaCodeInstruction.of(JajaCodeInstruction.Opcode.WRITELN),
                JajaCodeInstruction.of(JajaCodeInstruction.Opcode.JCSTOP)
        ), JajaCodeProgram.Kind.PROGRAM);

        ExecutionComparisonResult mismatch = new ExecutionComparisonResult(
                "class M { main { writeln(4); } }",
                JajaCodeProgram.Kind.PROGRAM,
                false,
                "4" + System.lineSeparator(),
                null,
                wrongProgram,
                "999" + System.lineSeparator(),
                null,
                "Result mismatch — MiniJaja produced <4> but JajaCode produced <999>"
        );

        assertFalse(mismatch.matched());
        assertTrue(mismatch.formattedReport().contains("[MISMATCH]"));
        assertTrue(mismatch.formattedReport().contains("999"));
        assertThrows(IllegalArgumentException.class, () -> helper.assertProgramParity("   "));
        assertThrows(AssertionFailedError.class, () -> helper.assertAllProgramsMatch(List.of(
                "class Fail { main { writeln(1 / 0); } }"
        )));
    }

    @Test
    void parityAssertionFailsClearlyWhenTheVmProducesDifferentOutput() {
        ResultComparisonHelper mismatchHelper = new ResultComparisonHelper(
                new ExecutionComparisonService(
                        source -> new MiniJajaCompiler().compile(source),
                        expression -> new MiniJajaCompiler().compileExpression(expression),
                        program -> "wrong"));

        AssertionFailedError error = assertThrows(AssertionFailedError.class,
                () -> mismatchHelper.assertProgramParity(
                        "class Mismatch { main { int value = 4; write(value); } }"));

        assertTrue(error.getMessage().contains("[MISMATCH]"));
        assertTrue(error.getMessage().contains("MiniJaja produced <4> but JajaCode produced <wrong>"));
    }
}
