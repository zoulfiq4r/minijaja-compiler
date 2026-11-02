
package fr.ufrst.mlinfo.gl.amohamm2.parser;

public class ASTSi extends SimpleNode {

    public ASTSi(int id) {
        super(id);
    }

    public ASTSi(MiniJajaParser p, int id) {
        super(p, id);
    }

    @Override
    public Object evaluate() {
        Object condition =
            ((SimpleNode) jjtGetChild(0)).evaluate();

        if (!(condition instanceof Boolean)) {
            throw new RuntimeException(
                "Type error: 'if' requires a boolean condition"
            );
        }

        if ((Boolean) condition) {
            return ((SimpleNode) jjtGetChild(1)).evaluate();
        }

        // The third child is the optional else block.
        if (jjtGetNumChildren() > 2) {
            return ((SimpleNode) jjtGetChild(2)).evaluate();
        }

        return "";
    }
}
