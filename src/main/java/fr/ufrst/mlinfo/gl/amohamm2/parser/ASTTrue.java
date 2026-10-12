package fr.ufrst.mlinfo.gl.amohamm2.parser;

public class ASTTrue extends SimpleNode {
    public ASTTrue(int id) {
        super(id);
    }

    public ASTTrue(MiniJajaParser p, int id) {
        super(p, id);
    }

    @Override
    public int evaluate() {
        return 1;
    }

    @Override
    public boolean evaluateBoolean() {
        return true;
    }
}
