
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

public class MiniJajaService {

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
            throw new MiniJajaException(
                "Syntax error: " + e.getMessage()
                        + " Compile expects a complete class-wrapped MiniJaja program; "
                        + "use Evaluate Expression for standalone arithmetic or logical input."
            );
        } catch (MiniJajaSemanticException e) {
            throw new MiniJajaException("Semantic error: " + e.getMessage());
        }
    }

    public String executeCompiledProgram(JajaCodeProgram program) throws MiniJajaException {
        return executeCompiledProgramWithSnapshot(program).output();
    }

    public ProgramExecutionResult executeCompiledProgramWithSnapshot(JajaCodeProgram program)
            throws MiniJajaException {
        requireProgramArtifact(program, "execute");
        try {
            JajaCodeInterpreter.DebugSession session = new JajaCodeInterpreter().startDebug(program);
            while (!session.isCompleted()) session.step();
            return new ProgramExecutionResult(String.valueOf(session.result()), session.snapshot().memory());
        } catch (RuntimeException e) {
            throw new MiniJajaException("Execution failed: " + e.getMessage());
        }
    }

    public record ProgramExecutionResult(String output, Memory.Snapshot memory) { }

    public String inspectJajaCode(JajaCodeProgram program) throws MiniJajaException {
        requireProgramArtifact(program, "inspect");
        return "Generated JajaCode:" + System.lineSeparator() + program;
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
