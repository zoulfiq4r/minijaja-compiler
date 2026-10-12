package fr.ufrst.mlinfo.gl.amohamm2.parser;

public class ASTOr extends SimpleNode {
    public ASTOr(int id) {
        super(id);
    }

    public ASTOr(MiniJajaParser p, int id) {
        super(p, id);
    }

    @Override
    public int evaluate() {
        int leftVal = ((SimpleNode) jjtGetChild(0)).evaluate();
        int rightVal = ((SimpleNode) jjtGetChild(1)).evaluate();
        return (leftVal != 0 || rightVal != 0) ? 1 : 0;
    }

    @Override
    public boolean evaluateBoolean() {
        return evaluate() != 0;
    }
}
