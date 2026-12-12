package fr.ufrst.mlinfo.gl.amohamm2.gui;

import fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeProgram;
import fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeInterpreter;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Memory;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/** Testable actions and output routing used by one MiniJaja editor tab. */
final class MiniJajaDocumentWorkflow {

    enum OutputArea { CONSOLE, PROBLEMS }

    record ActionResult(boolean successful, OutputArea outputArea, String text) { }
    record DebugActionResult(boolean successful, OutputArea outputArea, String text,
                             JajaCodeInterpreter.DebugSnapshot snapshot,
                             boolean running, boolean pausedAtBreakpoint) { }

    private final MiniJajaService service;
    private final Set<Integer> breakpoints = new LinkedHashSet<>();
    private String compiledSource;
    private JajaCodeProgram compiledProgram;
    private String debugSource;
    private JajaCodeInterpreter.DebugSession debugSession;
    private Memory.Snapshot lastMemorySnapshot;
    private boolean debugRunning;
    private boolean skipCurrentBreakpoint;
    private boolean pausedAtBreakpoint;

    MiniJajaDocumentWorkflow(MiniJajaService service) {
        this.service = Objects.requireNonNull(service, "service must not be null");
    }

    ActionResult compile(String source) {
        compiledSource = null;
        compiledProgram = null;
        invalidateDebugSession(true);
        lastMemorySnapshot = null;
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
        invalidateDebugSession(true);
        lastMemorySnapshot = null;
    }

    ActionResult executeCompiledProgram(String currentSource) {
        if (!hasCurrentCompiledProgram(currentSource)) {
            return problem("Compile this document before running its compiled program.");
        }

        try {
            MiniJajaService.ProgramExecutionResult execution =
                    service.executeCompiledProgramWithSnapshot(compiledProgram);
            lastMemorySnapshot = execution.memory();
            return new ActionResult(true, OutputArea.CONSOLE, execution.output());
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

    boolean toggleBreakpoint(int instructionNumber) {
        if (instructionNumber < 1) {
            throw new IllegalArgumentException("Breakpoint instruction must be one-based.");
        }
        if (compiledProgram == null) {
            throw new IllegalArgumentException("Compile this document before setting instruction breakpoints.");
        }
        if (instructionNumber > compiledProgram.instructions().size()) {
            throw new IllegalArgumentException("Breakpoint instruction is outside the compiled program.");
        }
        if (!breakpoints.add(instructionNumber)) {
            breakpoints.remove(instructionNumber);
            return false;
        }
        return true;
    }

    Set<Integer> breakpoints() {
        return Set.copyOf(breakpoints);
    }

    Memory.Snapshot lastMemorySnapshot() {
        return lastMemorySnapshot;
    }

    DebugActionResult startDebug(String currentSource) {
        if (!hasCurrentCompiledProgram(currentSource)) {
            return debugProblem("Compile this document before starting a debug session.");
        }
        debugSession = new JajaCodeInterpreter().startDebug(compiledProgram);
        debugSource = currentSource;
        debugRunning = false;
        skipCurrentBreakpoint = false;
        pausedAtBreakpoint = false;
        lastMemorySnapshot = debugSession.snapshot().memory();
        return debugSuccess("Debug session started.", debugSession.snapshot(), false, false);
    }

    DebugActionResult stepDebug(String currentSource) {
        DebugActionResult invalid = requireCurrentDebugSession(currentSource);
        if (invalid != null) return invalid;
        debugRunning = false;
        skipCurrentBreakpoint = false;
        pausedAtBreakpoint = false;
        return executeDebugStep("Stepped one instruction.");
    }

    DebugActionResult continueDebug(String currentSource) {
        DebugActionResult invalid = requireCurrentDebugSession(currentSource);
        if (invalid != null) return invalid;
        if (pausedAtBreakpoint) skipCurrentBreakpoint = true;
        pausedAtBreakpoint = false;
        debugRunning = !debugSession.isCompleted();
        return debugSuccess("Debugging continued.", debugSession.snapshot(), debugRunning, false);
    }

    DebugActionResult advanceDebug(String currentSource) {
        DebugActionResult invalid = requireCurrentDebugSession(currentSource);
        if (invalid != null) return invalid;
        if (!debugRunning) {
            return debugSuccess("Debug session is paused.", debugSession.snapshot(), false,
                    pausedAtBreakpoint);
        }
        if (debugSession.isCompleted()) {
            debugRunning = false;
            return debugSuccess("Debug session completed.", debugSession.snapshot(), false, false);
        }
        if (!skipCurrentBreakpoint && breakpoints.contains(debugSession.nextInstructionNumber())) {
            debugRunning = false;
            pausedAtBreakpoint = true;
            return debugSuccess("Paused at breakpoint " + debugSession.nextInstructionNumber() + ".",
                    debugSession.snapshot(), false, true);
        }
        skipCurrentBreakpoint = false;
        pausedAtBreakpoint = false;
        return executeDebugStep("Debugging...");
    }

    DebugActionResult stopDebug(String currentSource) {
        DebugActionResult invalid = requireCurrentDebugSession(currentSource);
        if (invalid != null) return invalid;
        JajaCodeInterpreter.DebugSnapshot snapshot = debugSession.snapshot();
        debugRunning = false;
        debugSession = null;
        debugSource = null;
        skipCurrentBreakpoint = false;
        pausedAtBreakpoint = false;
        lastMemorySnapshot = snapshot.memory();
        return debugSuccess("Debug session stopped.", snapshot, false, false);
    }

    private DebugActionResult executeDebugStep(String message) {
        try {
            JajaCodeInterpreter.DebugSnapshot snapshot = debugSession.step();
            lastMemorySnapshot = snapshot.memory();
            boolean running = debugRunning && !snapshot.completed();
            if (snapshot.completed()) debugRunning = false;
            return debugSuccess(snapshot.completed() ? "Debug session completed." : message,
                    snapshot, running, false);
        } catch (RuntimeException exception) {
            JajaCodeInterpreter.DebugSnapshot snapshot = debugSession.snapshot();
            lastMemorySnapshot = snapshot.memory();
            debugSession = null;
            debugSource = null;
            debugRunning = false;
            return debugProblem("Debug execution failed: " + exception.getMessage(), snapshot);
        }
    }

    private DebugActionResult requireCurrentDebugSession(String currentSource) {
        if (debugSession == null || debugSource == null) {
            return debugProblem("Start a debug session before stepping or continuing.");
        }
        if (!debugSource.equals(currentSource) || !hasCurrentCompiledProgram(currentSource)) {
            invalidateCompiledProgram();
            return debugProblem("Source changed; compile again before debugging.");
        }
        return null;
    }

    private void invalidateDebugSession(boolean clearBreakpoints) {
        debugSession = null;
        debugSource = null;
        debugRunning = false;
        skipCurrentBreakpoint = false;
        pausedAtBreakpoint = false;
        if (clearBreakpoints) breakpoints.clear();
    }

    private static DebugActionResult debugSuccess(String message,
                                                   JajaCodeInterpreter.DebugSnapshot snapshot,
                                                   boolean running,
                                                   boolean pausedAtBreakpoint) {
        return new DebugActionResult(true, OutputArea.CONSOLE, message, snapshot,
                running && !snapshot.completed(), pausedAtBreakpoint);
    }

    private static DebugActionResult debugProblem(String message) {
        return debugProblem(message, null);
    }

    private static DebugActionResult debugProblem(String message,
                                                   JajaCodeInterpreter.DebugSnapshot snapshot) {
        return new DebugActionResult(false, OutputArea.PROBLEMS, message, snapshot, false, false);
    }

    private boolean hasCurrentCompiledProgram(String currentSource) {
        return compiledProgram != null && compiledSource != null && compiledSource.equals(currentSource);
    }

    private static ActionResult problem(String message) {
        return new ActionResult(false, OutputArea.PROBLEMS, message);
    }
}
