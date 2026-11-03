
package fr.ufrst.mlinfo.gl.amohamm2.parser;

public class ASTChaine extends SimpleNode {

    public ASTChaine(int id) {
        super(id);
    }

    public ASTChaine(MiniJajaParser p, int id) {
        super(p, id);
    }

    @Override
    public Object evaluate() {
        return jjtGetValue();
    }
}
