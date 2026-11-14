package fr.ufrst.mlinfo.gl.amohamm2.memory.exception;

/**
 * Thrown when attempting to access or modify a variable that has not been declared.
 */
public class UndeclaredVariableException extends MemoryException {
    public UndeclaredVariableException(String identifier) {
        super("Variable '" + identifier + "' is not declared in current memory scope");
    }
}
