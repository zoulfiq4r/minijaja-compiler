package fr.ufrst.mlinfo.gl.amohamm2.gui;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.UndeclaredVariableException;
import fr.ufrst.mlinfo.gl.amohamm2.parser.ASTIdent;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Memory;
import fr.ufrst.mlinfo.gl.amohamm2.memory.MemoryEvaluator;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.MemoryException;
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
           SimpleNode tree = new MiniJajaParser(new StringReader(this.sourceCode)).parse();
            String undeclared = findIdentifier(tree);
            if (undeclared != null) {
              throw new MiniJajaException("Program error: "
                + new UndeclaredVariableException(undeclared).getMessage());
            }
                compiled = tree;
        } catch (ParseException | TokenMgrError e) {
            // Check if the expression contains undeclared variables (like "y + 10")
            try {
                validateMemoryProgram(this.sourceCode);
                isMemoryProgram = true;
            } catch (MemoryException me) {
                throw new MiniJajaException("Program error: " + me.getMessage());
            } catch (Exception ignored) {
                throw new MiniJajaException("Syntax error: " + e.getMessage());
            }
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
    }
    private static String findIdentifier(SimpleNode node) {
    if (node instanceof ASTIdent) return ((ASTIdent) node).getName();
    for (int i = 0; i < node.jjtGetNumChildren(); i++) {
        String found = findIdentifier((SimpleNode) node.jjtGetChild(i));
        if (found != null) return found;
    }
    return null;
}
}
