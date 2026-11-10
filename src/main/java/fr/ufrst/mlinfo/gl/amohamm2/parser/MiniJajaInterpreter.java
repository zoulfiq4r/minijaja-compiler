package fr.ufrst.mlinfo.gl.amohamm2.parser;

import fr.ufrst.mlinfo.gl.amohamm2.memory.Memory;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Type;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Nature;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.*;

/** Evaluates MiniJaja ASTs using JJTree's generated visitor interface. */
public final class MiniJajaInterpreter implements MiniJajaParserVisitor {

    private final Memory memory = new Memory();

    private Object child(SimpleNode node, int index) {
        return ((Node) node.jjtGetChild(index)).jjtAccept(this, null);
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

    @Override public Object visit(SimpleNode node, Object data) {
        Object result = null;
        for (int i = 0; i < node.jjtGetNumChildren(); i++) result = child(node, i);
        return result;
    }

    @Override public Object visit(ASTparse node, Object data) { return child(node, 0); }
    @Override public Object visit(ASTparseProgram node, Object data) { return child(node, 0); }

    @Override public Object visit(ASTInstrs node, Object data) {
        StringBuilder output = new StringBuilder();
        for (int i = 0; i < node.jjtGetNumChildren(); i++) {
            Object result = child(node, i);
            if (result != null) output.append(result);
        }
        return output.toString();
    }

    @Override public Object visit(ASTSi node, Object data) {
        if (bool(child(node, 0), "if")) return child(node, 1);
        return node.jjtGetNumChildren() > 2 ? child(node, 2) : "";
    }

    @Override public Object visit(ASTTantque node, Object data) {
        StringBuilder output = new StringBuilder();
        while (bool(child(node, 0), "while")) {
            Object result = child(node, 1);
            if (result != null) output.append(result);
        }
        return output.toString();
    }

    @Override public Object visit(ASTEcrire node, Object data) { return String.valueOf(child(node, 0)); }
    @Override public Object visit(ASTEcrireln node, Object data) {
        return String.valueOf(child(node, 0)) + System.lineSeparator();
    }

    @Override public Object visit(ASTChaine node, Object data) { return node.jjtGetValue(); }
    @Override public Object visit(ASTNbre node, Object data) { return node.jjtGetValue(); }
    @Override public Object visit(ASTVrai node, Object data) { return Boolean.TRUE; }
    @Override public Object visit(ASTFaux node, Object data) { return Boolean.FALSE; }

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
        int left = integer(child(node, 0), ">");
        int right = integer(child(node, 1), ">");
        return left > right;
    }

    @Override public Object visit(ASTPlus node, Object data) {
        int left = integer(child(node, 0), "+");
        int right = integer(child(node, 1), "+");
        return left + right;
    }

    @Override public Object visit(ASTMoins node, Object data) {
        int left = integer(child(node, 0), "-");
        int right = integer(child(node, 1), "-");
        return left - right;
    }

    @Override public Object visit(ASTMult node, Object data) {
        int left = integer(child(node, 0), "*");
        int right = integer(child(node, 1), "*");
        return left * right;
    }

    @Override public Object visit(ASTDiv node, Object data) {
        int left = integer(child(node, 0), "/");
        int right = integer(child(node, 1), "/");
        if (right == 0) throw new ArithmeticException("Division by zero error");
        return left / right;
    }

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

    // Variable reference: x
    @Override public Object visit(ASTId node, Object data) {
        String name = (String) node.jjtGetValue();
        try {
            return memory.getVal(name);
        } catch (UninitializedVariableException e) {
            throw new RuntimeException("Variable '" + name + "' is not initialized");
        } catch (UndeclaredVariableException e) {
            throw new RuntimeException("Variable '" + name + "' is not declared");
        }
    }

    // Variable declaration: var x = 5; or var x;
    @Override public Object visit(ASTVarDecl node, Object data) {
        String name = (String) node.jjtGetValue();
        int numChildren = node.jjtGetNumChildren();

        if (numChildren == 0) {
            // var x; (uninitialized)
            memory.declVar(name, (Object) null, Type.INT); // default to INT, type will be inferred on first assign
        } else {
            // var x = expr;
            Object value = child(node, 0);
            Type type = inferType(value);
            memory.declVar(name, value, type);
        }
        return "";
    }

    // Constant declaration: const x = 5; or const x; or const int x = 5; or const int x; or const boolean flag = true; or const boolean flag;
    @Override public Object visit(ASTConstDecl node, Object data) {
        String value = (String) node.jjtGetValue();

        // Parse name and optional type: "name" or "name|int" or "name|boolean"
        String name;
        Type declaredType = null;
        if (value.contains("|")) {
            String[] parts = value.split("\\|", 2);
            name = parts[0];
            String typeStr = parts[1];
            if ("int".equals(typeStr)) declaredType = Type.INT;
            else if ("boolean".equals(typeStr)) declaredType = Type.BOOLEAN;
        } else {
            name = value;
        }

        int numChildren = node.jjtGetNumChildren();

        if (numChildren == 0) {
            // const x; or const int x; or const boolean flag;
            Type type = (declaredType != null) ? declaredType : Type.INT;
            memory.declCst(name, (Object) null, type);
        } else {
            // const x = expr; or const int x = expr; or const boolean flag = expr;
            Object initValue = child(node, 0);
            Type type = (declaredType != null) ? declaredType : inferType(initValue);

            if (!type.isCompatible(initValue)) {
                throw new RuntimeException("Type error: cannot assign " +
                    (initValue != null ? initValue.getClass().getSimpleName() : "null") + " to constant '" + name + "' of type " + type.name().toLowerCase());
            }
            memory.declCst(name, initValue, type);
        }
        return "";
    }

    // Assignment: x = 5;
    @Override public Object visit(ASTAffect node, Object data) {
        String name = (String) node.jjtGetValue();
        Object value = child(node, 0);

        // Type check: if variable exists, ensure compatible type
        if (memory.contient(name)) {
            Type varType = memory.sorte(name);
            if (value != null && !varType.isCompatible(value)) {
                throw new RuntimeException("Type error: cannot assign " + value.getClass().getSimpleName() +
                    " to variable '" + name + "' of type " + varType);
            }
        }

        try {
            memory.affecterVal(name, value);
        } catch (UndeclaredVariableException e) {
            throw new RuntimeException("Variable '" + name + "' is not declared");
        } catch (ConstantReassignmentException e) {
            throw new RuntimeException("Cannot reassign constant '" + name + "'");
        } catch (TypeMismatchException e) {
            throw new RuntimeException("Type mismatch for variable '" + name + "'");
        }
        return "";
    }

    private Type inferType(Object value) {
        if (value instanceof Integer) return Type.INT;
        if (value instanceof Boolean) return Type.BOOLEAN;
        return Type.INT; // default
    }

    // Typed variable declaration: int x = 5; or int x;
    @Override public Object visit(ASTTypedVarDeclInt node, Object data) {
        String name = (String) node.jjtGetValue();
        int numChildren = node.jjtGetNumChildren();

        if (numChildren == 0) {
            // int x; (uninitialized)
            memory.declVar(name, (Object) null, Type.INT);
        } else {
            // int x = expr;
            Object value = child(node, 0);
            if (!Type.INT.isCompatible(value)) {
                throw new RuntimeException("Type error: cannot assign " +
                    (value != null ? value.getClass().getSimpleName() : "null") + " to variable '" + name + "' of type int");
            }
            memory.declVar(name, value, Type.INT);
        }
        return "";
    }

    // Typed variable declaration: boolean flag = true; or boolean flag;
    @Override public Object visit(ASTTypedVarDeclBoolean node, Object data) {
        String name = (String) node.jjtGetValue();
        int numChildren = node.jjtGetNumChildren();

        if (numChildren == 0) {
            // boolean flag; (uninitialized)
            memory.declVar(name, (Object) null, Type.BOOLEAN);
        } else {
            // boolean flag = expr;
            Object value = child(node, 0);
            if (!Type.BOOLEAN.isCompatible(value)) {
                throw new RuntimeException("Type error: cannot assign " +
                    (value != null ? value.getClass().getSimpleName() : "null") + " to variable '" + name + "' of type boolean");
            }
            memory.declVar(name, value, Type.BOOLEAN);
        }
        return "";
    }

    }