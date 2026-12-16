package fr.ufrst.mlinfo.gl.amohamm2.gui;

import fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeProgram;
import fr.ufrst.mlinfo.gl.amohamm2.jajacode.MiniJajaExpressionCompiler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

public class MiniJajaServiceTest {

    @Test
    void compilesAProgramAfterLeadingLineAndBlockComments() throws Exception {
        MiniJajaService service = new MiniJajaService();
        var program = service.compileProgram("""

                // Source header
                /* Explanation */
                class Example { main { write("ready"); } }
                """);
        assertEquals("ready", service.executeCompiledProgram(program));
    }

    @Test
    void separatesBlankInputMalformedProgramsAndMalformedExpressions() {
        MiniJajaService service = new MiniJajaService();
        assertTrue(assertThrows(MiniJajaException.class, () -> service.compileProgram(null))
                .getMessage().contains("no program"));
        assertTrue(assertThrows(MiniJajaException.class, () -> service.evaluateExpression(null))
                .getMessage().contains("Enter an arithmetic"));
        assertTrue(assertThrows(MiniJajaException.class, () -> service.compileProgram("class"))
                .getMessage().startsWith("Syntax error:"));
        assertTrue(assertThrows(MiniJajaException.class, () -> service.evaluateExpression("classroom"))
                .getMessage().startsWith("JajaCode execution failed:"));
        assertTrue(assertThrows(MiniJajaException.class, () -> service.evaluateExpression("1 /* open"))
                .getMessage().startsWith("Expression syntax error:"));
        assertTrue(assertThrows(MiniJajaException.class, () -> service.evaluateExpression("// only a comment"))
                .getMessage().startsWith("Expression syntax error:"));
    }

    @Test
    void requiresACompiledProgramForInspectionAndExecution() throws Exception {
        MiniJajaService service = new MiniJajaService();
        var expression = new MiniJajaExpressionCompiler().compile("1 + 2");
        assertTrue(assertThrows(MiniJajaException.class, () -> service.inspectJajaCode(null))
                .getMessage().contains("before you inspect"));
        assertTrue(assertThrows(MiniJajaException.class, () -> service.inspectJajaCode(expression))
                .getMessage().contains("can be inspected"));
        assertTrue(assertThrows(MiniJajaException.class, () -> service.executeCompiledProgram(expression))
                .getMessage().contains("can be run"));
    }

    @Test
    void rejectsMissingSaveArgumentsWithoutTruncatingTheFile(@TempDir Path directory) throws Exception {
        MiniJajaService service = new MiniJajaService();
        Path file = Files.writeString(directory.resolve("saved.mjj"), "saved source");
        assertEquals("No file was selected.",
                assertThrows(MiniJajaException.class, () -> service.save(null, "new source")).getMessage());
        assertEquals("There is no source to save.",
                assertThrows(MiniJajaException.class, () -> service.save(file, null)).getMessage());
        assertEquals("saved source", Files.readString(file));
    }

    @Test
    void reportsMissingSourceFiles(@TempDir Path directory) {
        MiniJajaException error = assertThrows(MiniJajaException.class,
                () -> new MiniJajaService().load(directory.resolve("missing.mjj")));
        assertTrue(error.getMessage().contains("Could not load the file"));
        assertTrue(error.getMessage().contains("missing.mjj"));
    }

    @Test
    void reportsEmptyInputWithActionSpecificMessages() {
        MiniJajaService service = new MiniJajaService();
        assertEquals("There is no program to compile.",
                assertThrows(MiniJajaException.class, () -> service.compileProgram(" ")).getMessage());
        assertEquals("Enter an arithmetic or logical expression first.",
                assertThrows(MiniJajaException.class, () -> service.evaluateExpression(" ")).getMessage());
    }

    @Test
    void loadShowsFileContent(@TempDir Path dir) throws Exception {
        Path f = dir.resolve("prog.mjj");
        Files.writeString(f, "5 + 2");
        assertEquals("5 + 2", new MiniJajaService().load(f));
    }

    @Test
    void saveWritesFileContent(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("prog.mjj");
        new MiniJajaService().save(file, "class Test { main { } }");
        assertEquals("class Test { main { } }", Files.readString(file));
    }

    @Test
    void saveThenLoadRoundTripsProgram(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("round-trip.mjj");
        String program = "class RoundTrip { main { int answer = 42; writeln(answer); } }";
        MiniJajaService service = new MiniJajaService();

        service.save(file, program);

        assertEquals(program, service.load(file));
    }

    @Test
    void saveReportsAWriteFailure(@TempDir Path dir) {
        MiniJajaService service = new MiniJajaService();
        Path fileWithMissingParent = dir.resolve("missing-save-directory").resolve("program.mjj");

        MiniJajaException error = assertThrows(MiniJajaException.class,
                () -> service.save(fileWithMissingParent, "class Test { main { } }"));

        assertTrue(error.getMessage().contains("Could not save the file"));
    }

    @Test
    void compileThenExecuteShowsResult() throws Exception {
        MiniJajaService service = new MiniJajaService();

        JajaCodeProgram program = service.compileProgram(
                "class Test { main { int result = 5 + 2; write(result); } }");

        assertEquals(JajaCodeProgram.Kind.PROGRAM, program.kind());
        assertEquals("7", service.executeCompiledProgram(program));
        assertTrue(service.inspectJajaCode(program).contains("Generated JajaCode:"));
    }

    @Test
    void invalidSyntaxGivesError() {
        assertThrows(
            MiniJajaException.class,
            () -> new MiniJajaService().compileProgram("class Test { main { write(5 +); } }")
        );
    }

    @Test
    void compileRejectsUndeclaredVariables() {
        MiniJajaException error = assertThrows(
            MiniJajaException.class,
            () -> new MiniJajaService().compileProgram("class Test { main { write(missing); } }")
        );

        assertTrue(error.getMessage().startsWith("Semantic error:"));
        assertTrue(error.getMessage().contains("missing"));
    }

    @Test
    void compileRejectsTypeMismatches() {
        MiniJajaException error = assertThrows(
            MiniJajaException.class,
            () -> new MiniJajaService().compileProgram("class Test { main { int value = true; } }")
        );

        assertTrue(error.getMessage().startsWith("Semantic error:"));
    }

    @Test
    void compileRejectsInvalidMethodCallsAndMissingReturns() {
        MiniJajaException badArgument = assertThrows(
            MiniJajaException.class,
            () -> new MiniJajaService().compileProgram(
                "class Test { int identity(int value) { return value; }; main { identity(true); } }")
        );
        MiniJajaException missingReturn = assertThrows(
            MiniJajaException.class,
            () -> new MiniJajaService().compileProgram(
                "class Test { int value() { int local = 1; }; main { } }")
        );

        assertTrue(badArgument.getMessage().contains("Semantic error:"));
        assertTrue(missingReturn.getMessage().contains("must return a value"));
    }

    @Test
    void compileRejectsWritingAWholeArrayButAllowsAnElement() throws Exception {
        MiniJajaException error = assertThrows(
            MiniJajaException.class,
            () -> new MiniJajaService().compileProgram("class Test { int values[2]; main { write(values); } }")
        );
        assertTrue(error.getMessage().contains("must be indexed"));

        MiniJajaService service = new MiniJajaService();
        JajaCodeProgram program = service.compileProgram(
                "class Test { int values[1]; main { values[0] = 9; write(values[0]); } }");
        assertEquals("9", service.executeCompiledProgram(program));
    }

    @Test
    void runsArithmeticExpressionThroughJajaCodeAndShowsInstructions() throws Exception {
        String result = new MiniJajaService().evaluateExpression("2 + 3 * 4");

        assertTrue(result.contains("4 mul;"));
        assertTrue(result.contains("5 add;"));
        assertTrue(result.endsWith("Result: 14"));
    }

    @Test
    void reportsJajaCodeExpressionErrors() {
        MiniJajaException error = assertThrows(
                MiniJajaException.class,
                () -> new MiniJajaService().evaluateExpression("1 / 0")
        );

        assertTrue(error.getMessage().contains("Division by zero"));
    }

    @Test
    void reportsWhenAFullProgramIsPassedToExpressionEvaluation() {
        MiniJajaException error = assertThrows(
                MiniJajaException.class,
                () -> new MiniJajaService().evaluateExpression(
                        "class Test { main { write(1); } }")
        );

        assertTrue(error.getMessage().contains("not a full MiniJaja program"));
        assertTrue(error.getMessage().contains("Use Compile"));
    }

    @Test
    void reportsWhenAnExpressionIsPassedToFullProgramCompilation() {
        MiniJajaException error = assertThrows(
                MiniJajaException.class,
                () -> new MiniJajaService().compileProgram("2 + 3")
        );

        assertTrue(error.getMessage().contains("class-wrapped MiniJaja program"));
        assertTrue(error.getMessage().contains("Evaluate Expression"));
    }
}
