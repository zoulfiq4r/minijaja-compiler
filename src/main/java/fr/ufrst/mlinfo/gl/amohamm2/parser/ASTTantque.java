
package fr.ufrst.mlinfo.gl.amohamm2.parser;

public class ASTTantque extends SimpleNode {

    public ASTTantque(int id) {
        super(id);
    }

    public ASTTantque(MiniJajaParser p, int id) {
        super(p, id);
    }

    @Override
    public Object evaluate() {
        StringBuilder output = new StringBuilder();

        while (true) {
            Object condition =
                ((SimpleNode) jjtGetChild(0)).evaluate();

            if (!(condition instanceof Boolean)) {
                throw new RuntimeException(
                    "Type error: 'while' requires a boolean condition"
                );
            }

            if (!(Boolean) condition) {
                break;
            }

            Object result =
                ((SimpleNode) jjtGetChild(1)).evaluate();

            if (result != null) {
                output.append(result);
            }
        }

        return output.toString();
    }
}
