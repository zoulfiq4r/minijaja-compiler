
package fr.ufrst.mlinfo.gl.amohamm2.parser;

public class ASTInstrs extends SimpleNode {

    public ASTInstrs(int id) {
        super(id);
    }

    public ASTInstrs(MiniJajaParser p, int id) {
        super(p, id);
    }

    @Override
    public Object evaluate() {
        StringBuilder output = new StringBuilder();

        for (int i = 0; i < jjtGetNumChildren(); i++) {
            Object result = ((SimpleNode) jjtGetChild(i)).evaluate();

            if (result != null) {
                output.append(result);
            }
        }

        return output.toString();
    }
}
