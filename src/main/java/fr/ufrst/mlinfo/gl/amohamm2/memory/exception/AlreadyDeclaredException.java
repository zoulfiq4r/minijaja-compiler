package fr.ufrst.mlinfo.gl.amohamm2.memory.exception;

/**
 * Thrown when attempting to declare a variable that is already declared in the same scope.
 */
public class AlreadyDeclaredException extends MemoryException {
    public AlreadyDeclaredException(String identifier) {
        super("Variable '" + identifier + "' is already declared in the current scope");
    }
}
