package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import fr.ufrst.mlinfo.gl.amohamm2.parser.*;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

import static fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeInstruction.Opcode;

/** Compiles MiniJaja literal/operator expressions to the JajaCode VM subset. */
public final class MiniJajaExpressionCompiler {

    public JajaCodeProgram compile(String expression) throws ParseException {
        SimpleNode ast = new MiniJajaParser(new StringReader(expression)).parse();
        return compile(ast);
    }

    public JajaCodeProgram compile(SimpleNode expressionRoot) {
        List<JajaCodeInstruction> instructions = new ArrayList<>();
        emit(expressionRoot, instructions);
        instructions.add(JajaCodeInstruction.of(Opcode.JCSTOP));
        return new JajaCodeProgram(instructions);
    }

    private static void emit(SimpleNode node, List<JajaCodeInstruction> instructions) {
        if (node instanceof ASTparse) {
            emit(child(node, 0), instructions);
        } else if (node instanceof ASTNbre) {
            instructions.add(JajaCodeInstruction.push(node.jjtGetValue()));
        } else if (node instanceof ASTVrai) {
            instructions.add(JajaCodeInstruction.push(Boolean.TRUE));
        } else if (node instanceof ASTFaux) {
            instructions.add(JajaCodeInstruction.push(Boolean.FALSE));
        } else if (node instanceof ASTPlus) {
            emitBinary(node, instructions, Opcode.ADD);
        } else if (node instanceof ASTMoins) {
            emitBinary(node, instructions, Opcode.SUB);
        } else if (node instanceof ASTMult) {
            emitBinary(node, instructions, Opcode.MUL);
        } else if (node instanceof ASTDiv) {
            emitBinary(node, instructions, Opcode.DIV);
        } else if (node instanceof ASTEqual) {
            emitBinary(node, instructions, Opcode.CMP);
        } else if (node instanceof ASTGreaterThan) {
            emitBinary(node, instructions, Opcode.SUP);
        } else if (node instanceof ASTEt) {
            emitBinary(node, instructions, Opcode.AND);
        } else if (node instanceof ASTOu) {
            emitBinary(node, instructions, Opcode.OR);
        } else if (node instanceof ASTMoinsUnaire) {
            emit(child(node, 0), instructions);
            instructions.add(JajaCodeInstruction.of(Opcode.NEG));
        } else if (node instanceof ASTNon) {
            emit(child(node, 0), instructions);
            instructions.add(JajaCodeInstruction.of(Opcode.NOT));
        } else if (node.jjtGetNumChildren() == 1) {
            // JJTree omits the grammar's #void precedence nodes.
            emit(child(node, 0), instructions);
        } else {
            throw new UnsupportedOperationException("Expression node '"
                    + node.getClass().getSimpleName() + "' is outside the arithmetic/logical subset");
        }
    }

    private static void emitBinary(SimpleNode node, List<JajaCodeInstruction> instructions, Opcode opcode) {
        emit(child(node, 0), instructions);
        emit(child(node, 1), instructions);
        instructions.add(JajaCodeInstruction.of(opcode));
    }

    private static SimpleNode child(SimpleNode node, int index) {
        return (SimpleNode) node.jjtGetChild(index);
    }
}
