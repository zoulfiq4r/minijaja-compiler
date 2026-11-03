
package fr.ufrst.mlinfo.gl.amohamm2.parser;

public class ASTEcrire extends SimpleNode {

    public ASTEcrire(int id) {
        super(id);
    }

    public ASTEcrire(MiniJajaParser p, int id) {
        super(p, id);
    }

    @Override
    public Object evaluate() {
        Object value =
            ((SimpleNode) jjtGetChild(0)).evaluate();

        return String.valueOf(value);
    }
}
