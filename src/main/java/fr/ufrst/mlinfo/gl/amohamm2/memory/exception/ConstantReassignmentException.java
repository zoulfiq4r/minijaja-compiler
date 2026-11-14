package fr.ufrst.mlinfo.gl.amohamm2.memory.exception;

/**
 * Thrown when trying to reassign or modify a constant value.
 */
public class ConstantReassignmentException extends MemoryException {
    public ConstantReassignmentException(String identifier) {
        super("Cannot modify constant '" + identifier + "'");
    }
}
