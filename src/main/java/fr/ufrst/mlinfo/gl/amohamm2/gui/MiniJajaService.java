
package fr.ufrst.mlinfo.gl.amohamm2.gui;

import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import fr.ufrst.mlinfo.gl.amohamm2.parser.ParseException;
import fr.ufrst.mlinfo.gl.amohamm2.parser.SimpleNode;
import fr.ufrst.mlinfo.gl.amohamm2.parser.TokenMgrError;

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

    public void compile(String source) throws MiniJajaException {
        compiled = null;

        if (source == null || source.isBlank()) {
            throw new MiniJajaException(
                "There is no program to compile."
            );
        }

        try {
            compiled = new MiniJajaParser(
                new StringReader(source)
            ).parseProgram();

        } catch (ParseException | TokenMgrError e) {
            throw new MiniJajaException(
                "Syntax error: " + e.getMessage()
            );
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
}
