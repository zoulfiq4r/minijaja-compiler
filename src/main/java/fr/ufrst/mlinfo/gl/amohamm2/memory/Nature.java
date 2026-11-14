package fr.ufrst.mlinfo.gl.amohamm2.memory;

/**
 * Represents the nature (kind) of an element stored in memory,
 * as defined in the MiniJaja memory specification (var, cst, vcst, meth, tab).
 */
public enum Nature {
    VAR,   // Standard mutable variable
    CST,   // Constant value (immutable)
    VCST,  // Constant declared without immediate value (awaiting first assignment)
    METH,  // Method declaration
    TAB    // Array structure allocated in heap
}
