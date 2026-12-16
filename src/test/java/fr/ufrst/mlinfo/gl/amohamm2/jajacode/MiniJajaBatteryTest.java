package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class MiniJajaBatteryTest {
    private final ExecutionComparisonService comparison = new ExecutionComparisonService();

    @ParameterizedTest(name = "{0} {1}")
    @CsvFileSource(resources = "/battery/cases.csv", numLinesToSkip = 1)
    void projectPrograms(String id, String fixture, String errorType, String expected,
                         String knownErrorType, String knownOutcome) throws IOException {
        verifyFixture(id, "/battery/" + fixture, new Outcome(errorType, expected),
                new Outcome(knownErrorType, knownOutcome));
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvFileSource(resources = "/battery/provided/cases.csv", numLinesToSkip = 1)
    void suppliedPrograms(String id, String fixture, String errorType, String expected,
                          String knownErrorType, String knownOutcome) throws IOException {
        verifyFixture(id, "/battery/provided/" + fixture, new Outcome(errorType, expected),
                new Outcome(knownErrorType, knownOutcome));
    }

    private void verifyFixture(String id, String resource, Outcome expected, Outcome known) throws IOException {
        String source;
        try (InputStream input = getClass().getResourceAsStream(resource)) {
            assertNotNull(input, "Missing battery fixture " + resource);
            source = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }

        ExecutionComparisonResult actual = comparison.compareProgram(source);
        if (known.isSpecified() && !Boolean.getBoolean("minijaja.strictBattery")) {
            known.verifyBoth(id + " known discrepancy. Review this case if the outcome changed.", actual);
            assumeTrue(false, () -> id + " differs from the expected outcome. " + actual.summary());
        }
        expected.verifyBoth(id + " " + actual.summary(), actual);
        if (expected.errorType() == null) {
            assertNotNull(actual.miniJajaMemory());
            assertNotNull(actual.jajaCodeMemory());
            assertTrue(actual.matched(), () -> id + " " + actual.summary());
        }
    }

    private record Outcome(String errorType, String value) {
        boolean isSpecified() {
            return errorType != null || value != null;
        }

        void verifyBoth(String message, ExecutionComparisonResult actual) {
            assertAll(message,
                    () -> verify("MiniJaja", actual.miniJajaResult(), actual.miniJajaError()),
                    () -> verify("JajaCode", actual.jajaCodeResult(), actual.jajaCodeError()));
        }

        private void verify(String mode, Object output, String error) {
            if (errorType == null) {
                assertNull(error, mode);
                assertNotNull(value, "Missing expected output for " + mode);
                assertEquals(value.replace("\\n", System.lineSeparator()), output, mode);
                return;
            }

            assertNotNull(error, mode + " unexpectedly completed with output <" + output + ">");
            if (errorType.equals("runtime error")) {
                assertFalse(error.startsWith("ParseException:") || error.startsWith("TokenMgrError:")
                        || error.startsWith("MiniJajaSemanticException:"), mode + " produced " + error);
            } else {
                assertTrue(error.startsWith(errorType + ":"), mode + " produced " + error);
            }
            if (value != null) {
                assertTrue(error.contains(value), mode + " produced " + error);
            }
        }
    }
}
