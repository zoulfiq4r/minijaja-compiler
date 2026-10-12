package fr.ufrst.mlinfo.gl.amohamm2.gui;

import fr.ufrst.mlinfo.gl.amohamm2.memory.Memory;
import fr.ufrst.mlinfo.gl.amohamm2.memory.MemoryEvaluator;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.MemoryException;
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
    private String sourceCode;
    private boolean isMemoryProgram;

    public String load(Path file) throws MiniJajaException {
        try {
            compiled = null;
            isMemoryProgram = false;
            sourceCode = null;
            return Files.readString(file);
        } catch (IOException e) {
            throw new MiniJajaException("Could not load the file: " + e.getMessage());
        }
    }

    public void compile(String source) throws MiniJajaException {
        compiled = null;
        isMemoryProgram = false;
        sourceCode = null;

        if (source == null || source.isBlank()) {
            throw new MiniJajaException("There is no program to compile.");
        }

        this.sourceCode = source.trim();

        // If the program contains declarations, assignments, print statements, or multiple lines
        if (isProgram(this.sourceCode)) {
            try {
                validateMemoryProgram(this.sourceCode);
                isMemoryProgram = true;
                return;
            } catch (MemoryException me) {
                throw new MiniJajaException("Program error: " + me.getMessage());
            } catch (Exception ex) {
                throw new MiniJajaException("Program error: " + ex.getMessage());
            }
        }

        // Otherwise attempt pure AST expression parse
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
        if (compiled == null && !isMemoryProgram) {
            throw new MiniJajaException("Compile a program before executing it.");
        }
        try {
            if (isMemoryProgram) {
                return executeMemoryProgram(sourceCode);
            } else {
                return String.valueOf(compiled.evaluate());
            }
        } catch (RuntimeException e) {
            throw new MiniJajaException("Execution failed: " + e.getMessage());
        }
    }

    private boolean isProgram(String code) {
        String trimmed = code.trim();
        return trimmed.startsWith("int ") ||
               trimmed.startsWith("boolean ") ||
               trimmed.startsWith("final ") ||
               trimmed.startsWith("cst ") ||
               trimmed.startsWith("print(") ||
               trimmed.startsWith("print ") ||
               trimmed.startsWith("println(") ||
               trimmed.startsWith("write(") ||
               trimmed.startsWith("writeln(") ||
               trimmed.contains(";") ||
               trimmed.contains("\n") ||
               (trimmed.contains("=") && !trimmed.contains("=="));
    }

    private void validateMemoryProgram(String code) {
        Memory mem = new Memory();
        String[] parts = code.split("[;\\n]+");
        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) continue;
            MemoryEvaluator.execute(trimmed, mem);
        }
    }

    private String executeMemoryProgram(String code) {
        Memory mem = new Memory();
        String[] parts = code.split("[;\\n]+");
        Object lastExprResult = null;

        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) continue;

            if (isStatement(trimmed)) {
                MemoryEvaluator.execute(trimmed, mem);
            } else {
                lastExprResult = MemoryEvaluator.evaluate(trimmed, mem);
            }
        }

        // If print(...) statements were executed, only display printed results (like real compilers)
        if (!mem.getOutputLog().isEmpty()) {
            return mem.getPrintedOutput();
        }

        // Fallback for expressions without explicit print statement
        if (lastExprResult != null) {
            return String.valueOf(lastExprResult);
        }

        return "Program executed successfully.";
    }

    private boolean isStatement(String trimmed) {
        return trimmed.startsWith("int ") ||
               trimmed.startsWith("boolean ") ||
               trimmed.startsWith("final ") ||
               trimmed.startsWith("cst ") ||
               trimmed.startsWith("print(") ||
               trimmed.startsWith("print ") ||
               trimmed.startsWith("println(") ||
               trimmed.startsWith("write(") ||
               trimmed.startsWith("writeln(") ||
               (trimmed.contains("=") && !trimmed.contains("=="));
    private static int[] lexicalPosition(String message) {
        Matcher m = Pattern.compile("line (\\d+), column (\\d+)").matcher(message);
        return m.find()
                ? new int[] { Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)) }
                : new int[] { -1, -1 };
    }
}
