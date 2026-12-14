package fr.ufrst.mlinfo.gl.amohamm2.gui;

import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class MiniJajaWorkflowSteps {
    private final Map<String, Document> documents = new HashMap<>();
    private String currentDocument;

    @Before
    public void resetWorkflows() {
        documents.clear();
        currentDocument = null;
    }

    @Given("document {string} contains:")
    public void documentContains(String name, String source) {
        documents.put(name, new Document(source, new MiniJajaDocumentWorkflow(new MiniJajaService())));
        currentDocument = name;
    }

    @When("I compile document {string}")
    public void compileDocument(String name) {
        currentDocument = name;
        Document document = document(name);
        document.lastResult = document.workflow.compile(document.source);
    }

    @When("I run document {string}")
    public void runDocument(String name) {
        currentDocument = name;
        Document document = document(name);
        document.lastResult = document.workflow.executeCompiledProgram(document.source);
    }

    @When("I inspect generated JajaCode for document {string}")
    public void inspectDocument(String name) {
        currentDocument = name;
        Document document = document(name);
        document.lastResult = document.workflow.showJajaCode(document.source);
    }

    @When("I evaluate document {string}")
    public void evaluateDocument(String name) {
        currentDocument = name;
        Document document = document(name);
        document.lastResult = document.workflow.evaluateExpression(document.source);
    }

    @When("I change document {string} to:")
    public void changeDocument(String name, String source) {
        currentDocument = name;
        document(name).source = source;
    }

    @Then("the last action for {string} succeeds in {string}")
    public void lastActionSucceeds(String name, String outputArea) {
        MiniJajaDocumentWorkflow.ActionResult result = lastResult(name);
        assertTrue(result.successful(), result.text());
        assertEquals(MiniJajaDocumentWorkflow.OutputArea.valueOf(outputArea), result.outputArea());
    }

    @Then("the last action for {string} fails in {string}")
    public void lastActionFails(String name, String outputArea) {
        MiniJajaDocumentWorkflow.ActionResult result = lastResult(name);
        assertFalse(result.successful());
        assertEquals(MiniJajaDocumentWorkflow.OutputArea.valueOf(outputArea), result.outputArea());
    }

    @Then("its output contains {string}")
    public void outputContains(String expectedText) {
        assertTrue(lastResult(currentDocument).text().contains(expectedText),
                () -> "Expected output to contain <" + expectedText + "> but was <"
                        + lastResult(currentDocument).text() + ">");
    }

    private Document document(String name) {
        Document document = documents.get(name);
        if (document == null) {
            throw new IllegalArgumentException("No document named " + name);
        }
        return document;
    }

    private MiniJajaDocumentWorkflow.ActionResult lastResult(String name) {
        MiniJajaDocumentWorkflow.ActionResult result = document(name).lastResult;
        if (result == null) {
            throw new IllegalStateException("Document " + name + " has no action result");
        }
        return result;
    }

    private static final class Document {
        private String source;
        private final MiniJajaDocumentWorkflow workflow;
        private MiniJajaDocumentWorkflow.ActionResult lastResult;

        private Document(String source, MiniJajaDocumentWorkflow workflow) {
            this.source = source;
            this.workflow = workflow;
        }
    }
}
