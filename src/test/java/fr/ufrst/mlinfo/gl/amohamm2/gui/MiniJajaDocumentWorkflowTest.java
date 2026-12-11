package fr.ufrst.mlinfo.gl.amohamm2.gui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
        MiniJajaDocumentWorkflow.ActionResult execute = workflow.execute(source);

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

        MiniJajaDocumentWorkflow.ActionResult beforeCompile = workflow.execute(source);
        assertFalse(beforeCompile.successful());
        assertEquals(MiniJajaDocumentWorkflow.OutputArea.PROBLEMS, beforeCompile.outputArea());
        assertTrue(beforeCompile.text().contains("Compile this document"));

        MiniJajaDocumentWorkflow.ActionResult compile = workflow.compile(source);
        assertTrue(compile.successful(), compile.text());
        MiniJajaDocumentWorkflow.ActionResult afterEdit = workflow.execute(source.replace("value = 1", "value = 2"));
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
        MiniJajaDocumentWorkflow.ActionResult executeOldSource = workflow.execute(valid);

        assertFalse(failure.successful());
        assertEquals(MiniJajaDocumentWorkflow.OutputArea.PROBLEMS, failure.outputArea());
        assertTrue(failure.text().contains("Syntax error:"));
        assertFalse(executeOldSource.successful());
        assertTrue(executeOldSource.text().contains("Compile this document"));

        assertTrue(workflow.compile(valid).successful());
        MiniJajaDocumentWorkflow.ActionResult semanticFailure = workflow.compile(
                "class SemanticBroken { main { int missingValue; write(missingValue); } }");
        MiniJajaDocumentWorkflow.ActionResult executeAfterSemanticFailure = workflow.execute(valid);
        assertFalse(semanticFailure.successful());
        assertTrue(semanticFailure.text().contains("Semantic error:"));
        assertFalse(executeAfterSemanticFailure.successful());
        assertTrue(executeAfterSemanticFailure.text().contains("Compile this document"));
    }

    @Test
    void routesJajaCodeExpressionOutputAndErrorsToTheExpectedPanels() {
        MiniJajaDocumentWorkflow workflow = new MiniJajaDocumentWorkflow(new MiniJajaService());

        MiniJajaDocumentWorkflow.ActionResult success = workflow.runJajaCodeExpression("2 + 3 * 4");
        assertTrue(success.successful());
        assertEquals(MiniJajaDocumentWorkflow.OutputArea.CONSOLE, success.outputArea());
        assertTrue(success.text().contains("Generated JajaCode:"));
        assertTrue(success.text().contains("Result: 14"));

        MiniJajaDocumentWorkflow.ActionResult failure = workflow.runJajaCodeExpression("1 / 0");
        assertFalse(failure.successful());
        assertEquals(MiniJajaDocumentWorkflow.OutputArea.PROBLEMS, failure.outputArea());
        assertTrue(failure.text().contains("Division by zero"));
    }
}
