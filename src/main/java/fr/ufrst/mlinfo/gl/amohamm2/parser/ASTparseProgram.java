
package fr.ufrst.mlinfo.gl.amohamm2.parser;

public class ASTparseProgram extends SimpleNode {

    public ASTparseProgram(int id) {
        super(id);
    }

    public ASTparseProgram(MiniJajaParser p, int id) {
        super(p, id);
    }

    @Override
    public Object evaluate() {
        return ((SimpleNode) jjtGetChild(0)).evaluate();
    }
}
