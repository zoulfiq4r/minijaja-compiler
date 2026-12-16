package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import fr.ufrst.mlinfo.gl.amohamm2.ast.AstSupport;
import fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeInstruction.Opcode;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Nature;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Type;
import fr.ufrst.mlinfo.gl.amohamm2.parser.*;
import fr.ufrst.mlinfo.gl.amohamm2.semantics.MiniJajaSemanticChecker;
import fr.ufrst.mlinfo.gl.amohamm2.semantics.MiniJajaSemanticException;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeInstruction.Opcode;

/** Visitor that compiles MiniJaja AST nodes to executable JajaCode. */
public final class MiniJajaCompiler implements MiniJajaParserVisitor {
    private final List<Emission> emissions = new ArrayList<>();
    private final Map<String, Label> methodLabels = new HashMap<>();
    private final Map<String, Type> methodTypes = new HashMap<>();
    private final List<JajaCodeProgram.ClassDefinition> classDefinitions = new ArrayList<>();
    private List<SimpleNode> currentMethodVariables = List.of();
    private int mainEntryAddress = -1;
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
        emissions.clear();
        methodLabels.clear();
        methodTypes.clear();
        classDefinitions.clear();
        currentMethodVariables = List.of();
        mainEntryAddress = -1;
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
                    if (label.position < 0) throw new IllegalStateException("Unresolved label: " + label.description);
                    operands[index] = label.position + 1; // JajaCode addresses are one-based.
                } else {
                    operands[index] = operand;
                }
            }
            instructions.add(JajaCodeInstruction.withOperands(emission.opcode, operands));
        }
        return kind == JajaCodeProgram.Kind.PROGRAM
                ? JajaCodeProgram.program(instructions, classDefinitions, mainEntryAddress)
                : new JajaCodeProgram(instructions, kind);
    }

    private static CompilationMode mode(Object data) {
        return data instanceof CompilationMode mode ? mode : CompilationMode.PROGRAM;
    }

    private static Object defaultValue(Type type) {
        return switch (type) {
            case INT -> 0;
            case BOOLEAN -> false;
            default -> throw new IllegalArgumentException("No default value for type " + type);
        };
    }

    private void compile(SimpleNode node, CompilationMode mode) {
        node.jjtAccept(this, mode);
    }

    private void compileArguments(SimpleNode argumentList, CompilationMode mode) {
        for (SimpleNode argument : AstSupport.listItems(argumentList)) compile(argument, mode);
    }

    private void compileCall(SimpleNode node, CompilationMode mode, boolean discardResult) {
        String name = AstSupport.identifier(AstSupport.child(node, 0));
        compileArguments(AstSupport.child(node, 1), mode);
        emit(Opcode.INVOKE, name);
        if (discardResult && methodTypes.get(name) != Type.VOID) emit(Opcode.POP);
    }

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
        if (node.jjtGetNumChildren() == 1) compile(AstSupport.child(node, 0), CompilationMode.PROGRAM);
        else compileProject(node);
        return null;
    }
    @Override public Object visit(ASTparseClasse node, Object data) { compile(AstSupport.child(node, 0), CompilationMode.PROGRAM); return null; }

    @Override
    public Object visit(ASTClasse node, Object data) {
        List<SimpleNode> declarations = AstSupport.listItems(AstSupport.child(node, 1));
        classDefinitions.add(classDefinition(node, declarations));
        List<SimpleNode> methods = new ArrayList<>();
        for (SimpleNode declaration : declarations) {
            if (declaration instanceof ASTMethode) {
                String name = AstSupport.identifier(AstSupport.child(declaration, 1));
                methodLabels.put(name, label("method_" + name));
                methodTypes.put(name, AstSupport.typeOf(AstSupport.child(declaration, 0)));
                methods.add(declaration);
            }
        }

        emit(Opcode.INIT);
        // The interpreter makes every method callable before class-field initializers run.
        for (SimpleNode method : methods) {
            String name = AstSupport.identifier(AstSupport.child(method, 1));
            emit(Opcode.NEW, name, AstSupport.typeOf(AstSupport.child(method, 0)),
                    Nature.METH, methodLabels.get(name));
        }
        for (SimpleNode declaration : declarations) {
            if (!(declaration instanceof ASTMethode)) compile(declaration, CompilationMode.CLASS_FIELD);
        }
        compile(AstSupport.child(node, 2), CompilationMode.PROGRAM);
        emitDeclarationCleanup(declarations.size());
        emit(Opcode.JCSTOP);

        for (SimpleNode method : methods) {
            mark(methodLabels.get(AstSupport.identifier(AstSupport.child(method, 1))));
            compile(method, CompilationMode.PROGRAM);
        }
        return null;
    }

    private void compileProject(SimpleNode programNode) {
        List<SimpleNode> classes = new ArrayList<>();
        List<SimpleNode> methods = new ArrayList<>();
        List<SimpleNode> fields = new ArrayList<>();
        for (int index = 0; index < programNode.jjtGetNumChildren(); index++) {
            SimpleNode classNode = AstSupport.child(programNode, index);
            List<SimpleNode> declarations = AstSupport.listItems(AstSupport.child(classNode, 1));
            classes.add(classNode);
            classDefinitions.add(classDefinition(classNode, declarations));
            for (SimpleNode declaration : declarations) {
                if (declaration instanceof ASTMethode method) {
                    String name = AstSupport.identifier(AstSupport.child(method, 1));
                    methodLabels.put(name, label("method_" + name));
                    methodTypes.put(name, AstSupport.typeOf(AstSupport.child(method, 0)));
                    methods.add(method);
                } else {
                    fields.add(declaration);
                }
            }
        }

        emit(Opcode.INIT);
        for (SimpleNode method : methods) {
            String name = AstSupport.identifier(AstSupport.child(method, 1));
            emit(Opcode.NEW, name, AstSupport.typeOf(AstSupport.child(method, 0)),
                    Nature.METH, methodLabels.get(name));
        }
        for (SimpleNode field : fields) compile(field, CompilationMode.CLASS_FIELD);
        // The first source file supplies the project entry point; other class mains are not executed.
        compile(AstSupport.child(classes.getFirst(), 2), CompilationMode.PROGRAM);
        emitDeclarationCleanup(fields.size() + methods.size());
        emit(Opcode.JCSTOP);

        for (SimpleNode method : methods) {
            mark(methodLabels.get(AstSupport.identifier(AstSupport.child(method, 1))));
            compile(method, CompilationMode.PROGRAM);
        }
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
    @Override public Object visit(ASTOmega node, Object data) { return null; }

    @Override
    public Object visit(ASTVar node, Object data) {
        String name = AstSupport.identifier(AstSupport.child(node, 1));
        emit(Opcode.NEW, name, AstSupport.typeOf(AstSupport.child(node, 0)), Nature.VAR, null);
        SimpleNode initializer = AstSupport.child(node, 2);
        if (!(initializer instanceof ASTOmega)) {
            compile(initializer, mode(data));
            emit(Opcode.STORE, name);
        } else if (mode(data) == CompilationMode.CLASS_FIELD) {
            emit(Opcode.PUSH, defaultValue(AstSupport.typeOf(AstSupport.child(node, 0))));
            emit(Opcode.STORE, name);
        }
        return null;
    }

    @Override
    public Object visit(ASTCst node, Object data) {
        String name = AstSupport.identifier(AstSupport.child(node, 1));
        emit(Opcode.NEW, name, AstSupport.typeOf(AstSupport.child(node, 0)), Nature.VCST, null);
        SimpleNode initializer = AstSupport.child(node, 2);
        if (!(initializer instanceof ASTOmega)) {
            compile(initializer, mode(data));
            emit(Opcode.STORE, name);
        }
        return null;
    }

    @Override
    public Object visit(ASTTableau node, Object data) {
        String name = AstSupport.identifier(AstSupport.child(node, 1));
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
        List<SimpleNode> previousMethodVariables = currentMethodVariables;
        currentMethodVariables = AstSupport.listItems(AstSupport.child(node, 3));
        List<SimpleNode> parameters = AstSupport.listItems(AstSupport.child(node, 2));
        // Callers push arguments left-to-right; the top stack value belongs to the last parameter.
        for (int index = parameters.size() - 1; index >= 0; index--) {
            SimpleNode parameter = parameters.get(index);
            String name = AstSupport.identifier(AstSupport.child(parameter, 1));
            emit(Opcode.NEW, name, AstSupport.typeOf(AstSupport.child(parameter, 0)), Nature.VAR, null);
            emit(Opcode.STORE, name);
        }
        compile(AstSupport.child(node, 3), CompilationMode.PROGRAM);
        compile(AstSupport.child(node, 4), CompilationMode.PROGRAM);
        if (AstSupport.typeOf(AstSupport.child(node, 0)) == Type.VOID) {
            emit(Opcode.PUSH, 0);
            emitDeclarationCleanup(currentMethodVariables.size());
            emit(Opcode.SWAP);
            emit(Opcode.RETURN);
        }
        currentMethodVariables = previousMethodVariables;
        return null;
    }

    @Override public Object visit(ASTMain node, Object data) {
        mainEntryAddress = emissions.size() + 1;
        List<SimpleNode> mainVariables = AstSupport.listItems(AstSupport.child(node, 0));
        compile(AstSupport.child(node, 0), mode(data));
        compile(AstSupport.child(node, 1), mode(data));
        emit(Opcode.PUSH, 0);
        emitDeclarationCleanup(mainVariables.size());
        emit(Opcode.POP);
        return null;
    }
    @Override public Object visit(ASTVars node, Object data) { return visit((SimpleNode) node, data); }
    @Override public Object visit(ASTEntetes node, Object data) { return null; }
    @Override public Object visit(ASTEntete node, Object data) { return null; }
    @Override public Object visit(ASTRien node, Object data) { return null; }
    @Override public Object visit(ASTEntier node, Object data) { return null; }
    @Override public Object visit(ASTBooleen node, Object data) { return null; }

    @Override public Object visit(ASTInstrs node, Object data) {
        for (SimpleNode instruction : AstSupport.listItems(node)) compile(instruction, mode(data));
        return null;
    }
    @Override public Object visit(ASTAffectation node, Object data) {
        SimpleNode target = AstSupport.child(node, 0);
        SimpleNode value = AstSupport.child(node, 1);
        if (target instanceof ASTTab) {
            compile(AstSupport.child(target, 1), mode(data));
            compile(value, mode(data));
            emit(Opcode.ASTORE, AstSupport.identifier(AstSupport.child(target, 0)));
        } else {
            compile(value, mode(data));
            emit(Opcode.STORE, AstSupport.identifier(target));
        }
        return null;
    }
    @Override public Object visit(ASTSomme node, Object data) {
        SimpleNode target = AstSupport.child(node, 0);
        if (target instanceof ASTTab) {
            compile(AstSupport.child(target, 1), mode(data));
            compile(AstSupport.child(node, 1), mode(data));
            emit(Opcode.AINC, AstSupport.identifier(AstSupport.child(target, 0)));
        } else {
            compile(AstSupport.child(node, 1), mode(data));
            emit(Opcode.INC, AstSupport.identifier(target));
        }
        return null;
    }
    @Override public Object visit(ASTIncrement node, Object data) {
        SimpleNode target = AstSupport.child(node, 0);
        if (target instanceof ASTTab) {
            compile(AstSupport.child(target, 1), mode(data));
            emit(Opcode.PUSH, 1);
            emit(Opcode.AINC, AstSupport.identifier(AstSupport.child(target, 0)));
        } else {
            emit(Opcode.PUSH, 1);
            emit(Opcode.INC, AstSupport.identifier(target));
        }
        return null;
    }
    @Override public Object visit(ASTAppelI node, Object data) { compileCall(node, mode(data), true); return null; }
    @Override public Object visit(ASTRetour node, Object data) {
        compile(AstSupport.child(node, 0), mode(data));
        emitDeclarationCleanup(currentMethodVariables.size());
        emit(Opcode.SWAP);
        emit(Opcode.RETURN);
        return null;
    }
    @Override public Object visit(ASTEcrire node, Object data) { compile(AstSupport.child(node, 0), mode(data)); emit(Opcode.WRITE); return null; }
    @Override public Object visit(ASTEcrireln node, Object data) { compile(AstSupport.child(node, 0), mode(data)); emit(Opcode.WRITELN); return null; }

    @Override
    public Object visit(ASTSi node, Object data) {
        CompilationMode mode = mode(data);
        Label otherwise = label("if_else");
        compile(AstSupport.child(node, 0), mode);
        emit(Opcode.NOT);
        emit(Opcode.IF, otherwise);
        compile(AstSupport.child(node, 1), mode);
        if (node.jjtGetNumChildren() == 2) mark(otherwise);
        else {
            Label after = label("if_end");
            emit(Opcode.GOTO, after);
            mark(otherwise);
            compile(AstSupport.child(node, 2), mode);
            mark(after);
        }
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
        compile(AstSupport.child(node, 1), mode);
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
    @Override public Object visit(ASTLongueur node, Object data) { emit(Opcode.LENGTH, AstSupport.identifier(AstSupport.child(node, 0))); return null; }
    @Override public Object visit(ASTVrai node, Object data) { emit(Opcode.PUSH, true); return null; }
    @Override public Object visit(ASTFaux node, Object data) { emit(Opcode.PUSH, false); return null; }
    @Override public Object visit(ASTNbre node, Object data) { emit(Opcode.PUSH, node.jjtGetValue()); return null; }
    @Override public Object visit(ASTNon node, Object data) { compile(AstSupport.child(node, 0), mode(data)); emit(Opcode.NOT); return null; }
    @Override public Object visit(ASTMoinsUnaire node, Object data) { compile(AstSupport.child(node, 0), mode(data)); emit(Opcode.NEG); return null; }
    @Override public Object visit(ASTIdent node, Object data) { emit(Opcode.LOAD, AstSupport.identifier(node)); return null; }
    @Override public Object visit(ASTTab node, Object data) { compile(AstSupport.child(node, 1), mode(data)); emit(Opcode.ALOAD, AstSupport.identifier(AstSupport.child(node, 0))); return null; }
    @Override public Object visit(ASTChaine node, Object data) { emit(Opcode.PUSH, node.jjtGetValue()); return null; }

    private enum CompilationMode { PROGRAM, CLASS_FIELD, EXPRESSION }
    private record Emission(Opcode opcode, Object[] operands) { }
    private static final class Label {
        private final String description;
        private int position = -1;
        private Label(String description) { this.description = description; }
    }
}
