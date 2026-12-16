package fr.ufrst.mlinfo.gl.amohamm2.semantics;

/** Raised when a syntactically valid MiniJaja program violates language rules. */
public class MiniJajaSemanticException extends Exception {
    private final int line;
    private final int column;

    public MiniJajaSemanticException(String message) {
        this(message, 0, 0);
    }

    public MiniJajaSemanticException(String message, int line, int column) {
        super(message);
        this.line = line;
        this.column = column;
    }

    public int line() { return line; }
    public int column() { return column; }
}
