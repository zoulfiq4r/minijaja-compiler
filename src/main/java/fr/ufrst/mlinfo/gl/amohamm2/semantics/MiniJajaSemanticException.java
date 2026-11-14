package fr.ufrst.mlinfo.gl.amohamm2.semantics;

/** Raised when a syntactically valid MiniJaja program violates language rules. */
public class MiniJajaSemanticException extends Exception {
    public MiniJajaSemanticException(String message) {
        super(message);
    }
}
