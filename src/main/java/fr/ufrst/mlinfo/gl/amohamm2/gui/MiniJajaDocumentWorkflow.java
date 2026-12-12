package fr.ufrst.mlinfo.gl.amohamm2.gui;

import fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeProgram;

import java.util.Objects;

/** Testable actions and output routing used by one MiniJaja editor tab. */
final class MiniJajaDocumentWorkflow {

    enum OutputArea { CONSOLE, PROBLEMS }

    record ActionResult(boolean successful, OutputArea outputArea, String text) { }

    private final MiniJajaService service;
    private String compiledSource;
    private JajaCodeProgram compiledProgram;

    MiniJajaDocumentWorkflow(MiniJajaService service) {
        this.service = Objects.requireNonNull(service, "service must not be null");
    }

    ActionResult compile(String source) {
        compiledSource = null;
        compiledProgram = null;
        try {
            compiledProgram = service.compileProgram(source);
            compiledSource = source;
            return new ActionResult(true, OutputArea.CONSOLE, "Compilation successful.");
        } catch (MiniJajaException exception) {
            return problem(exception.getMessage());
        }
    }

    void invalidateCompiledProgram() {
        compiledSource = null;
        compiledProgram = null;
    }

    ActionResult executeCompiledProgram(String currentSource) {
        if (!hasCurrentCompiledProgram(currentSource)) {
            return problem("Compile this document before running its compiled program.");
        }

        try {
            return new ActionResult(true, OutputArea.CONSOLE,
                    service.executeCompiledProgram(compiledProgram));
        } catch (MiniJajaException exception) {
            return problem(exception.getMessage());
        }
    }

    ActionResult showJajaCode(String currentSource) {
        if (!hasCurrentCompiledProgram(currentSource)) {
            return problem("Compile this document before viewing its generated JajaCode.");
        }

        try {
            return new ActionResult(true, OutputArea.CONSOLE,
                    service.inspectJajaCode(compiledProgram));
        } catch (MiniJajaException exception) {
            return problem(exception.getMessage());
        }
    }

    ActionResult evaluateExpression(String expression) {
        try {
            return new ActionResult(true, OutputArea.CONSOLE,
                    service.evaluateExpression(expression));
        } catch (MiniJajaException exception) {
            return problem(exception.getMessage());
        }
    }

    private boolean hasCurrentCompiledProgram(String currentSource) {
        return compiledProgram != null && compiledSource != null && compiledSource.equals(currentSource);
    }

    private static ActionResult problem(String message) {
        return new ActionResult(false, OutputArea.PROBLEMS, message);
    }
}
