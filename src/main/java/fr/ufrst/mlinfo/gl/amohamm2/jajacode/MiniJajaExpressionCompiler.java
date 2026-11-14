package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import fr.ufrst.mlinfo.gl.amohamm2.parser.ParseException;
import fr.ufrst.mlinfo.gl.amohamm2.parser.SimpleNode;

/** Backward-compatible expression facade over the visitor-based MiniJaja compiler. */
public final class MiniJajaExpressionCompiler {
    private final MiniJajaCompiler compiler = new MiniJajaCompiler();

    public JajaCodeProgram compile(String expression) throws ParseException {
        return compiler.compileExpression(expression);
    }

    public JajaCodeProgram compile(SimpleNode expressionRoot) {
        return compiler.compileExpression(expressionRoot);
    }
}
