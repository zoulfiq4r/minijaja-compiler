package fr.ufrst.mlinfo.gl.amohamm2.gui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MiniJajaDocumentWorkflowTest {

    @Test
    void loadsCompilesAndExecutesAFileToConsole(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("workflow.mjj");
        Files.writeString(file, "class Workflow { main { int answer = 6 * 7; write(answer); } }");
        MiniJajaService service = new MiniJajaService();
        MiniJajaDocumentWorkflow workflow = new MiniJajaDocumentWorkflow(service);

        String source = service.load(file);
        MiniJajaDocumentWorkflow.ActionResult compile = workflow.compile(source);
        MiniJajaDocumentWorkflow.ActionResult execute = workflow.executeCompiledProgram(source);

        assertTrue(compile.successful());
        assertEquals(MiniJajaDocumentWorkflow.OutputArea.CONSOLE, compile.outputArea());
        assertTrue(execute.successful());
        assertEquals(MiniJajaDocumentWorkflow.OutputArea.CONSOLE, execute.outputArea());
        assertEquals("42", execute.text());
    }

    @Test
    void rejectsExecuteBeforeCompileAndAfterEditingTheSource() {
        MiniJajaDocumentWorkflow workflow = new MiniJajaDocumentWorkflow(new MiniJajaService());
        String source = "class State { main { int value = 1; write(value); } }";

        MiniJajaDocumentWorkflow.ActionResult beforeCompile = workflow.executeCompiledProgram(source);
        assertFalse(beforeCompile.successful());
        assertEquals(MiniJajaDocumentWorkflow.OutputArea.PROBLEMS, beforeCompile.outputArea());
        assertTrue(beforeCompile.text().contains("Compile this document"));

        MiniJajaDocumentWorkflow.ActionResult compile = workflow.compile(source);
        assertTrue(compile.successful(), compile.text());
        MiniJajaDocumentWorkflow.ActionResult afterEdit =
                workflow.executeCompiledProgram(source.replace("value = 1", "value = 2"));
        assertFalse(afterEdit.successful());
        assertEquals(MiniJajaDocumentWorkflow.OutputArea.PROBLEMS, afterEdit.outputArea());
        assertTrue(afterEdit.text().contains("Compile this document"));
    }

    @Test
    void failedCompileInvalidatesThePreviousProgram() {
        MiniJajaDocumentWorkflow workflow = new MiniJajaDocumentWorkflow(new MiniJajaService());
        String valid = "class Valid { main { int value = 1; write(value); } }";

        MiniJajaDocumentWorkflow.ActionResult validCompile = workflow.compile(valid);
        assertTrue(validCompile.successful(), validCompile.text());
        MiniJajaDocumentWorkflow.ActionResult failure = workflow.compile("class Broken { main { write(1 +); } }");
        MiniJajaDocumentWorkflow.ActionResult executeOldSource = workflow.executeCompiledProgram(valid);

        assertFalse(failure.successful());
        assertEquals(MiniJajaDocumentWorkflow.OutputArea.PROBLEMS, failure.outputArea());
        assertTrue(failure.text().contains("Syntax error:"));
        assertFalse(executeOldSource.successful());
        assertTrue(executeOldSource.text().contains("Compile this document"));

        assertTrue(workflow.compile(valid).successful());
        MiniJajaDocumentWorkflow.ActionResult semanticFailure = workflow.compile(
                "class SemanticBroken { main { int missingValue; write(missingValue); } }");
        MiniJajaDocumentWorkflow.ActionResult executeAfterSemanticFailure =
                workflow.executeCompiledProgram(valid);
        assertFalse(semanticFailure.successful());
        assertTrue(semanticFailure.text().contains("Semantic error:"));
        assertFalse(executeAfterSemanticFailure.successful());
        assertTrue(executeAfterSemanticFailure.text().contains("Compile this document"));
    }

    @Test
    void routesExpressionEvaluationOutputAndErrorsToTheExpectedPanels() {
        MiniJajaDocumentWorkflow workflow = new MiniJajaDocumentWorkflow(new MiniJajaService());

        MiniJajaDocumentWorkflow.ActionResult success = workflow.evaluateExpression("2 + 3 * 4");
        assertTrue(success.successful());
        assertEquals(MiniJajaDocumentWorkflow.OutputArea.CONSOLE, success.outputArea());
        assertTrue(success.text().contains("Generated JajaCode:"));
        assertTrue(success.text().contains("Result: 14"));

        MiniJajaDocumentWorkflow.ActionResult failure = workflow.evaluateExpression("1 / 0");
        assertFalse(failure.successful());
        assertEquals(MiniJajaDocumentWorkflow.OutputArea.PROBLEMS, failure.outputArea());
        assertTrue(failure.text().contains("Division by zero"));
    }

    @Test
    void inspectsAndRunsTheArtifactRetainedByTheDocument() {
        MiniJajaDocumentWorkflow workflow = new MiniJajaDocumentWorkflow(new MiniJajaService());
        String source = "class Artifact { main { int answer = 40 + 2; write(answer); } }";

        assertTrue(workflow.compile(source).successful());
        MiniJajaDocumentWorkflow.ActionResult code = workflow.showJajaCode(source);
        MiniJajaDocumentWorkflow.ActionResult execution = workflow.executeCompiledProgram(source);

        assertTrue(code.successful());
        assertEquals(MiniJajaDocumentWorkflow.OutputArea.CONSOLE, code.outputArea());
        assertTrue(code.text().contains("Generated JajaCode:"));
        assertTrue(execution.successful());
        assertEquals("42", execution.text());
    }

    @Test
    void compilingAndSwitchingBetweenDocumentsKeepsArtifactsIsolated() {
        MiniJajaService service = new MiniJajaService();
        MiniJajaDocumentWorkflow firstDocument = new MiniJajaDocumentWorkflow(service);
        MiniJajaDocumentWorkflow secondDocument = new MiniJajaDocumentWorkflow(service);
        String firstSource = "class First { main { int value = 1; write(value); } }";
        String secondSource = "class Second { main { int value = 2; write(value); } }";

        assertTrue(firstDocument.compile(firstSource).successful());
        assertTrue(secondDocument.compile(secondSource).successful());

        assertEquals("1", firstDocument.executeCompiledProgram(firstSource).text());
        assertEquals("2", secondDocument.executeCompiledProgram(secondSource).text());
    }

    @Test
    void expressionAndProgramActionsGiveModeDiagnostics() {
        MiniJajaDocumentWorkflow workflow = new MiniJajaDocumentWorkflow(new MiniJajaService());
        String fullProgram = "class Mode { main { int value = 1; write(value); } }";

        MiniJajaDocumentWorkflow.ActionResult expressionFailure = workflow.evaluateExpression(fullProgram);
        MiniJajaDocumentWorkflow.ActionResult compileFailure = workflow.compile("1 + 2");

        assertFalse(expressionFailure.successful());
        assertEquals(MiniJajaDocumentWorkflow.OutputArea.PROBLEMS, expressionFailure.outputArea());
        assertTrue(expressionFailure.text().contains("not a full MiniJaja program"));
        assertFalse(compileFailure.successful());
        assertEquals(MiniJajaDocumentWorkflow.OutputArea.PROBLEMS, compileFailure.outputArea());
        assertTrue(compileFailure.text().contains("Evaluate Expression"));
    }

    @Test
    void invalidatingAfterAnEditPreventsRunningTheOldArtifact() {
        MiniJajaDocumentWorkflow workflow = new MiniJajaDocumentWorkflow(new MiniJajaService());
        String source = "class Edited { main { int value = 1; write(value); } }";

        assertTrue(workflow.compile(source).successful());
        workflow.invalidateCompiledProgram();

        MiniJajaDocumentWorkflow.ActionResult execution = workflow.executeCompiledProgram(source);
        assertFalse(execution.successful());
        assertEquals(MiniJajaDocumentWorkflow.OutputArea.PROBLEMS, execution.outputArea());
        assertTrue(execution.text().contains("Compile this document"));
    }

    @Test
    void managesInstructionBreakpointsAndPausesWithMemoryState() {
        MiniJajaDocumentWorkflow workflow = new MiniJajaDocumentWorkflow(new MiniJajaService());
        String source = "class Debug { main { int answer = 6 * 7; write(answer); } }";

        assertThrows(IllegalArgumentException.class, () -> workflow.toggleBreakpoint(0));
        assertThrows(IllegalArgumentException.class, () -> workflow.toggleBreakpoint(8));
        assertTrue(workflow.compile(source).successful());
        assertTrue(workflow.toggleBreakpoint(8));
        assertFalse(workflow.toggleBreakpoint(8));
        assertTrue(workflow.breakpoints().isEmpty());
        assertTrue(workflow.toggleBreakpoint(8));

        MiniJajaDocumentWorkflow.DebugActionResult started = workflow.startDebug(source);
        assertTrue(started.successful(), started.text());
        assertEquals(1, started.snapshot().instructionNumber());
        assertTrue(workflow.continueDebug(source).running());

        MiniJajaDocumentWorkflow.DebugActionResult result;
        do {
            result = workflow.advanceDebug(source);
        } while (result.running());

        assertTrue(result.successful(), result.text());
        assertTrue(result.pausedAtBreakpoint());
        assertEquals(8, result.snapshot().instructionNumber());
        assertTrue(result.snapshot().memory().stack().stream()
                .anyMatch(value -> value.id().equals("answer") && value.value().equals("42")));

        workflow.continueDebug(source);
        do {
            result = workflow.advanceDebug(source);
        } while (result.running());
        assertTrue(result.snapshot().completed());
        assertTrue(result.snapshot().output().contains("42"));
    }

    @Test
    void sourceChangesInvalidateAnActiveDebugSessionAndBreakpoints() {
        MiniJajaDocumentWorkflow workflow = new MiniJajaDocumentWorkflow(new MiniJajaService());
        String source = "class DebugState { main { int value = 1; write(value); } }";
        MiniJajaDocumentWorkflow.ActionResult compile = workflow.compile(source);
        assertTrue(compile.successful(), compile.text());
        assertTrue(workflow.toggleBreakpoint(3));
        assertTrue(workflow.startDebug(source).successful());

        MiniJajaDocumentWorkflow.DebugActionResult stale =
                workflow.stepDebug(source.replace("value = 1", "value = 2"));

        assertFalse(stale.successful());
        assertEquals(MiniJajaDocumentWorkflow.OutputArea.PROBLEMS, stale.outputArea());
        assertTrue(stale.text().contains("Source changed"));
        assertTrue(workflow.breakpoints().isEmpty());
    }

    @Test
    void recompilingInvalidatesTheActiveDebugSession() {
        MiniJajaDocumentWorkflow workflow = new MiniJajaDocumentWorkflow(new MiniJajaService());
        String source = "class Recompile { main { int value = 1; write(value); } }";

        assertTrue(workflow.compile(source).successful());
        assertTrue(workflow.toggleBreakpoint(3));
        assertTrue(workflow.startDebug(source).successful());
        assertTrue(workflow.compile(source).successful());

        MiniJajaDocumentWorkflow.DebugActionResult step = workflow.stepDebug(source);
        assertFalse(step.successful());
        assertTrue(step.text().contains("Start a debug session"));
        assertTrue(workflow.breakpoints().isEmpty());
    }

    @Test
    void normalExecutionPublishesAnImmutableMemorySnapshot() {
        MiniJajaDocumentWorkflow workflow = new MiniJajaDocumentWorkflow(new MiniJajaService());
        String source = "class Inspect { int values[2]; main { int answer = 42; values[0] = answer; write(answer); } }";

        assertTrue(workflow.compile(source).successful());
        assertTrue(workflow.executeCompiledProgram(source).successful());

        assertTrue(workflow.lastMemorySnapshot().stack().stream()
                .anyMatch(value -> value.id().equals("answer") && value.value().equals("42")));
        assertEquals(1, workflow.lastMemorySnapshot().heap().size());
        assertEquals(List.of("42", "null"), workflow.lastMemorySnapshot().heap().getFirst().values());
    }
}
