package fr.ufrst.mlinfo.gl.amohamm2.gui;

import fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeProgram;
import fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeInterpreter;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Memory;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/** Testable actions and output routing used by one MiniJaja editor tab. */
final class MiniJajaDocumentWorkflow {

    enum OutputArea { CONSOLE, PROBLEMS }

    record ActionResult(boolean successful, OutputArea outputArea, String text,
                        int line, int column, String sourceName) {
        ActionResult(boolean successful, OutputArea outputArea, String text) {
            this(successful, outputArea, text, 0, 0, null);
        }
    }
    record DebugActionResult(boolean successful, OutputArea outputArea, String text,
                             JajaCodeInterpreter.DebugSnapshot snapshot,
                             boolean running, boolean pausedAtBreakpoint) { }

    private final MiniJajaService service;
    private final Set<Integer> breakpoints = new LinkedHashSet<>();
    private String compiledSource;
    private List<MiniJajaService.SourceUnit> compiledProjectSources = List.of();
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
        compiledProjectSources = List.of();
        compiledProgram = null;
        invalidateDebugSession(true);
        lastMemorySnapshot = null;
        try {
            compiledProgram = service.compileProgram(source);
            compiledSource = source;
            return new ActionResult(true, OutputArea.CONSOLE, "Compilation successful.");
        } catch (MiniJajaException exception) {
            return problem(exception);
        }
    }

    ActionResult compileProject(List<MiniJajaService.SourceUnit> sources) {
        compiledSource = projectSignature(sources);
        compiledProjectSources = List.copyOf(sources);
        compiledProgram = null;
        invalidateDebugSession(true);
        lastMemorySnapshot = null;
        try {
            compiledProgram = service.compileSources(compiledProjectSources);
            return new ActionResult(true, OutputArea.CONSOLE, "Compilation successful.");
        } catch (MiniJajaException exception) {
            compiledSource = null;
            compiledProjectSources = List.of();
            return problem(exception);
        }
    }

    void invalidateCompiledProgram() {
        compiledSource = null;
        compiledProjectSources = List.of();
        compiledProgram = null;
        invalidateDebugSession(true);
        lastMemorySnapshot = null;
    }

    ActionResult executeCompiledProgram(String currentSource) {
        return executeCompiledProgram(currentSource, null);
    }

    ActionResult executeCompiledProgram(String currentSource, Consumer<String> outputListener) {
        if (!hasCurrentCompiledProgram(currentSource)) {
            return problem("Compile this document before running its compiled program.");
        }

        try {
            MiniJajaService.ProgramExecutionResult execution =
                    service.executeCompiledProgramWithSnapshot(compiledProgram, outputListener);
            lastMemorySnapshot = execution.memory();
            return new ActionResult(true, OutputArea.CONSOLE, execution.output());
        } catch (MiniJajaException exception) {
            return problem(exception);
        }
    }

    ActionResult executeCompiledProject(List<MiniJajaService.SourceUnit> sources) {
        return executeCompiledProgram(projectSignature(sources));
    }

    ActionResult executeCompiledProject(List<MiniJajaService.SourceUnit> sources,
                                        Consumer<String> outputListener) {
        return executeCompiledProgram(projectSignature(sources), outputListener);
    }

    ActionResult showJajaCode(String currentSource) {
        if (!hasCurrentCompiledProgram(currentSource)) {
            return problem("Compile this document before viewing its generated JajaCode.");
        }

        try {
            return new ActionResult(true, OutputArea.CONSOLE,
                    service.inspectJajaCode(compiledProgram));
        } catch (MiniJajaException exception) {
            return problem(exception);
        }
    }

    ActionResult showJajaCodeProject(List<MiniJajaService.SourceUnit> sources) {
        return showJajaCode(projectSignature(sources));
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
        if (compiledProgram == null) {
            throw new IllegalArgumentException("Compile this document before setting instruction breakpoints.");
        }
        int last = compiledProgram.instructions().size();
        if (instructionNumber < 1 || instructionNumber > last) {
            throw new IllegalArgumentException("Enter a JajaCode instruction number from 1 to " + last + ".");
        }
        if (!breakpoints.add(instructionNumber)) {
            removeBreakpoint(instructionNumber);
            return false;
        }
        return true;
    }

    void removeBreakpoint(int instructionNumber) {
        breakpoints.remove(instructionNumber);
        if (pausedAtBreakpoint && debugSession.nextInstructionNumber() == instructionNumber) {
            pausedAtBreakpoint = false;
        }
    }

    void clearBreakpoints() {
        breakpoints.clear();
        pausedAtBreakpoint = false;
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

    DebugActionResult startProjectDebug(List<MiniJajaService.SourceUnit> sources) {
        return startDebug(projectSignature(sources));
    }

    DebugActionResult stepDebug(String currentSource) {
        DebugActionResult invalid = requireCurrentDebugSession(currentSource);
        if (invalid != null) return invalid;
        debugRunning = false;
        skipCurrentBreakpoint = false;
        pausedAtBreakpoint = false;
        return executeDebugStep("Stepped one instruction.");
    }

    DebugActionResult stepProjectDebug(List<MiniJajaService.SourceUnit> sources) {
        return stepDebug(projectSignature(sources));
    }

    DebugActionResult continueDebug(String currentSource) {
        DebugActionResult invalid = requireCurrentDebugSession(currentSource);
        if (invalid != null) return invalid;
        if (pausedAtBreakpoint) skipCurrentBreakpoint = true;
        pausedAtBreakpoint = false;
        debugRunning = !debugSession.isCompleted();
        return debugSuccess("Debugging continued.", debugSession.snapshot(), debugRunning, false);
    }

    DebugActionResult continueProjectDebug(List<MiniJajaService.SourceUnit> sources) {
        return continueDebug(projectSignature(sources));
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

    DebugActionResult advanceProjectDebug(List<MiniJajaService.SourceUnit> sources) {
        return advanceDebug(projectSignature(sources));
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

    DebugActionResult stopProjectDebug(List<MiniJajaService.SourceUnit> sources) {
        return stopDebug(projectSignature(sources));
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

    private static ActionResult problem(MiniJajaException exception) {
        return new ActionResult(false, OutputArea.PROBLEMS, exception.getMessage(),
                exception.line(), exception.column(), exception.sourceName());
    }

    private static String projectSignature(List<MiniJajaService.SourceUnit> sources) {
        StringBuilder signature = new StringBuilder();
        for (MiniJajaService.SourceUnit unit : sources.stream()
                .sorted(java.util.Comparator.comparing(MiniJajaService.SourceUnit::name)
                        .thenComparing(MiniJajaService.SourceUnit::source)).toList()) {
            signature.append(unit.name().length()).append(':').append(unit.name())
                    .append(unit.source().length()).append(':').append(unit.source());
        }
        return signature.toString();
    }
}
