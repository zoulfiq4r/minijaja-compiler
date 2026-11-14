package fr.ufrst.mlinfo.gl.amohamm2.parser;

import fr.ufrst.mlinfo.gl.amohamm2.memory.Memory;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Nature;
import fr.ufrst.mlinfo.gl.amohamm2.memory.ReturnException;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Type;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.ConstantReassignmentException;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.TypeMismatchException;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.UndeclaredVariableException;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.UninitializedVariableException;

import java.util.ArrayList;
import java.util.List;

/** Evaluates MiniJaja ASTs using the memory model and JJTree visitor. */
public final class MiniJajaInterpreter extends MiniJajaParserDefaultVisitor {

    private final Memory memory = new Memory();
    private final StringBuilder emittedOutput = new StringBuilder();

    private Object child(SimpleNode node, int index) {
        return ((Node) node.jjtGetChild(index)).jjtAccept(this, null);
    }

    private static int integer(Object value, String operator) {
        if (!(value instanceof Integer result)) {
            throw new RuntimeException("Type error: '" + operator + "' requires integers");
        }
        return result;
    }

    private static boolean bool(Object value, String operator) {
        if (!(value instanceof Boolean result)) {
            throw new RuntimeException("Type error: '" + operator + "' requires booleans");
        }
        return result;
    }

    private static Type typeOf(String name) {
        return switch (name) {
            case "int" -> Type.INT;
            case "boolean" -> Type.BOOLEAN;
            case "void" -> Type.VOID;
            default -> throw new RuntimeException("Unsupported MiniJaja type: " + name);
        };
    }

    private static Type inferType(Object value) {
        if (value instanceof Integer) return Type.INT;
        if (value instanceof Boolean) return Type.BOOLEAN;
        throw new RuntimeException("Cannot infer a MiniJaja type from " + value);
    }

    private static String output(Object value) {
        return value == null ? "" : value.toString();
    }

    private List<Object> evaluateArguments(SimpleNode arguments) {
        List<Object> values = new ArrayList<>(arguments.jjtGetNumChildren());
        for (int i = 0; i < arguments.jjtGetNumChildren(); i++) {
            values.add(child(arguments, i));
        }
        return values;
    }

    private Object invoke(String name, List<Object> arguments) {
        Object declaration = memory.getMethod(name);
        if (!(declaration instanceof ASTMethodDecl method)) {
            throw new RuntimeException("Invalid method declaration for '" + name + "'");
        }

        MiniJajaParser.MethodInfo info =
                (MiniJajaParser.MethodInfo) method.jjtGetValue();
        if (arguments.size() != info.parameters().size()) {
            throw new RuntimeException("Method '" + name + "' expects "
                    + info.parameters().size() + " argument(s), received " + arguments.size());
        }

        Type returnType = typeOf(info.returnType());
        memory.pushScope();
        Object result = null;
        boolean returned = false;
        try {
            for (int i = 0; i < arguments.size(); i++) {
                MiniJajaParser.Parameter parameter = info.parameters().get(i);
                memory.declVar(parameter.name(), arguments.get(i), typeOf(parameter.type()));
            }

            child(method, 0);
            try {
                child(method, 1);
            } catch (ReturnException signal) {
                result = signal.getValue();
                returned = true;
            }
        } finally {
            memory.popScope();
        }

        if (returnType == Type.VOID) {
            if (returned) {
                throw new RuntimeException("Void method '" + name + "' cannot return a value");
            }
            return null;
        }
        if (!returned) {
            throw new RuntimeException("Method '" + name + "' did not return a value");
        }
        if (!returnType.isCompatible(result)) {
            String actual = result == null ? "null" : result.getClass().getSimpleName();
            throw new TypeMismatchException(name, returnType.name(), actual);
        }
        return result;
    }

    private Object invoke(SimpleNode call) {
        return invoke((String) call.jjtGetValue(),
                evaluateArguments((SimpleNode) call.jjtGetChild(0)));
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
    @Override public Object visit(ASTparseProgram node, Object data) { return child(node, 0); }

    @Override
    public Object visit(ASTClassDecl node, Object data) {
        child(node, 0);
        return child(node, 1);
    }

    @Override
    public Object visit(ASTDeclarations node, Object data) {
        for (int i = 0; i < node.jjtGetNumChildren(); i++) {
            child(node, i);
        }
        return "";
    }

    @Override
    public Object visit(ASTTypedVarDecl node, Object data) {
        MiniJajaParser.DeclarationInfo declaration =
                (MiniJajaParser.DeclarationInfo) node.jjtGetValue();
        Object value = node.jjtGetNumChildren() == 0 ? null : child(node, 0);
        memory.declVar(declaration.name(), value, typeOf(declaration.type()));
        return "";
    }

    @Override
    public Object visit(ASTConstantDecl node, Object data) {
        MiniJajaParser.DeclarationInfo declaration =
                (MiniJajaParser.DeclarationInfo) node.jjtGetValue();
        Object value = node.jjtGetNumChildren() == 0 ? null : child(node, 0);
        memory.declCst(declaration.name(), value, typeOf(declaration.type()));
        return "";
    }

    @Override
    public Object visit(ASTArrayDecl node, Object data) {
        MiniJajaParser.ArrayInfo declaration = (MiniJajaParser.ArrayInfo) node.jjtGetValue();
        int length = integer(child(node, 0), "array length");
        memory.declTab(declaration.name(), length, typeOf(declaration.type()));
        return "";
    }

    @Override
    public Object visit(ASTMethodDecl node, Object data) {
        MiniJajaParser.MethodInfo info = (MiniJajaParser.MethodInfo) node.jjtGetValue();
        memory.declMeth(info.name(), node, typeOf(info.returnType()));
        return "";
    }

    @Override
    public Object visit(ASTMainDecl node, Object data) {
        int outputStart = emittedOutput.length();
        memory.pushScope();
        try {
            child(node, 0);
            child(node, 1);
            return emittedOutput.substring(outputStart);
        } finally {
            memory.popScope();
        }
    }

    @Override
    public Object visit(ASTLocalDecls node, Object data) {
        for (int i = 0; i < node.jjtGetNumChildren(); i++) {
            child(node, i);
        }
        return "";
    }

    @Override
    public Object visit(ASTInstrs node, Object data) {
        int outputStart = emittedOutput.length();
        for (int i = 0; i < node.jjtGetNumChildren(); i++) {
            child(node, i);
        }
        return emittedOutput.substring(outputStart);
    }

    @Override
    public Object visit(ASTSi node, Object data) {
        boolean condition = bool(child(node, 0), "if");
        int body = condition || node.jjtGetNumChildren() > 2 ? (condition ? 1 : 2) : -1;
        if (body < 0) return "";
        memory.pushScope();
        try {
            return child(node, body);
        } finally {
            memory.popScope();
        }
    }

    @Override
    public Object visit(ASTTantque node, Object data) {
        StringBuilder result = new StringBuilder();
        while (bool(child(node, 0), "while")) {
            memory.pushScope();
            try {
                result.append(output(child(node, 1)));
            } finally {
                memory.popScope();
            }
        }
        return result.toString();
    }

    @Override public Object visit(ASTEcrire node, Object data) {
        emittedOutput.append(output(child(node, 0)));
        return "";
    }
    @Override public Object visit(ASTEcrireln node, Object data) {
        emittedOutput.append(output(child(node, 0))).append(System.lineSeparator());
        return "";
    }

    @Override
    public Object visit(ASTReturnInstr node, Object data) {
        throw new ReturnException(child(node, 0));
    }

    @Override
    public Object visit(ASTAffect node, Object data) {
        assign((String) node.jjtGetValue(), child(node, 0));
        return "";
    }

    @Override
    public Object visit(ASTPlusAssign node, Object data) {
        String name = (String) node.jjtGetValue();
        assign(name, memory.getIntValue(name) + integer(child(node, 0), "+="));
        return "";
    }

    @Override
    public Object visit(ASTIncrement node, Object data) {
        String name = (String) node.jjtGetValue();
        assign(name, memory.getIntValue(name) + 1);
        return "";
    }

    @Override
    public Object visit(ASTArrayAffect node, Object data) {
        String name = (String) node.jjtGetValue();
        int index = integer(child(node, 0), "array index");
        memory.setArrayElement(name, index, child(node, 1));
        return "";
    }

    @Override
    public Object visit(ASTArrayPlusAssign node, Object data) {
        String name = (String) node.jjtGetValue();
        int index = integer(child(node, 0), "array index");
        int value = integer(child(node, 1), "+=");
        memory.setArrayElement(name, index, integer(memory.getArrayElement(name, index), "+=") + value);
        return "";
    }

    @Override
    public Object visit(ASTArrayIncrement node, Object data) {
        String name = (String) node.jjtGetValue();
        int index = integer(child(node, 0), "array index");
        memory.setArrayElement(name, index,
                integer(memory.getArrayElement(name, index), "++") + 1);
        return "";
    }

    @Override public Object visit(ASTCallInstr node, Object data) {
        invoke(node);
        return "";
    }

    @Override public Object visit(ASTArguments node, Object data) {
        return evaluateArguments(node);
    }

    @Override
    public Object visit(ASTVarDecl node, Object data) {
        String name = (String) node.jjtGetValue();
        if (node.jjtGetNumChildren() == 0) {
            memory.declVar(name, (Object) null, Type.INT);
        } else {
            Object value = child(node, 0);
            memory.declVar(name, value, inferType(value));
        }
        return "";
    }

    @Override
    public Object visit(ASTConstDecl node, Object data) {
        String name = (String) node.jjtGetValue();
        if (node.jjtGetNumChildren() == 0) {
            memory.declCst(name, (Object) null, Type.INT);
        } else {
            Object value = child(node, 0);
            memory.declCst(name, value, inferType(value));
        }
        return "";
    }

    @Override public Object visit(ASTChaine node, Object data) { return node.jjtGetValue(); }
    @Override public Object visit(ASTNbre node, Object data) { return node.jjtGetValue(); }
    @Override public Object visit(ASTVrai node, Object data) { return Boolean.TRUE; }
    @Override public Object visit(ASTFaux node, Object data) { return Boolean.FALSE; }

    @Override
    public Object visit(ASTEt node, Object data) {
        boolean left = bool(child(node, 0), "&&");
        return left && bool(child(node, 1), "&&");
    }

    @Override
    public Object visit(ASTOu node, Object data) {
        boolean left = bool(child(node, 0), "||");
        return left || bool(child(node, 1), "||");
    }

    @Override
    public Object visit(ASTEqual node, Object data) {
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
        int divisor = integer(child(node, 1), "/");
        if (divisor == 0) throw new ArithmeticException("Division by zero error");
        return integer(child(node, 0), "/") / divisor;
    }
    @Override public Object visit(ASTNon node, Object data) {
        Object value = child(node, 0);
        if (!(value instanceof Boolean result)) {
            throw new RuntimeException("Type error: '!' requires a boolean");
        }
        return !result;
    }
    @Override public Object visit(ASTMoinsUnaire node, Object data) {
        return -integer(child(node, 0), "unary -");
    }
    @Override public Object visit(ASTLength node, Object data) {
        return memory.arrayLength((String) node.jjtGetValue());
    }
    @Override public Object visit(ASTId node, Object data) {
        String name = (String) node.jjtGetValue();
        if (memory.getNature(name) == Nature.TAB) {
            throw new RuntimeException("Array '" + name + "' must be accessed by index");
        }
        try {
            return memory.getVal(name);
        } catch (UninitializedVariableException e) {
            throw new RuntimeException("Variable '" + name + "' is not initialized");
        } catch (UndeclaredVariableException e) {
            throw new RuntimeException("Variable '" + name + "' is not declared");
        }
    }
    @Override public Object visit(ASTCallExpr node, Object data) { return invoke(node); }
    @Override public Object visit(ASTArrayAccess node, Object data) {
        return memory.getArrayElement((String) node.jjtGetValue(),
                integer(child(node, 0), "array index"));
    }

    private void assign(String name, Object value) {
        try {
            memory.affecterVal(name, value);
        } catch (UndeclaredVariableException e) {
            throw new RuntimeException("Variable '" + name + "' is not declared");
        } catch (ConstantReassignmentException e) {
            throw new RuntimeException("Cannot reassign constant '" + name + "'");
        } catch (TypeMismatchException e) {
            throw new RuntimeException("Type mismatch for variable '" + name + "'");
        }
    }
}
