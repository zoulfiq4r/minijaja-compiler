package fr.ufrst.mlinfo.gl.amohamm2.interpreter;

import fr.ufrst.mlinfo.gl.amohamm2.memory.Memory;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Nature;
import fr.ufrst.mlinfo.gl.amohamm2.memory.ReturnException;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Type;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.ConstantReassignmentException;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.UndeclaredVariableException;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.UninitializedVariableException;
import fr.ufrst.mlinfo.gl.amohamm2.parser.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;

/** Evaluates the MiniJaja AST produced by JJTree. */
public final class MiniJajaInterpreter implements MiniJajaParserVisitor {

    private enum DeclarationMode { CLASS_FIELD }

    private final Memory memory = new Memory();
    private final StringBuilder output = new StringBuilder();

    /** Executes an AST using this interpreter instance so its final memory can be inspected. */
    public Object execute(SimpleNode root) {
        return root.jjtAccept(this, null);
    }

    /** Captures the current stack, scope, and heap state. */
    public Memory.Snapshot snapshot() {
        return memory.snapshot();
    }

    /** Output produced so far, including output before a runtime failure. */
    public String output() {
        return output.toString();
    }

    private static void checkInterrupted() {
        if (Thread.currentThread().isInterrupted()) {
            throw new CancellationException("MiniJaja execution interrupted.");
        }
    }

    private SimpleNode simple(Node node) {
        return (SimpleNode) node;
    }

    private Object child(SimpleNode node, int index) {
        return simple(node.jjtGetChild(index)).jjtAccept(this, null);
    }

    private static int integer(Object value, String operator) {
        if (!(value instanceof Integer)) {
            throw new RuntimeException("Type error: '" + operator + "' requires integers");
        }
        return (Integer) value;
    }

    private static boolean bool(Object value, String operator) {
        if (!(value instanceof Boolean)) {
            throw new RuntimeException("Type error: '" + operator + "' requires booleans");
        }
        return (Boolean) value;
    }

    private static String identifier(SimpleNode node) {
        if (!(node instanceof ASTIdent) || !(node.jjtGetValue() instanceof String name)) {
            throw new IllegalArgumentException("Expected an identifier AST node");
        }
        return name;
    }

    private static Type typeOf(SimpleNode node) {
        Object value = node.jjtGetValue();
        if (node instanceof ASTRien) return Type.VOID;
        if (value instanceof Type type) return type;
        throw new IllegalArgumentException("Expected a MiniJaja type AST node");
    }

    private static Object defaultValue(Type type) {
        return switch (type) {
            case INT -> 0;
            case BOOLEAN -> false;
            default -> throw new IllegalArgumentException("No default value for type " + type);
        };
    }

    private Object readIdentifier(String name) {
        try {
            Nature nature = memory.getNature(name);
            if (nature == Nature.METH || nature == Nature.TAB) {
                throw new RuntimeException("Identifier '" + name + "' is not a scalar value");
            }
            return memory.getVal(name);
        } catch (UninitializedVariableException e) {
            throw new RuntimeException("Variable '" + name + "' is not initialized");
        } catch (UndeclaredVariableException e) {
            throw new RuntimeException("Variable '" + name + "' is not declared");
        }
    }

    private Object readTarget(SimpleNode target) {
        if (target instanceof ASTIdent) return readIdentifier(identifier(target));
        if (target instanceof ASTTab) return target.jjtAccept(this, null);
        throw new RuntimeException("Invalid assignment target");
    }

    private void assignTarget(SimpleNode target, Object value) {
        if (target instanceof ASTTab) {
            String name = identifier(simple(target.jjtGetChild(0)));
            int index = integer(child(target, 1), "array index");
            memory.setArrayElement(name, index, value);
            return;
        }

        if (!(target instanceof ASTIdent)) {
            throw new RuntimeException("Invalid assignment target");
        }

        String name = identifier(target);
        Nature nature;
        try {
            nature = memory.getNature(name);
        } catch (UndeclaredVariableException e) {
            throw new RuntimeException("Variable '" + name + "' is not declared");
        }
        if (nature == Nature.TAB || nature == Nature.METH) {
            throw new RuntimeException("Identifier '" + name + "' cannot be assigned as a scalar");
        }
        try {
            memory.affecterVal(name, value);
        } catch (UndeclaredVariableException e) {
            throw new RuntimeException("Variable '" + name + "' is not declared");
        } catch (ConstantReassignmentException e) {
            throw new RuntimeException("Cannot reassign constant '" + name + "'");
        }
    }

    private List<SimpleNode> listItems(SimpleNode list) {
        List<SimpleNode> items = new ArrayList<>();
        appendListItems(list, items);
        return items;
    }

    private void appendListItems(SimpleNode list, List<SimpleNode> items) {
        if (list instanceof ASTVnil || list instanceof ASTEnil
                || list instanceof ASTInil || list instanceof ASTExnil) {
            return;
        }

        if (list instanceof ASTDecls || list instanceof ASTVars
                || list instanceof ASTEntetes || list instanceof ASTInstrs
                || list instanceof ASTListexp) {
            if (list.jjtGetNumChildren() == 0) return;
            items.add(simple(list.jjtGetChild(0)));
            if (list.jjtGetNumChildren() > 1) {
                appendListItems(simple(list.jjtGetChild(1)), items);
            }
            return;
        }

        items.add(list);
    }

    private List<Object> evaluateArguments(SimpleNode list) {
        List<Object> values = new ArrayList<>();
        for (SimpleNode expression : listItems(list)) {
            values.add(expression.jjtAccept(this, null));
        }
        return values;
    }

    private Object callMethod(String name, SimpleNode argumentList) {
        SimpleNode method;
        try {
            method = (SimpleNode) memory.getMethod(name);
        } catch (UndeclaredVariableException e) {
            throw new RuntimeException("Method '" + name + "' is not declared");
        }

        if (!(method instanceof ASTMethode)) {
            throw new RuntimeException("Identifier '" + name + "' is not a method");
        }

        List<Object> arguments = evaluateArguments(argumentList);
        List<SimpleNode> parameters = listItems(simple(method.jjtGetChild(2)));
        if (arguments.size() != parameters.size()) {
            throw new RuntimeException("Method '" + name + "' expects "
                    + parameters.size() + " argument(s), received " + arguments.size());
        }

        Type returnType = typeOf(simple(method.jjtGetChild(0)));
        boolean returned = false;
        Object result = null;

        memory.pushMethodScope();
        try {
            for (int i = 0; i < parameters.size(); i++) {
                SimpleNode parameter = parameters.get(i);
                Type parameterType = typeOf(simple(parameter.jjtGetChild(0)));
                String parameterName = identifier(simple(parameter.jjtGetChild(1)));
                memory.declVar(parameterName, arguments.get(i), parameterType);
            }

            child(method, 3); // Local variable declarations.
            try {
                child(method, 4); // Method instructions.
            } catch (ReturnException exception) {
                returned = true;
                result = exception.getValue();
            }
        } finally {
            memory.popScope();
        }

        if (returnType == Type.VOID) {
            if (returned) throw new RuntimeException("Void method '" + name + "' cannot return a value");
            return null;
        }
        if (!returned) throw new RuntimeException("Method '" + name + "' did not return a value");
        if (!returnType.isCompatible(result)) {
            String actual = result == null ? "null" : result.getClass().getSimpleName();
            throw new RuntimeException("Method '" + name + "' returned " + actual
                    + " instead of " + returnType);
        }
        return result;
    }

    @Override
    public Object visit(SimpleNode node, Object data) {
        Object result = null;
        for (int i = 0; i < node.jjtGetNumChildren(); i++) {
            result = child(node, i);
        }
        return result;
    }

    @Override public Object visit(ASTparse node, Object data) { return child(node, 0); }
    @Override public Object visit(ASTparseProgram node, Object data) {
        child(node, 0);
        return output.toString();
    }
    @Override public Object visit(ASTparseClasse node, Object data) {
        child(node, 0);
        return output.toString();
    }
    @Override
    public Object visit(ASTClasse node, Object data) {
        SimpleNode declarations = simple(node.jjtGetChild(1));
        List<SimpleNode> declarationsInSourceOrder = listItems(declarations);

        // Register every method first so calls may refer to methods declared later.
        for (SimpleNode declaration : declarationsInSourceOrder) {
            if (declaration instanceof ASTMethode) {
                String name = identifier(simple(declaration.jjtGetChild(1)));
                Type returnType = typeOf(simple(declaration.jjtGetChild(0)));
                memory.declMeth(name, declaration, returnType);
            }
        }

        // Field initializers still run in their source order.
        for (SimpleNode declaration : declarationsInSourceOrder) {
            if (!(declaration instanceof ASTMethode)) {
                declaration.jjtAccept(this, DeclarationMode.CLASS_FIELD);
            }
        }

        return child(node, 2);
    }

    @Override
    public Object visit(ASTDecls node, Object data) {
        for (SimpleNode declaration : listItems(node)) {
            declaration.jjtAccept(this, null);
        }
        return "";
    }

    @Override public Object visit(ASTVnil node, Object data) { return null; }
    @Override public Object visit(ASTEnil node, Object data) { return null; }
    @Override public Object visit(ASTInil node, Object data) { return ""; }
    @Override public Object visit(ASTExnil node, Object data) { return null; }
    @Override public Object visit(ASTOmega node, Object data) { return null; }

    @Override
    public Object visit(ASTVar node, Object data) {
        String name = identifier(simple(node.jjtGetChild(1)));
        Type type = typeOf(simple(node.jjtGetChild(0)));
        SimpleNode initialNode = simple(node.jjtGetChild(2));
        Object initialValue = initialNode instanceof ASTOmega
                ? (data == DeclarationMode.CLASS_FIELD ? defaultValue(type) : null)
                : initialNode.jjtAccept(this, null);
        memory.declVar(name, initialValue, type);
        return "";
    }

    @Override
    public Object visit(ASTTableau node, Object data) {
        Type type = typeOf(simple(node.jjtGetChild(0)));
        String name = identifier(simple(node.jjtGetChild(1)));
        int length = integer(child(node, 2), "array length");
        memory.declTab(name, length, type);
        SimpleNode initializer = simple(node.jjtGetChild(3));
        if (initializer instanceof ASTArrayInit) {
            @SuppressWarnings("unchecked")
            List<Object> values = (List<Object>) initializer.jjtAccept(this, null);
            for (int index = 0; index < values.size(); index++) {
                memory.setArrayElement(name, index, values.get(index));
            }
        }
        return "";
    }

    @Override
    public Object visit(ASTCst node, Object data) {
        Type type = typeOf(simple(node.jjtGetChild(0)));
        String name = identifier(simple(node.jjtGetChild(1)));
        SimpleNode initialNode = simple(node.jjtGetChild(2));
        Object initialValue = initialNode instanceof ASTOmega ? null : initialNode.jjtAccept(this, null);
        memory.declCst(name, initialValue, type);
        return "";
    }

    @Override public Object visit(ASTMethode node, Object data) { return ""; }

    @Override
    public Object visit(ASTMain node, Object data) {
        memory.pushScope();
        try {
            child(node, 0); // Main-local variables.
            return child(node, 1);
        } finally {
            memory.popScope();
        }
    }

    @Override public Object visit(ASTVars node, Object data) {
        for (SimpleNode declaration : listItems(node)) declaration.jjtAccept(this, null);
        return "";
    }

    @Override public Object visit(ASTEntetes node, Object data) { return ""; }
    @Override public Object visit(ASTEntete node, Object data) { return ""; }
    @Override public Object visit(ASTEntier node, Object data) { return node.jjtGetValue(); }
    @Override public Object visit(ASTBooleen node, Object data) { return node.jjtGetValue(); }
    @Override public Object visit(ASTRien node, Object data) { return Type.VOID; }
    @Override public Object visit(ASTIdent node, Object data) { return readIdentifier(identifier(node)); }

    @Override
    public Object visit(ASTInstrs node, Object data) {
        for (SimpleNode instruction : listItems(node)) {
            checkInterrupted();
            instruction.jjtAccept(this, null);
        }
        return "";
    }

    @Override
    public Object visit(ASTAffectation node, Object data) {
        SimpleNode target = simple(node.jjtGetChild(0));
        SimpleNode valueNode = simple(node.jjtGetChild(1));
        if (target instanceof ASTIdent && valueNode instanceof ASTIdent) {
            String targetName = identifier(target);
            String sourceName = identifier(valueNode);
            if (memory.contains(targetName) && memory.contains(sourceName)
                    && (memory.getNature(targetName) == Nature.TAB
                    || memory.getNature(sourceName) == Nature.TAB)) {
                memory.assignIdentifier(targetName, sourceName);
                return "";
            }
        }
        Object value = child(node, 1);
        assignTarget(target, value);
        return "";
    }

    @Override
    public Object visit(ASTSomme node, Object data) {
        SimpleNode target = simple(node.jjtGetChild(0));
        int left = integer(readTarget(target), "+=");
        int right = integer(child(node, 1), "+=");
        assignTarget(target, left + right);
        return "";
    }

    @Override
    public Object visit(ASTIncrement node, Object data) {
        SimpleNode target = simple(node.jjtGetChild(0));
        int value = integer(readTarget(target), "++");
        assignTarget(target, value + 1);
        return "";
    }

    @Override
    public Object visit(ASTAppelI node, Object data) {
        callMethod(identifier(simple(node.jjtGetChild(0))), simple(node.jjtGetChild(1)));
        return "";
    }

    @Override
    public Object visit(ASTRetour node, Object data) {
        throw new ReturnException(child(node, 0));
    }

    @Override public Object visit(ASTEcrire node, Object data) {
        output.append(String.valueOf(child(node, 0)));
        return "";
    }
    @Override public Object visit(ASTEcrireln node, Object data) {
        output.append(String.valueOf(child(node, 0))).append(System.lineSeparator());
        return "";
    }

    @Override
    public Object visit(ASTSi node, Object data) {
        if (bool(child(node, 0), "if")) child(node, 1);
        else if (node.jjtGetNumChildren() > 2) child(node, 2);
        return "";
    }

    @Override
    public Object visit(ASTTantque node, Object data) {
        while (true) {
            checkInterrupted();
            if (!bool(child(node, 0), "while")) break;
            child(node, 1);
        }
        return "";
    }

    @Override public Object visit(ASTListexp node, Object data) { return evaluateArguments(node); }
    @Override public Object visit(ASTArrayInit node, Object data) {
        return evaluateArguments(simple(node.jjtGetChild(0)));
    }

    @Override public Object visit(ASTEt node, Object data) {
        boolean left = bool(child(node, 0), "&&");
        boolean right = bool(child(node, 1), "&&");
        return left && right;
    }

    @Override public Object visit(ASTOu node, Object data) {
        boolean left = bool(child(node, 0), "||");
        boolean right = bool(child(node, 1), "||");
        return left || right;
    }

    @Override public Object visit(ASTEqual node, Object data) {
        Object left = child(node, 0);
        Object right = child(node, 1);
        if (left == null || right == null || !left.getClass().equals(right.getClass())) {
            throw new RuntimeException("Type error: '==' requires compatible types");
        }
        if (!(left instanceof Integer) && !(left instanceof Boolean)) {
            throw new RuntimeException("Type error: unsupported operands for '=='");
        }
        return left.equals(right);
    }

    @Override public Object visit(ASTGreaterThan node, Object data) {
        return integer(child(node, 0), ">") > integer(child(node, 1), ">");
    }

    @Override public Object visit(ASTPlus node, Object data) {
        return integer(child(node, 0), "+") + integer(child(node, 1), "+");
    }

    @Override public Object visit(ASTMoins node, Object data) {
        return integer(child(node, 0), "-") - integer(child(node, 1), "-");
    }

    @Override public Object visit(ASTMult node, Object data) {
        return integer(child(node, 0), "*") * integer(child(node, 1), "*");
    }

    @Override public Object visit(ASTDiv node, Object data) {
        int right = integer(child(node, 1), "/");
        if (right == 0) throw new ArithmeticException("Division by zero error");
        return integer(child(node, 0), "/") / right;
    }

    @Override public Object visit(ASTAppelE node, Object data) {
        return callMethod(identifier(simple(node.jjtGetChild(0))), simple(node.jjtGetChild(1)));
    }

    @Override public Object visit(ASTLongueur node, Object data) {
        return memory.arrayLength(identifier(simple(node.jjtGetChild(0))));
    }

    @Override public Object visit(ASTVrai node, Object data) { return Boolean.TRUE; }
    @Override public Object visit(ASTFaux node, Object data) { return Boolean.FALSE; }
    @Override public Object visit(ASTNbre node, Object data) { return node.jjtGetValue(); }

    @Override public Object visit(ASTNon node, Object data) {
        Object value = child(node, 0);
        if (!(value instanceof Boolean)) {
            throw new RuntimeException("Type error: '!' requires a boolean");
        }
        return !((Boolean) value);
    }

    @Override public Object visit(ASTMoinsUnaire node, Object data) {
        return -integer(child(node, 0), "unary -");
    }

    @Override public Object visit(ASTTab node, Object data) {
        String name = identifier(simple(node.jjtGetChild(0)));
        int index = integer(child(node, 1), "array index");
        return memory.getArrayElement(name, index);
    }

    @Override public Object visit(ASTChaine node, Object data) { return node.jjtGetValue(); }
}
