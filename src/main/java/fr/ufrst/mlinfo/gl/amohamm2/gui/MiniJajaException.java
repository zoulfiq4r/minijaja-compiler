package fr.ufrst.mlinfo.gl.amohamm2.gui;

public class MiniJajaException extends Exception {
    private final int line;
    private final int column;

    public MiniJajaException(String message) {
        this(message, -1, -1);
    }

    public MiniJajaException(String message, int line, int column) {
        super(message);
        this.line = line;
        this.column = column;
    }

    public boolean hasPosition() {
        return line > 0 && column > 0;
    }

    public int getLine() {
        return line;
    }

    public int getColumn() {
        return column;
    }
}