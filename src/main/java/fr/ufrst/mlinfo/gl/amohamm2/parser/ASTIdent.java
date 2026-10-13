package fr.ufrst.mlinfo.gl.amohamm2.parser;

public class ASTIdent extends SimpleNode {
    public ASTIdent(int id) { super(id); }
    public ASTIdent(MiniJajaParser p, int id) { super(p, id); }

    public String getName() { return (String) jjtGetValue(); }

    @Override
    public int evaluate() {
        Object v = EvalContext.get().getVal(getName());
        if (v instanceof Boolean) return ((Boolean) v) ? 1 : 0;
        return (Integer) v;
    }
}
