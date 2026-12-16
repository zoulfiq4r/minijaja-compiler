package fr.ufrst.mlinfo.gl.amohamm2.gui;

import fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeProgram;
import fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeInterpreter;
import fr.ufrst.mlinfo.gl.amohamm2.jajacode.MiniJajaExpressionCompiler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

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
    void streamsEachWriteAsTheProgramRuns() throws Exception {
        MiniJajaService service = new MiniJajaService();
        JajaCodeProgram program = service.compileProgram(
                "class Streaming { main { write(2); writeln(3); } }");
        List<String> chunks = new ArrayList<>();

        MiniJajaService.ProgramExecutionResult result =
                service.executeCompiledProgramWithSnapshot(program, chunks::add);

        assertEquals(List.of("2", "3" + System.lineSeparator()), chunks);
        assertEquals("23" + System.lineSeparator(), result.output());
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

    @Test
    void compilationDiagnosticsCarrySourceNameAndLineAndColumn() {
        MiniJajaException error = assertThrows(MiniJajaException.class,
                () -> new MiniJajaService().compileSources(List.of(new MiniJajaService.SourceUnit(
                        "broken.mjj", "class Broken {\n main {\n  write(missing);\n }\n}"))));

        assertEquals("broken.mjj", error.sourceName());
        assertEquals(3, error.line());
        assertTrue(error.column() > 0);
    }

    @Test
    void eachEntryClassReadsItsOwnFieldWhenBothTabsDeclareI() throws Exception {
        MiniJajaService service = new MiniJajaService();
        var first = new MiniJajaService.SourceUnit("Untitled-1.mjj",
                "class Untitled1 { int i = 1; main { writeln(i); } }");
        var second = new MiniJajaService.SourceUnit("Untitled-2.mjj",
                "class Untitled2 { int i = 2; main { writeln(i); } }");
        for (var sources : List.of(List.of(first, second), List.of(second, first))) {
            var program = service.compileSources(sources);
            assertEquals((sources.getFirst() == first ? "1" : "2") + System.lineSeparator(),
                    service.executeCompiledProgram(program));
            for (var definition : program.classes()) assertEquals(List.of("i"), definition.fields());
        }
    }

    @Test
    void duplicateFieldsWithinOneClassStillIdentifyTheCorrectFile() {
        var error = assertThrows(MiniJajaException.class, () -> new MiniJajaService().compileSources(List.of(
                new MiniJajaService.SourceUnit("A.mjj", "class A { int i = 1; main {} }"),
                new MiniJajaService.SourceUnit("B.mjj", "class B { int i = 2;\nint i = 3; main {} }"))));
        assertTrue(error.getMessage().contains("'i' is declared more than once"));
        assertEquals("B.mjj", error.sourceName());
        assertEquals(2, error.line());
    }

    @Test
    void compilesSeveralClassesAndResolvesMethodsAcrossThem() throws Exception {
        MiniJajaService service = new MiniJajaService();
        JajaCodeProgram program = service.compileSources(List.of(
                new MiniJajaService.SourceUnit("Entry.mjj",
                        "class Entry { main { write(doubleValue(6)); } }"),
                new MiniJajaService.SourceUnit("Helpers.mjj",
                        "class Helpers { int doubleValue(int value) { return value * 2; }; main { } }")));

        assertEquals("12", service.executeCompiledProgram(program));
        assertEquals(List.of("Entry", "Helpers"),
                program.classes().stream().map(JajaCodeProgram.ClassDefinition::name).toList());
        assertEquals(2, new JajaCodeInterpreter().startDebug(program).loadedClasses().size());
    }

    @Test
    void compileListSourcesIsSupported() throws Exception {
        MiniJajaService service = new MiniJajaService();
        JajaCodeProgram program = service.compile(List.of(
                "class Entry { main { write(value()); } }",
                "class Helpers { int value() { return 7; }; main { } }"));

        assertEquals("7", service.executeCompiledProgram(program));
    }

    @Test
    void interruptingARunningProgramStopsItsExecutionThread() throws Exception {
        MiniJajaService service = new MiniJajaService();
        JajaCodeProgram infiniteLoop = service.compileProgram(
                "class Infinite { main { while (true) { }; } }");
        CountDownLatch started = new CountDownLatch(1);
        AtomicReference<Throwable> outcome = new AtomicReference<>();
        Thread worker = new Thread(() -> {
            started.countDown();
            try {
                service.executeCompiledProgram(infiniteLoop);
            } catch (Throwable failure) {
                outcome.set(failure);
            }
        });

        worker.start();
        assertTrue(started.await(2, TimeUnit.SECONDS));
        worker.interrupt();
        worker.join(2_000);

        assertFalse(worker.isAlive(), "Interrupted execution must terminate promptly.");
        assertInstanceOf(CancellationException.class, outcome.get());
    }
}
