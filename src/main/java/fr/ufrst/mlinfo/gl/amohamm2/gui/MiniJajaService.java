
package fr.ufrst.mlinfo.gl.amohamm2.gui;

import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import fr.ufrst.mlinfo.gl.amohamm2.parser.ParseException;
import fr.ufrst.mlinfo.gl.amohamm2.parser.TokenMgrError;
import fr.ufrst.mlinfo.gl.amohamm2.semantics.MiniJajaSemanticException;
import fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeInterpreter;
import fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeProgram;
import fr.ufrst.mlinfo.gl.amohamm2.jajacode.MiniJajaCompiler;
import fr.ufrst.mlinfo.gl.amohamm2.jajacode.MiniJajaExpressionCompiler;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Memory;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.concurrent.CancellationException;
import java.util.function.Consumer;

public class MiniJajaService {
    private static final Pattern SOURCE_LOCATION = Pattern.compile("line\\s+(\\d+),\\s*column\\s+(\\d+)", Pattern.CASE_INSENSITIVE);

    public record SourceUnit(String name, String source) {
        public SourceUnit {
            if (name == null || name.isBlank()) name = "<memory>";
            if (source == null) source = "";
        }
    }

    private record SourceRange(SourceUnit unit, int firstLine, int lastLine) { }
    private record SourceBundle(String source, List<SourceRange> ranges) { }

    public String load(Path file) throws MiniJajaException {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new MiniJajaException(
                "Could not load the file: " + e.getMessage()
            );
        }
    }

    public void save(Path file, String source) throws MiniJajaException {
        if (file == null) {
            throw new MiniJajaException("No file was selected.");
        }
        if (source == null) {
            throw new MiniJajaException("There is no source to save.");
        }

        try {
            Files.writeString(file, source);
        } catch (IOException e) {
            throw new MiniJajaException("Could not save the file: " + e.getMessage());
        }
    }

    public JajaCodeProgram compileProgram(String source) throws MiniJajaException {
        return compileSources(List.of(new SourceUnit("<memory>", source)));
    }

    /** Compiles all source files as one MiniJaja project. The first file supplies the entry main. */
    public JajaCodeProgram compile(List<String> sources) throws MiniJajaException {
        List<SourceUnit> units = new ArrayList<>();
        for (int index = 0; index < sources.size(); index++) {
            units.add(new SourceUnit("Source " + (index + 1), sources.get(index)));
        }
        return compileSources(units);
    }

    /** Compiles named source files and maps diagnostics back to the file and local line. */
    public JajaCodeProgram compileSources(List<SourceUnit> sources) throws MiniJajaException {
        if (sources == null || sources.isEmpty()) {
            throw new MiniJajaException("There are no source files to compile.");
        }
        SourceBundle bundle = combineSources(sources);
        String source = bundle.source();
        if (source == null || source.isBlank()) {
            throw new MiniJajaException(
                "There is no program to compile."
            );
        }
        if (!startsWithClassDeclaration(source)) {
            throw new MiniJajaException(
                    "Full-program compilation requires a class-wrapped MiniJaja program. "
                            + "Use Evaluate Expression for standalone arithmetic or logical input."
            );
        }

        try {
            return new MiniJajaCompiler().compile(new MiniJajaParser(
                new StringReader(source)
            ).parseProgram());

        } catch (ParseException | TokenMgrError e) {
            int[] position = parsePosition(e.getMessage());
            throw mapPosition(new MiniJajaException(
                    "Syntax error: " + e.getMessage()
                            + " Compile expects a complete class-wrapped MiniJaja program; "
                            + "use Evaluate Expression for standalone arithmetic or logical input.",
                    position[0], position[1]), bundle);
        } catch (MiniJajaSemanticException e) {
            throw mapPosition(new MiniJajaException("Semantic error: " + e.getMessage(),
                    e.line(), e.column()), bundle);
        }
    }

    private static SourceBundle combineSources(List<SourceUnit> sources) {
        StringBuilder combined = new StringBuilder();
        List<SourceRange> ranges = new ArrayList<>();
        int nextLine = 1;
        for (SourceUnit unit : sources) {
            int firstLine = nextLine;
            combined.append(unit.source());
            for (int index = 0; index < unit.source().length(); index++) {
                if (unit.source().charAt(index) == '\n') nextLine++;
            }
            if (!unit.source().endsWith("\n")) {
                combined.append(System.lineSeparator());
                nextLine++;
            }
            ranges.add(new SourceRange(unit, firstLine, nextLine - 1));
        }
        return new SourceBundle(combined.toString(), List.copyOf(ranges));
    }

    private static MiniJajaException mapPosition(MiniJajaException error, SourceBundle bundle) {
        if (error.line() < 1) return error;
        for (SourceRange range : bundle.ranges()) {
            if (error.line() >= range.firstLine() && error.line() <= range.lastLine()) {
                return new MiniJajaException(error.getMessage(), error.line() - range.firstLine() + 1,
                        error.column(), range.unit().name());
            }
        }
        return error;
    }

    private static int[] parsePosition(String message) {
        Matcher matcher = SOURCE_LOCATION.matcher(message == null ? "" : message);
        if (!matcher.find()) return new int[] {0, 0};
        return new int[] {Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2))};
    }

    public String executeCompiledProgram(JajaCodeProgram program) throws MiniJajaException {
        return executeCompiledProgramWithSnapshot(program).output();
    }

    public ProgramExecutionResult executeCompiledProgramWithSnapshot(JajaCodeProgram program)
            throws MiniJajaException {
        return executeCompiledProgramWithSnapshot(program, null);
    }

    public ProgramExecutionResult executeCompiledProgramWithSnapshot(JajaCodeProgram program,
                                                                        Consumer<String> outputListener)
            throws MiniJajaException {
        requireProgramArtifact(program, "execute");
        try {
            JajaCodeInterpreter.DebugSession session =
                    new JajaCodeInterpreter().startDebug(program, outputListener);
            session.runToCompletion();
            return new ProgramExecutionResult(String.valueOf(session.result()), session.programMemory());
        } catch (RuntimeException e) {
            if (e instanceof CancellationException) throw e;
            throw new MiniJajaException("Execution failed: " + e.getMessage());
        }
    }

    public record ProgramExecutionResult(String output, Memory.Snapshot memory) { }

    public String inspectJajaCode(JajaCodeProgram program) throws MiniJajaException {
        requireProgramArtifact(program, "inspect");
        StringBuilder text = new StringBuilder();
        if (program.classes().size() > 1) {
            for (var definition : program.classes()) {
                text.append("class ").append(definition.name()).append(System.lineSeparator());
            }
        }
        return text.append("Generated JajaCode:").append(System.lineSeparator()).append(program).toString();
    }

    /** Compiles and evaluates one standalone arithmetic/logical expression. */
    public String evaluateExpression(String expression) throws MiniJajaException {
        if (expression != null && startsWithClassDeclaration(expression)) {
            throw new MiniJajaException(
                    "Evaluate Expression accepts a standalone expression, not a full MiniJaja program. "
                            + "Use Compile, then Run Compiled Program or Show JajaCode."
            );
        }
        if (expression == null || expression.isBlank()) {
            throw new MiniJajaException("Enter an arithmetic or logical expression first.");
        }
        try {
            JajaCodeProgram program = new MiniJajaExpressionCompiler().compile(expression);
            Object result = new JajaCodeInterpreter().execute(program);
            return "Generated JajaCode:" + System.lineSeparator()
                    + program + System.lineSeparator()
                    + "Result: " + result;
        } catch (ParseException | TokenMgrError e) {
            throw new MiniJajaException("Expression syntax error: " + e.getMessage());
        } catch (RuntimeException e) {
            throw new MiniJajaException("JajaCode execution failed: " + e.getMessage());
        }
    }

    private static boolean startsWithClassDeclaration(String source) {
        int index = 0;
        while (index < source.length()) {
            while (index < source.length() && Character.isWhitespace(source.charAt(index))) {
                index++;
            }
            if (source.startsWith("//", index)) {
                int lineEnd = source.indexOf('\n', index + 2);
                index = lineEnd < 0 ? source.length() : lineEnd + 1;
            } else if (source.startsWith("/*", index)) {
                int commentEnd = source.indexOf("*/", index + 2);
                if (commentEnd < 0) return false;
                index = commentEnd + 2;
            } else {
                break;
            }
        }
        return source.startsWith("class", index)
                && (index + 5 == source.length()
                || !Character.isJavaIdentifierPart(source.charAt(index + 5)));
    }

    private static void requireProgramArtifact(JajaCodeProgram program, String action)
            throws MiniJajaException {
        if (program == null) {
            throw new MiniJajaException("Compile a full MiniJaja program before you " + action + " it.");
        }
        if (program.kind() != JajaCodeProgram.Kind.PROGRAM) {
            String participle = action.equals("execute") ? "run" : "inspected";
            throw new MiniJajaException(
                    "Only a compiled full MiniJaja program can be " + participle + " here.");
        }
    }
}
