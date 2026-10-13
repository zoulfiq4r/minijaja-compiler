package fr.ufrst.mlinfo.gl.amohamm2.parser;

public class ASTFalse extends SimpleNode {
    public ASTFalse(int id) {
        super(id);
    }

    public ASTFalse(MiniJajaParser p, int id) {
        super(p, id);
    }

    @Override
    public int evaluate() {
        return 0;
    }

    @Override
    public boolean evaluateBoolean() {
        return false;
    }
}
