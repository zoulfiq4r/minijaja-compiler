package fr.ufrst.mlinfo.gl.amohamm2.gui;

public class MiniJajaException extends Exception {
    private final int line;
    private final int column;
    private final String sourceName;

    public MiniJajaException(String message) {
        this(message, 0, 0);
    }

    public MiniJajaException(String message, int line, int column) {
        this(message, line, column, null);
    }

    public MiniJajaException(String message, int line, int column, String sourceName) {
        super(message);
        this.line = line;
        this.column = column;
        this.sourceName = sourceName;
    }

    public int line() { return line; }
    public int column() { return column; }
    public String sourceName() { return sourceName; }
}
