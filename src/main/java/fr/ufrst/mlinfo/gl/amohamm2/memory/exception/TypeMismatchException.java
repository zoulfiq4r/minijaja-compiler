package fr.ufrst.mlinfo.gl.amohamm2.memory.exception;

/**
 * Thrown when an assigned or declared value does not match the expected type.
 */
public class TypeMismatchException extends MemoryException {
    public TypeMismatchException(String identifier, String expectedType, String actualType) {
        super("Type mismatch for variable '" + identifier + "': expected " + expectedType + " but received " + actualType);
    }

    public TypeMismatchException(String message) {
        super(message);
    }
}
