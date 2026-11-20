package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Reusable JUnit test helper (AVM26G3-86) that verifies result parity between
 * direct MiniJaja interpretation and compiled JajaCode VM execution.
 */
public final class ResultComparisonHelper {

    private final ExecutionComparisonService comparisonService;

    public ResultComparisonHelper() {
        this(new ExecutionComparisonService());
    }

    public ResultComparisonHelper(ExecutionComparisonService comparisonService) {
        this.comparisonService = Objects.requireNonNull(comparisonService);
    }

    /** Asserts that a full MiniJaja program succeeds and yields identical output on both runtimes. */
    public ExecutionComparisonResult assertProgramParity(String source) {
        ExecutionComparisonResult result = comparisonService.compareProgram(source);
        assertTrue(result.miniJajaSucceeded(),
                () -> "Expected MiniJaja program execution to succeed, but failed: " + result.miniJajaError());
        assertTrue(result.jajaCodeSucceeded(),
                () -> "Expected JajaCode program execution to succeed, but failed: " + result.jajaCodeError()
                        + System.lineSeparator() + result.formattedReport());
        assertTrue(result.matched(), result::formattedReport);
        return result;
    }

    /** Asserts program parity and verifies the exact expected stdout output on both runtimes. */
    public ExecutionComparisonResult assertProgramParity(String source, String expectedOutput) {
        ExecutionComparisonResult result = assertProgramParity(source);
        assertEquals(expectedOutput, result.miniJajaResult(), "Unexpected MiniJaja output");
        assertEquals(expectedOutput, result.jajaCodeResult(), "Unexpected JajaCode output");
        return result;
    }

    /** Loads a .mjj file from disk and asserts program parity between MiniJaja and JajaCode. */
    public ExecutionComparisonResult assertProgramFileParity(Path mjjFile) throws IOException {
        return assertProgramParity(Files.readString(mjjFile));
    }

    /** Loads a .mjj file from disk and asserts program parity against expected stdout output. */
    public ExecutionComparisonResult assertProgramFileParity(Path mjjFile, String expectedOutput) throws IOException {
        return assertProgramParity(Files.readString(mjjFile), expectedOutput);
    }

    /** Asserts that a standalone MiniJaja expression succeeds and yields the same value on both runtimes. */
    public ExecutionComparisonResult assertExpressionParity(String expression) {
        ExecutionComparisonResult result = comparisonService.compareExpression(expression);
        assertTrue(result.miniJajaSucceeded(),
                () -> "Expected MiniJaja to succeed for <" + expression + "> but failed: " + result.miniJajaError());
        assertTrue(result.jajaCodeSucceeded(),
                () -> "Expected JajaCode to succeed for <" + expression + "> but failed: " + result.jajaCodeError()
                        + System.lineSeparator() + result.formattedReport());
        assertTrue(result.matched(), result::formattedReport);
        return result;
    }

public ExecutionComparisonResult assertExpressionParity(String expression, Object expectedValue) {
        ExecutionComparisonResult result = assertExpressionParity(expression);
        assertEquals(expectedValue, result.miniJajaResult(),
                () -> "Unexpected MiniJaja result for <" + expression + ">");
        assertEquals(expectedValue, result.jajaCodeResult(),
                () -> "Unexpected JajaCode result for <" + expression + ">");
        return result;
    }

    /** Asserts parity across a batch of programs, reporting all mismatches together if any fail. */
    public void assertAllProgramsMatch(List<String> sources) {
        List<ExecutionComparisonResult> failures = sources.stream()
                .map(comparisonService::compareProgram)
                .filter(res -> !res.matched() || !res.miniJajaSucceeded() || !res.jajaCodeSucceeded())
                .toList();

        if (!failures.isEmpty()) {
            StringBuilder report = new StringBuilder("Found " + failures.size() + " program parity failure(s):")
                    .append(System.lineSeparator());
            for (ExecutionComparisonResult failure : failures) {
                report.append(failure.formattedReport()).append(System.lineSeparator());
            }
            fail(report.toString());
        }
    }
/** Asserts parity across a batch of expressions, reporting all mismatches together if any fail. */
    public void assertAllExpressionsMatch(List<String> expressions) {
        List<ExecutionComparisonResult> failures = expressions.stream()
                .map(comparisonService::compareExpression)
                .filter(res -> !res.matched() || !res.miniJajaSucceeded() || !res.jajaCodeSucceeded())
                .toList();

        if (!failures.isEmpty()) {
            StringBuilder report = new StringBuilder("Found " + failures.size() + " expression parity failure(s):")
                    .append(System.lineSeparator());
            for (ExecutionComparisonResult failure : failures) {
                report.append(failure.formattedReport()).append(System.lineSeparator());
            }
            fail(report.toString());
        }
    }
    /** Asserts that both MiniJaja and JajaCode reject an invalid program (parse, semantic, or runtime error). */
    public ExecutionComparisonResult assertBothProgramsFail(String source) {
        ExecutionComparisonResult result = comparisonService.compareProgram(source);
        assertFalse(result.miniJajaSucceeded(),
                () -> "Expected MiniJaja to fail, but it succeeded with: " + result.miniJajaResult());
        assertFalse(result.jajaCodeSucceeded(),
                () -> "Expected JajaCode to fail, but it succeeded with: " + result.jajaCodeResult());
        return result;
    }

    /** Asserts that both MiniJaja and JajaCode reject an invalid expression. */
    public ExecutionComparisonResult assertBothExpressionsFail(String expression) {
        ExecutionComparisonResult result = comparisonService.compareExpression(expression);
        assertFalse(result.miniJajaSucceeded(),
                () -> "Expected MiniJaja to fail for <" + expression + "> but returned: " + result.miniJajaResult());
        assertFalse(result.jajaCodeSucceeded(),
                () -> "Expected JajaCode to fail for <" + expression + "> but returned: " + result.jajaCodeResult());
        return result;
    }
}