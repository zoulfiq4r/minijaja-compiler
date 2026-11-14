package fr.ufrst.mlinfo.gl.amohamm2.parser;

/** Base class for JJTree nodes with the legacy evaluation convenience method. */
public abstract class EvaluableNode {
    public abstract Object jjtAccept(MiniJajaParserVisitor visitor, Object data);

    public final Object evaluate() {
        return jjtAccept(new MiniJajaInterpreter(), null);
    }
}
