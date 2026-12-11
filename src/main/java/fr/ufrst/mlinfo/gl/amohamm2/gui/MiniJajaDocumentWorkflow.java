package fr.ufrst.mlinfo.gl.amohamm2.gui;

import java.util.Objects;

/** Testable actions and output routing used by one MiniJaja editor tab. */
final class MiniJajaDocumentWorkflow {

    enum OutputArea { CONSOLE, PROBLEMS }

    record ActionResult(boolean successful, OutputArea outputArea, String text) { }

    private final MiniJajaService service;
    private String compiledSource;

    MiniJajaDocumentWorkflow(MiniJajaService service) {
        this.service = Objects.requireNonNull(service, "service must not be null");
    }

    ActionResult compile(String source) {
        compiledSource = null;
        try {
            service.compile(source);
            compiledSource = source;
            return new ActionResult(true, OutputArea.CONSOLE, "Compilation successful.");
        } catch (MiniJajaException exception) {
            return problem(exception.getMessage());
        }
    }

    ActionResult execute(String currentSource) {
        if (compiledSource == null || !compiledSource.equals(currentSource)) {
            return problem("Compile this document before executing it.");
        }

        try {
            // The service has one compiled-program slot shared by all editor tabs.
            service.compile(compiledSource);
            return new ActionResult(true, OutputArea.CONSOLE, service.execute());
        } catch (MiniJajaException exception) {
            return problem(exception.getMessage());
        }
    }

    ActionResult runJajaCodeExpression(String expression) {
        try {
            return new ActionResult(true, OutputArea.CONSOLE,
                    service.runJajaCodeExpression(expression));
        } catch (MiniJajaException exception) {
            return problem(exception.getMessage());
        }
    }

    private static ActionResult problem(String message) {
        return new ActionResult(false, OutputArea.PROBLEMS, message);
    }
}
