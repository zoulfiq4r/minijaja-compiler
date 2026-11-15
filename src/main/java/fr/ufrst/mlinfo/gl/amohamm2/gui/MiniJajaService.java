
package fr.ufrst.mlinfo.gl.amohamm2.gui;

import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaSemanticChecker;
import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaSemanticException;
import fr.ufrst.mlinfo.gl.amohamm2.parser.ParseException;
import fr.ufrst.mlinfo.gl.amohamm2.parser.SimpleNode;
import fr.ufrst.mlinfo.gl.amohamm2.parser.TokenMgrError;
import fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeInterpreter;
import fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeProgram;
import fr.ufrst.mlinfo.gl.amohamm2.jajacode.MiniJajaExpressionCompiler;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;

public class MiniJajaService {

    private SimpleNode compiled;

    public String load(Path file) throws MiniJajaException {
        try {
            compiled = null;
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
            throw new MiniJajaException(
                "Could not save the file: " + e.getMessage()
            );
        }
    }

    public void compile(String source) throws MiniJajaException {
        compiled = null;

        if (source == null || source.isBlank()) {
            throw new MiniJajaException(
                "There is no program to compile."
            );
        }

        try {
            SimpleNode parsed = new MiniJajaParser(
                new StringReader(source)
            ).parseProgram();
            MiniJajaSemanticChecker.check(parsed);
            compiled = parsed;

        } catch (ParseException | TokenMgrError e) {
            throw new MiniJajaException(
                "Syntax error: " + e.getMessage()
            );
        } catch (MiniJajaSemanticException e) {
            throw new MiniJajaException("Semantic error: " + e.getMessage());
        }
    }

    public String execute() throws MiniJajaException {
        if (compiled == null) {
            throw new MiniJajaException(
                "Compile a program before executing it."
            );
        }

        try {
            return String.valueOf(compiled.evaluate());

        } catch (RuntimeException e) {
            throw new MiniJajaException(
                "Execution failed: " + e.getMessage()
            );
        }
    }

    /** Compiles and runs one arithmetic/logical expression through the JajaCode VM. */
    public String runJajaCodeExpression(String expression) throws MiniJajaException {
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
}
