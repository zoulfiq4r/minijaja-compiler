package fr.ufrst.mlinfo.gl.amohamm2.parser;

public class ASTAnd extends SimpleNode {
    public ASTAnd(int id) {
        super(id);
    }

    public ASTAnd(MiniJajaParser p, int id) {
        super(p, id);
    }

    @Override
    public int evaluate() {
        int leftVal = ((SimpleNode) jjtGetChild(0)).evaluate();
        int rightVal = ((SimpleNode) jjtGetChild(1)).evaluate();
        return (leftVal != 0 && rightVal != 0) ? 1 : 0;
    }

    @Override
    public boolean evaluateBoolean() {
        return evaluate() != 0;
    }
}
