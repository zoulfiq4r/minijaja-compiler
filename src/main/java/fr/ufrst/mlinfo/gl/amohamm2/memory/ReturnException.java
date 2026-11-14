package fr.ufrst.mlinfo.gl.amohamm2.memory;

/**
 * Transfers a return value from a method body to its caller.
 */
public final class ReturnException extends RuntimeException {
    private final Object value;

    public ReturnException(Object value) {
        super(null, null, false, false);
        this.value = value;
    }

    public Object getValue() {
        return value;
    }
}
