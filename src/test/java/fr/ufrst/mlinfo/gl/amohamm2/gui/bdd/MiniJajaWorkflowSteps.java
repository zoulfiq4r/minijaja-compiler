package fr.ufrst.mlinfo.gl.amohamm2.gui.bdd;

import fr.ufrst.mlinfo.gl.amohamm2.gui.MiniJajaException;
import fr.ufrst.mlinfo.gl.amohamm2.gui.MiniJajaService;
import fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeProgram;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class MiniJajaWorkflowSteps {
    private MiniJajaService service;
    private String source;
    private String output;
    private String error;
    private JajaCodeProgram compiled;

    @Before
    public void resetScenario() {
        service = new MiniJajaTestService();
        source = null;
        output = null;
        error = null;
        compiled = null;
    }

    @Given("the source program:")
    public void sourceProgram(String program) {
        source = program;
    }

    @When("I compile and execute it")
    public void compileAndExecute() {
        try {
            compiled = service.compileProgram(source);
            output = service.executeCompiledProgram(compiled);
        } catch (MiniJajaException exception) {
            error = exception.getMessage();
        }
    }

    @When("I compile it")
    public void compileOnly() {
        try {
            compiled = service.compileProgram(source);
        } catch (MiniJajaException exception) {
            error = exception.getMessage();
        }
    }

    @When("I compile and execute the project:")
    public void compileAndExecuteProject(String projectSource) {
        try {
            compiled = service.compileProgram(projectSource);
            output = service.executeCompiledProgram(compiled);
        } catch (MiniJajaException exception) {
            error = exception.getMessage();
        }
    }

    @When("I evaluate expression {string}")
    public void evaluateExpression(String expression) {
        try {
            output = service.evaluateExpression(expression);
        } catch (MiniJajaException exception) {
            error = exception.getMessage();
        }
    }

    @Then("compilation succeeds")
    public void compilationSucceeds() {
        assertNotNull(compiled, error);
        assertTrue(error == null, String.valueOf(error));
    }

    @Then("compilation reports an error containing {string}")
    public void compilationReportsError(String expected) {
        assertNotNull(error, "Expected a compilation error containing " + expected);
        assertTrue(error.contains(expected), "Expected <" + error + "> to contain <" + expected + ">");
    }

    @Then("execution reports an error containing {string}")
    public void executionReportsError(String expected) {
        assertNotNull(error, "Expected an execution error containing " + expected);
        assertTrue(error.contains(expected), "Expected <" + error + "> to contain <" + expected + ">");
    }

    @Then("the compiled project contains class {string}")
    public void compiledProjectContainsClass(String className) {
        assertNotNull(compiled);
        assertTrue(compiled.classes().stream().anyMatch(definition -> definition.name().equals(className)),
                "The compiled project does not contain class " + className);
    }

    @Then("the output contains {string}")
    public void outputContains(String expected) {
        assertNotNull(output, error);
        assertTrue(output.contains(expected), "Expected output <" + output + "> to contain <" + expected + ">");
    }
}
