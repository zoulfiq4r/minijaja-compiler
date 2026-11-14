package fr.ufrst.mlinfo.gl.amohamm2.memory.exception;

/**
 * Base exception for all memory-related operations in MiniJaja.
 */
public class MemoryException extends RuntimeException {
    public MemoryException(String message) {
        super(message);
    }

    public MemoryException(String message, Throwable cause) {
        super(message, cause);
    }
}
