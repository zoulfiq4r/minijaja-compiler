package fr.ufrst.mlinfo.gl.amohamm2.ast;

import fr.ufrst.mlinfo.gl.amohamm2.interpreter.MiniJajaInterpreter;
import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParserVisitor;

/** Base class for generated AST nodes with the legacy evaluation convenience method. */
public abstract class EvaluableNode {
    public abstract Object jjtAccept(MiniJajaParserVisitor visitor, Object data);

    public final Object evaluate() {
        return jjtAccept(new MiniJajaInterpreter(), null);
    }
}
