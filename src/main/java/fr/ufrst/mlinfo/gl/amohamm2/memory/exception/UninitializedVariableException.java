package fr.ufrst.mlinfo.gl.amohamm2.memory.exception;

/**
 * Thrown when trying to read the value of a variable that hasn't been initialized yet.
 */
public class UninitializedVariableException extends MemoryException {
    public UninitializedVariableException(String identifier) {
        super("Variable '" + identifier + "' has not been initialized");
    }
}
