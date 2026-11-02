
package fr.ufrst.mlinfo.gl.amohamm2.parser;

public class ASTEcrireln extends SimpleNode {

    public ASTEcrireln(int id) {
        super(id);
    }

    public ASTEcrireln(MiniJajaParser p, int id) {
        super(p, id);
    }

    @Override
    public Object evaluate() {
        Object value =
            ((SimpleNode) jjtGetChild(0)).evaluate();

        return String.valueOf(value) + System.lineSeparator();
    }
}
