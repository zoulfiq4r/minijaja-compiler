package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import fr.ufrst.mlinfo.gl.amohamm2.ast.AstSupport;
import fr.ufrst.mlinfo.gl.amohamm2.ast.ProjectFields;
import fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeInstruction.Opcode;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Nature;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Type;
import fr.ufrst.mlinfo.gl.amohamm2.parser.*;
import fr.ufrst.mlinfo.gl.amohamm2.semantics.MiniJajaSemanticChecker;
import fr.ufrst.mlinfo.gl.amohamm2.semantics.MiniJajaSemanticException;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

/** Visitor that compiles MiniJaja AST nodes to executable JajaCode. */
public final class MiniJajaCompiler implements MiniJajaParserVisitor {
    private ProjectFields projectFields = new ProjectFields(List.of());
    private final List<Emission> emissions = new ArrayList<>();
    private final List<JajaCodeProgram.ClassDefinition> classDefinitions = new ArrayList<>();
    private Label methodExit;
    private int mainEntryAddress = -1;
    private int mainCleanupAddress = -1;
    private int nextLabel;

    /** Parses, checks, and compiles a complete class program. */
    public JajaCodeProgram compile(String source) throws ParseException, MiniJajaSemanticException {
        return compile(new MiniJajaParser(new StringReader(source)).parseProgram());
    }

    /** Compiles a parsed complete class program. */
    public JajaCodeProgram compile(SimpleNode root) throws MiniJajaSemanticException {
        reset();
        MiniJajaSemanticChecker.check(root);
        root.jjtAccept(this, CompilationMode.PROGRAM);
        return resolve(JajaCodeProgram.Kind.PROGRAM);
    }

    /** Compiles the legacy standalone-expression entry point through the same visitor. */
    public JajaCodeProgram compileExpression(String expression) throws ParseException {
        return compileExpression(new MiniJajaParser(new StringReader(expression)).parse());
    }

    /** Compiles a parsed standalone expression without requiring a class program. */
    public JajaCodeProgram compileExpression(SimpleNode expressionRoot) {
        reset();
        expressionRoot.jjtAccept(this, CompilationMode.EXPRESSION);
        emit(Opcode.JCSTOP);
        return resolve(JajaCodeProgram.Kind.EXPRESSION);
    }

    private void reset() {
        projectFields = new ProjectFields(List.of());
        emissions.clear();
        classDefinitions.clear();
        methodExit = null;
        mainEntryAddress = -1;
        mainCleanupAddress = -1;
        nextLabel = 0;
    }

    private void emit(Opcode opcode, Object... operands) {
        emissions.add(new Emission(opcode, operands));
    }

    private Label label(String description) {
        return new Label(description + "_" + nextLabel++);
    }

    private void mark(Label label) {
        if (label.position >= 0) throw new IllegalStateException("Label marked twice: " + label.description);
        label.position = emissions.size();
    }

    private JajaCodeProgram resolve(JajaCodeProgram.Kind kind) {
        List<JajaCodeInstruction> instructions = new ArrayList<>(emissions.size());
        for (Emission emission : emissions) {
            Object[] operands = new Object[emission.operands.length];
            for (int index = 0; index < operands.length; index++) {
                Object operand = emission.operands[index];
                if (operand instanceof Label label) {
                    if (label.position < 0 || label.position >= emissions.size()) {
                        throw new IllegalStateException("Invalid label target: " + label.description);
                    }
                    operands[index] = label.position + 1; // JajaCode addresses are one-based.
                } else {
                    operands[index] = operand;
                }
            }
            instructions.add(JajaCodeInstruction.withOperands(emission.opcode, operands));
        }
        return kind == JajaCodeProgram.Kind.PROGRAM
                ? new JajaCodeProgram(instructions, kind, classDefinitions, mainEntryAddress, mainCleanupAddress)
                : new JajaCodeProgram(instructions, kind);
    }

    private static CompilationMode mode(Object data) {
        return data instanceof CompilationMode mode ? mode : CompilationMode.PROGRAM;
    }

    private void compile(SimpleNode node, CompilationMode mode) {
        node.jjtAccept(this, mode);
    }

    private void compileArguments(SimpleNode argumentList, CompilationMode mode) {
        for (SimpleNode argument : AstSupport.listItems(argumentList)) compile(argument, mode);
    }

    private void compileCall(SimpleNode node, CompilationMode mode, boolean discardResult) {
        String name = AstSupport.identifier(AstSupport.child(node, 0));
        List<SimpleNode> arguments = AstSupport.listItems(AstSupport.child(node, 1));
        for (SimpleNode argument : arguments) compile(argument, mode);
        emit(Opcode.INVOKE, name);
        emitDeclarationCleanup(arguments.size());
        if (discardResult) emit(Opcode.POP);
    }

    // Each pair preserves the result on top and removes the cell immediately below it.
    private void emitDeclarationCleanup(int declarationCount) {
        for (int index = 0; index < declarationCount; index++) {
            emit(Opcode.SWAP);
            emit(Opcode.POP);
        }
    }

    @Override public Object visit(SimpleNode node, Object data) {
        for (int index = 0; index < node.jjtGetNumChildren(); index++) compile(AstSupport.child(node, index), mode(data));
        return null;
    }
    @Override public Object visit(ASTparse node, Object data) { compile(AstSupport.child(node, 0), mode(data)); return null; }
    @Override public Object visit(ASTparseProgram node, Object data) {
        List<SimpleNode> classes = new ArrayList<>();
        for (int i = 0; i < node.jjtGetNumChildren(); i++) classes.add(AstSupport.child(node, i));
        compileProject(classes);
        return null;
    }
    @Override public Object visit(ASTparseClasse node, Object data) {
        compile(AstSupport.child(node, 0), CompilationMode.PROGRAM);
        return null;
    }

    @Override public Object visit(ASTClasse node, Object data) {
        compileProject(List.of(node));
        return null;
    }

    private void compileProject(List<SimpleNode> classes) {
        for (SimpleNode classNode : classes) {
            classDefinitions.add(classDefinition(classNode, AstSupport.listItems(AstSupport.child(classNode, 1))));
        }
        projectFields = new ProjectFields(classes);
        List<SimpleNode> declarations = AstSupport.programDeclarations(classes);
        emit(Opcode.INIT);
        for (SimpleNode declaration : declarations) compile(declaration, CompilationMode.PROGRAM);
        // Only the first source supplies the entry point.
        compile(AstSupport.child(classes.getFirst(), 2), CompilationMode.PROGRAM);
        emitDeclarationCleanup(declarations.size());
        emit(Opcode.POP);
        emit(Opcode.JCSTOP);
    }

    private static JajaCodeProgram.ClassDefinition classDefinition(SimpleNode classNode,
                                                                    List<SimpleNode> declarations) {
        List<String> fields = new ArrayList<>();
        List<String> methods = new ArrayList<>();
        for (SimpleNode declaration : declarations) {
            if (declaration instanceof ASTMethode) methods.add(AstSupport.identifier(AstSupport.child(declaration, 1)));
            else fields.add(AstSupport.identifier(AstSupport.child(declaration, 1)));
        }
        return new JajaCodeProgram.ClassDefinition(AstSupport.identifier(AstSupport.child(classNode, 0)),
                fields, methods);
    }

    @Override public Object visit(ASTDecls node, Object data) { return visit((SimpleNode) node, data); }
    @Override public Object visit(ASTVnil node, Object data) { return null; }
    @Override public Object visit(ASTEnil node, Object data) { return null; }
    @Override public Object visit(ASTInil node, Object data) { return null; }
    @Override public Object visit(ASTExnil node, Object data) { return null; }
    @Override public Object visit(ASTOmega node, Object data) { emit(Opcode.PUSH); return null; }

    @Override public Object visit(ASTVar node, Object data) {
        compileScalar(node, Nature.VAR, mode(data));
        return null;
    }

    @Override public Object visit(ASTCst node, Object data) {
        compileScalar(node, Nature.CST, mode(data));
        return null;
    }

    private void compileScalar(SimpleNode node, Nature nature, CompilationMode mode) {
        Type type = AstSupport.typeOf(AstSupport.child(node, 0));
        compile(AstSupport.child(node, 2), mode);
        emit(Opcode.NEW, projectFields.name(AstSupport.child(node, 1)), type, nature, 0);
    }

    @Override
    public Object visit(ASTTableau node, Object data) {
        String name = projectFields.name(AstSupport.child(node, 1));
        compile(AstSupport.child(node, 2), mode(data));
        emit(Opcode.NEWARRAY, name, AstSupport.typeOf(AstSupport.child(node, 0)));
        SimpleNode initializer = AstSupport.child(node, 3);
        if (initializer instanceof ASTArrayInit) {
            List<SimpleNode> values = AstSupport.listItems(AstSupport.child(initializer, 0));
            for (int index = 0; index < values.size(); index++) {
                emit(Opcode.PUSH, index);
                compile(values.get(index), mode(data));
                emit(Opcode.ASTORE, name);
            }
        }
        return null;
    }

    @Override
    public Object visit(ASTMethode node, Object data) {
        String name = AstSupport.identifier(AstSupport.child(node, 1));
        Type returnType = AstSupport.typeOf(AstSupport.child(node, 0));
        Label entry = label(name + "_entry");
        Label after = label(name + "_after");
        methodExit = label(name + "_exit");
        emit(Opcode.PUSH, entry);
        emit(Opcode.NEW, name, returnType, Nature.METH, 0);
        emit(Opcode.GOTO, after);
        mark(entry);

        // Depth zero is the return address. The last argument is immediately below it.
        List<SimpleNode> parameters = AstSupport.listItems(AstSupport.child(node, 2));
        for (int depth = 1; depth <= parameters.size(); depth++) {
            SimpleNode parameter = parameters.get(parameters.size() - depth);
            emit(Opcode.NEW, AstSupport.identifier(AstSupport.child(parameter, 1)),
                    AstSupport.typeOf(AstSupport.child(parameter, 0)), Nature.VAR, depth);
        }
        SimpleNode locals = AstSupport.child(node, 3);
        compile(locals, CompilationMode.PROGRAM);
        compile(AstSupport.child(node, 4), CompilationMode.METHOD_TAIL);
        if (returnType == Type.VOID) emit(Opcode.PUSH, 0);
        mark(methodExit);
        emitDeclarationCleanup(AstSupport.listItems(locals).size());
        emit(Opcode.SWAP);
        emit(Opcode.RETURN);
        methodExit = null;
        mark(after);
        return null;
    }

    @Override public Object visit(ASTMain node, Object data) {
        mainEntryAddress = emissions.size() + 1;
        SimpleNode locals = AstSupport.child(node, 0);
        compile(locals, mode(data));
        compile(AstSupport.child(node, 1), mode(data));
        mainCleanupAddress = emissions.size() + 1;
        emit(Opcode.PUSH, 0);
        emitDeclarationCleanup(AstSupport.listItems(locals).size());
        return null;
    }
    @Override public Object visit(ASTVars node, Object data) { return visit((SimpleNode) node, data); }
    @Override public Object visit(ASTEntetes node, Object data) { return null; }
    @Override public Object visit(ASTEntete node, Object data) { return null; }
    @Override public Object visit(ASTRien node, Object data) { return null; }
    @Override public Object visit(ASTEntier node, Object data) { return null; }
    @Override public Object visit(ASTBooleen node, Object data) { return null; }

    @Override public Object visit(ASTInstrs node, Object data) {
        List<SimpleNode> statements = AstSupport.listItems(node);
        for (int i = 0; i < statements.size(); i++) {
            // Only the last statement can fall through to the method cleanup.
            compile(statements.get(i), i == statements.size() - 1 ? mode(data) : CompilationMode.PROGRAM);
        }
        return null;
    }
    @Override public Object visit(ASTAffectation node, Object data) {
        SimpleNode target = AstSupport.child(node, 0);
        SimpleNode value = AstSupport.child(node, 1);
        if (target instanceof ASTTab) {
            compile(AstSupport.child(target, 1), mode(data));
            compile(value, mode(data));
            emit(Opcode.ASTORE, projectFields.name(AstSupport.child(target, 0)));
        } else {
            compile(value, mode(data));
            emit(Opcode.STORE, projectFields.name(target));
        }
        return null;
    }
    @Override public Object visit(ASTSomme node, Object data) {
        SimpleNode target = AstSupport.child(node, 0);
        if (target instanceof ASTTab) {
            compile(AstSupport.child(target, 1), mode(data));
            compile(AstSupport.child(node, 1), mode(data));
            emit(Opcode.AINC, projectFields.name(AstSupport.child(target, 0)));
        } else {
            compile(AstSupport.child(node, 1), mode(data));
            emit(Opcode.INC, projectFields.name(target));
        }
        return null;
    }
    @Override public Object visit(ASTIncrement node, Object data) {
        SimpleNode target = AstSupport.child(node, 0);
        if (target instanceof ASTTab) {
            compile(AstSupport.child(target, 1), mode(data));
            emit(Opcode.PUSH, 1);
            emit(Opcode.AINC, projectFields.name(AstSupport.child(target, 0)));
        } else {
            emit(Opcode.PUSH, 1);
            emit(Opcode.INC, projectFields.name(target));
        }
        return null;
    }
    @Override public Object visit(ASTAppelI node, Object data) { compileCall(node, mode(data), true); return null; }
    @Override public Object visit(ASTRetour node, Object data) {
        compile(AstSupport.child(node, 0), mode(data));
        if (mode(data) != CompilationMode.METHOD_TAIL) emit(Opcode.GOTO, methodExit);
        return null;
    }
    @Override public Object visit(ASTEcrire node, Object data) { compile(AstSupport.child(node, 0), mode(data)); emit(Opcode.WRITE); return null; }
    @Override public Object visit(ASTEcrireln node, Object data) { compile(AstSupport.child(node, 0), mode(data)); emit(Opcode.WRITELN); return null; }

    @Override
    public Object visit(ASTSi node, Object data) {
        CompilationMode mode = mode(data);
        Label thenBranch = label("if_then");
        Label after = label("if_end");
        compile(AstSupport.child(node, 0), mode);
        emit(Opcode.IF, thenBranch);
        if (node.jjtGetNumChildren() > 2) compile(AstSupport.child(node, 2), mode);
        emit(Opcode.GOTO, after);
        mark(thenBranch);
        compile(AstSupport.child(node, 1), mode);
        mark(after);
        return null;
    }

    @Override
    public Object visit(ASTTantque node, Object data) {
        CompilationMode mode = mode(data);
        Label condition = label("while_condition");
        Label after = label("while_end");
        mark(condition);
        compile(AstSupport.child(node, 0), mode);
        emit(Opcode.NOT);
        emit(Opcode.IF, after);
        // Even a final loop has a back edge. A return must jump past it.
        compile(AstSupport.child(node, 1), CompilationMode.PROGRAM);
        emit(Opcode.GOTO, condition);
        mark(after);
        return null;
    }
    @Override public Object visit(ASTListexp node, Object data) { compileArguments(node, mode(data)); return null; }
    @Override public Object visit(ASTArrayInit node, Object data) {
        compileArguments(AstSupport.child(node, 0), mode(data));
        return null;
    }

    @Override public Object visit(ASTEt node, Object data) { return binary(node, Opcode.AND, mode(data)); }
    @Override public Object visit(ASTOu node, Object data) { return binary(node, Opcode.OR, mode(data)); }
    @Override public Object visit(ASTEqual node, Object data) { return binary(node, Opcode.CMP, mode(data)); }
    @Override public Object visit(ASTGreaterThan node, Object data) { return binary(node, Opcode.SUP, mode(data)); }
    @Override public Object visit(ASTPlus node, Object data) { return binary(node, Opcode.ADD, mode(data)); }
    @Override public Object visit(ASTMoins node, Object data) { return binary(node, Opcode.SUB, mode(data)); }
    @Override public Object visit(ASTMult node, Object data) { return binary(node, Opcode.MUL, mode(data)); }
    @Override public Object visit(ASTDiv node, Object data) { return binary(node, Opcode.DIV, mode(data)); }
    private Object binary(SimpleNode node, Opcode opcode, CompilationMode mode) {
        compile(AstSupport.child(node, 0), mode);
        compile(AstSupport.child(node, 1), mode);
        emit(opcode);
        return null;
    }
    @Override public Object visit(ASTAppelE node, Object data) { compileCall(node, mode(data), false); return null; }
    @Override public Object visit(ASTLongueur node, Object data) { emit(Opcode.LENGTH, projectFields.name(AstSupport.child(node, 0))); return null; }
    @Override public Object visit(ASTVrai node, Object data) { emit(Opcode.PUSH, true); return null; }
    @Override public Object visit(ASTFaux node, Object data) { emit(Opcode.PUSH, false); return null; }
    @Override public Object visit(ASTNbre node, Object data) { emit(Opcode.PUSH, node.jjtGetValue()); return null; }
    @Override public Object visit(ASTNon node, Object data) { compile(AstSupport.child(node, 0), mode(data)); emit(Opcode.NOT); return null; }
    @Override public Object visit(ASTMoinsUnaire node, Object data) { compile(AstSupport.child(node, 0), mode(data)); emit(Opcode.NEG); return null; }
    @Override public Object visit(ASTIdent node, Object data) { emit(Opcode.LOAD, projectFields.name(node)); return null; }
    @Override public Object visit(ASTTab node, Object data) { compile(AstSupport.child(node, 1), mode(data)); emit(Opcode.ALOAD, projectFields.name(AstSupport.child(node, 0))); return null; }
    @Override public Object visit(ASTChaine node, Object data) { emit(Opcode.PUSH, node.jjtGetValue()); return null; }

    private enum CompilationMode { PROGRAM, METHOD_TAIL, EXPRESSION }
    private record Emission(Opcode opcode, Object[] operands) { }
    private static final class Label {
        private final String description;
        private int position = -1;
        private Label(String description) { this.description = description; }
    }
}
