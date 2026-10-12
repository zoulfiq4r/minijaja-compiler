package fr.ufrst.mlinfo.gl.amohamm2.gui;

public class MiniJajaException extends Exception {
    public enum Kind { UNKNOWN_INSTRUCTION, MALFORMED_INSTRUCTION, OTHER }

    private final Kind kind;
    private final int line;
    private final int column;

    public MiniJajaException(String message) {
        this(Kind.OTHER, message, -1, -1);
    }

    public MiniJajaException(Kind kind, String message, int line, int column) {
        super(message);
        this.kind = kind;
        this.line = line;
        this.column = column;
    }

    public Kind getKind() { return kind; }
    public int getLine() { return line; }
    public int getColumn() { return column; }
    public boolean hasPosition() { return line > 0; }
}
