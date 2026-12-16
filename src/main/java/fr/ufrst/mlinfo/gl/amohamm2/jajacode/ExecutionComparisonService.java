package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import fr.ufrst.mlinfo.gl.amohamm2.interpreter.MiniJajaInterpreter;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Memory;
import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import fr.ufrst.mlinfo.gl.amohamm2.parser.SimpleNode;
import fr.ufrst.mlinfo.gl.amohamm2.parser.TokenMgrError;
import fr.ufrst.mlinfo.gl.amohamm2.semantics.MiniJajaSemanticChecker;

import java.io.StringReader;
import java.util.Objects;
import java.util.concurrent.CancellationException;

/** Runs the same MiniJaja program or expression through both MiniJaja and JajaCode and compares outcomes. */
public final class ExecutionComparisonService {

    @FunctionalInterface
    interface ProgramCompiler {
        JajaCodeProgram compile(String source) throws Exception;
    }

    @FunctionalInterface
    interface ExpressionCompiler {
        JajaCodeProgram compile(String expression) throws Exception;
    }

    @FunctionalInterface
    interface ProgramExecutor {
        Object execute(JajaCodeProgram program) throws Exception;
    }

    private final ProgramCompiler compiler;
    private final ExpressionCompiler expressionCompiler;
    private final ProgramExecutor jajaCodeExecutor;
    private final JajaCodeInterpreter snapshotInterpreter;

    public ExecutionComparisonService() {
        this(new MiniJajaCompiler(), new JajaCodeInterpreter());
    }

    public ExecutionComparisonService(MiniJajaCompiler compiler, JajaCodeInterpreter jajaCodeInterpreter) {
        MiniJajaCompiler checkedCompiler = Objects.requireNonNull(compiler, "compiler must not be null");
        this.snapshotInterpreter = Objects.requireNonNull(jajaCodeInterpreter,
                "jajaCodeInterpreter must not be null");
        this.compiler = checkedCompiler::compile;
        this.expressionCompiler = checkedCompiler::compileExpression;
        this.jajaCodeExecutor = this.snapshotInterpreter::execute;
    }

    ExecutionComparisonService(ProgramCompiler compiler, ExpressionCompiler expressionCompiler,
                              ProgramExecutor jajaCodeExecutor) {
        this.compiler = Objects.requireNonNull(compiler, "compiler must not be null");
        this.expressionCompiler = Objects.requireNonNull(expressionCompiler, "expressionCompiler must not be null");
        this.jajaCodeExecutor = Objects.requireNonNull(jajaCodeExecutor, "jajaCodeExecutor must not be null");
        this.snapshotInterpreter = null;
    }

    /** Compares MiniJaja AST interpretation against JajaCode compilation and VM execution for a full class program. */
    public ExecutionComparisonResult compareProgram(String source) {
        if (source == null || source.isBlank()) {
            throw new IllegalArgumentException("Program source must not be null or blank");
        }

        Object miniJajaResult = null;
        String miniJajaError = null;
        Memory.Snapshot miniJajaMemory = null;
        MiniJajaInterpreter astInterpreter = new MiniJajaInterpreter();
        boolean astExecutionStarted = false;
        try {
            SimpleNode parsed = new MiniJajaParser(new StringReader(source)).parseProgram();
            MiniJajaSemanticChecker.check(parsed);
            astExecutionStarted = true;
            miniJajaResult = String.valueOf(astInterpreter.execute(parsed));
        } catch (CancellationException cancelled) {
            throw cancelled;
        } catch (Exception | TokenMgrError t) {
            miniJajaError = formatThrowable(t);
            if (astExecutionStarted) miniJajaResult = astInterpreter.output();
        } finally {
            if (astExecutionStarted) miniJajaMemory = astInterpreter.programMemory();
        }

        JajaCodeProgram program = null;
        Object jajaCodeResult = null;
        String jajaCodeError = null;
        Memory.Snapshot jajaCodeMemory = null;
        JajaCodeInterpreter.DebugSession session = null;
        try {
            program = compiler.compile(source);
            if (snapshotInterpreter != null) {
                session = snapshotInterpreter.startDebug(program);
                session.runToCompletion();
                jajaCodeResult = String.valueOf(session.result());
            } else {
                jajaCodeResult = String.valueOf(jajaCodeExecutor.execute(program));
            }
        } catch (CancellationException cancelled) {
            throw cancelled;
        } catch (Exception | TokenMgrError t) {
            jajaCodeError = formatThrowable(t);
            if (session != null) jajaCodeResult = session.outputSoFar();
        } finally {
            if (session != null) jajaCodeMemory = session.programMemory();
        }

        return buildResult(source, JajaCodeProgram.Kind.PROGRAM, miniJajaResult, miniJajaError,
                program, jajaCodeResult, jajaCodeError, miniJajaMemory, jajaCodeMemory);
    }

    /** Compares MiniJaja expression evaluation against JajaCode expression compilation and VM execution. */
    public ExecutionComparisonResult compareExpression(String expression) {
        if (expression == null || expression.isBlank()) {
            throw new IllegalArgumentException("Expression must not be null or blank");
        }

        Object miniJajaResult = null;
        String miniJajaError = null;
        try {
            SimpleNode parsed = new MiniJajaParser(new StringReader(expression)).parse();
            miniJajaResult = parsed.evaluate();
        } catch (Exception | TokenMgrError t) {
            miniJajaError = formatThrowable(t);
        }

        JajaCodeProgram program = null;
        Object jajaCodeResult = null;
        String jajaCodeError = null;
        try {
            program = expressionCompiler.compile(expression);
            jajaCodeResult = jajaCodeExecutor.execute(program);
        } catch (Exception | TokenMgrError t) {
            jajaCodeError = formatThrowable(t);
        }

        return buildResult(expression, JajaCodeProgram.Kind.EXPRESSION,
                miniJajaResult, miniJajaError, program, jajaCodeResult, jajaCodeError);
    }

    private static ExecutionComparisonResult buildResult(
            String source,
            JajaCodeProgram.Kind kind,
            Object miniJajaResult,
            String miniJajaError,
            JajaCodeProgram program,
            Object jajaCodeResult,
            String jajaCodeError) {

        return buildResult(source, kind, miniJajaResult, miniJajaError, program,
                jajaCodeResult, jajaCodeError, null, null);
    }

    private static ExecutionComparisonResult buildResult(
            String source,
            JajaCodeProgram.Kind kind,
            Object miniJajaResult,
            String miniJajaError,
            JajaCodeProgram program,
            Object jajaCodeResult,
            String jajaCodeError,
            Memory.Snapshot miniJajaMemory,
            Memory.Snapshot jajaCodeMemory) {

        boolean miniOk = miniJajaError == null;
        boolean jajaOk = jajaCodeError == null;

        if (miniOk && jajaOk) {
            boolean equal = Objects.equals(miniJajaResult, jajaCodeResult);
            String summary = equal
                    ? "Both MiniJaja and JajaCode produced: " + formatInline(miniJajaResult)
                    : "Result mismatch — MiniJaja produced <" + miniJajaResult
                      + "> but JajaCode produced <" + jajaCodeResult + ">";
            if (miniJajaMemory != null && jajaCodeMemory != null) {
                var memory = MemorySnapshotComparison.compare(miniJajaMemory, jajaCodeMemory);
                if (!memory.stackMatches() || !memory.heapMatches()) {
                    equal = false;
                    summary += " | Memory before cleanup: stack " + (memory.stackMatches() ? "matches" : "differs")
                            + ", heap " + (memory.heapMatches() ? "matches" : "differs");
                }
            }
            return new ExecutionComparisonResult(
                    source, kind, equal, miniJajaResult, null, program, jajaCodeResult, null, summary,
                    miniJajaMemory, jajaCodeMemory);
        }

        if (!miniOk && !jajaOk) {
            boolean equal = miniJajaError.equals(jajaCodeError) && Objects.equals(miniJajaResult, jajaCodeResult);
            String summary = (equal ? "Both executions failed" : "Different errors or output before failure")
                    + " — MiniJaja: [" + miniJajaError
                    + "] | JajaCode: [" + jajaCodeError + "]";
            return new ExecutionComparisonResult(
                    source, kind, equal, miniJajaResult, miniJajaError, program, jajaCodeResult, jajaCodeError, summary,
                    miniJajaMemory, jajaCodeMemory);
        }

        String summary = miniOk
                ? "Execution mismatch — MiniJaja succeeded with <" + miniJajaResult
                  + "> while JajaCode failed with: " + jajaCodeError
                : "Execution mismatch — MiniJaja failed with <" + miniJajaError
                  + "> while JajaCode succeeded with: " + jajaCodeResult;
        return new ExecutionComparisonResult(
                source, kind, false, miniJajaResult, miniJajaError, program, jajaCodeResult, jajaCodeError, summary,
                miniJajaMemory, jajaCodeMemory);
    }

    private static String formatInline(Object value) {
        String text = String.valueOf(value);
        return text.isEmpty() ? "<empty>" : text;
    }

    private static String formatThrowable(Throwable t) {
        String message = t.getMessage();
        return t.getClass().getSimpleName() + (message == null || message.isBlank() ? "" : ": " + message);
    }
}
