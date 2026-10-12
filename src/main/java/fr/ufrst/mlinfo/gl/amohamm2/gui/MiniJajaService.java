package fr.ufrst.mlinfo.gl.amohamm2.gui;

import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import fr.ufrst.mlinfo.gl.amohamm2.parser.ParseException;
import fr.ufrst.mlinfo.gl.amohamm2.parser.SimpleNode;
import fr.ufrst.mlinfo.gl.amohamm2.parser.Token;
import fr.ufrst.mlinfo.gl.amohamm2.parser.TokenMgrError;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MiniJajaService {
    private SimpleNode compiled;

    public String load(Path file) throws MiniJajaException {
        try {
            compiled = null;
            return Files.readString(file);
        } catch (IOException e) {
            throw new MiniJajaException("Could not load the file: " + e.getMessage());
        }
    }

    public void compile(String source) throws MiniJajaException {
        compiled = null;
        if (source == null || source.isBlank()) {
            throw new MiniJajaException("There is no program to compile.");
        }
        try {
            compiled = new MiniJajaParser(new StringReader(source)).parse();
        } catch (TokenMgrError e) {
            int[] pos = lexicalPosition(e.getMessage());
            throw new MiniJajaException(MiniJajaException.Kind.UNKNOWN_INSTRUCTION,
                    "Unknown instruction at line " + pos[0] + ", column " + pos[1] + ".",
                    pos[0], pos[1]);
        } catch (ParseException e) {
            Token t = (e.currentToken != null) ? e.currentToken.next : null;
            if (t == null) {
                throw new MiniJajaException("Malformed instruction.");
            }
            String found = (t.kind == 0) ? "end of program" : "'" + t.image + "'";
            throw new MiniJajaException(MiniJajaException.Kind.MALFORMED_INSTRUCTION,
                    "Malformed instruction at line " + t.beginLine + ", column " + t.beginColumn
                            + ": unexpected " + found + ".",
                    t.beginLine, t.beginColumn);
        }
    }

    public String execute() throws MiniJajaException {
        if (compiled == null) {
            throw new MiniJajaException("Compile a program before executing it.");
        }
        try {
            return String.valueOf(compiled.evaluate());
        } catch (RuntimeException e) {
            throw new MiniJajaException("Execution failed: " + e.getMessage());
        }
    }

    private static int[] lexicalPosition(String message) {
        Matcher m = Pattern.compile("line (\\d+), column (\\d+)").matcher(message);
        return m.find()
                ? new int[] { Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)) }
                : new int[] { -1, -1 };
    }
}
