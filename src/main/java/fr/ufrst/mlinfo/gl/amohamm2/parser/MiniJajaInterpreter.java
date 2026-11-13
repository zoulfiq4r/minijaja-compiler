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
        if (bool(child(node, 0), "si")) return child(node, 1);
        return node.jjtGetNumChildren() > 2 ? child(node, 2) : "";
    }

    @Override public Object visit(ASTTantque node, Object data) {
        StringBuilder output = new StringBuilder();
        while (bool(child(node, 0), "tantque")) {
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
    @Override public Object visit(ASTNombre node, Object data) { return node.jjtGetValue(); }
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

    @Override public Object visit(ASTEgal node, Object data) {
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

    @Override public Object visit(ASTSup node, Object data) {
        int left = integer(child(node, 0), ">");
        int right = integer(child(node, 1), ">");
        return left > right;
    }

    @Override public Object visit(ASTInf node, Object data) {
        int left = integer(child(node, 0), "<");
        int right = integer(child(node, 1), "<");
        return left < right;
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
    @Override public Object visit(ASTIdent node, Object data) {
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

    // Constant declaration: const x = 5; or const x; or const entier x = 5; or const entier x; or const booleen flag = vrai; or const booleen flag;
    @Override public Object visit(ASTConstDecl node, Object data) {
        String value = (String) node.jjtGetValue();

        // Parse name and optional type: "name" or "name|entier" or "name|booleen"
        String name;
        Type declaredType = null;
        if (value.contains("|")) {
            String[] parts = value.split("\\|", 2);
            name = parts[0];
            String typeStr = parts[1];
            if ("entier".equals(typeStr)) declaredType = Type.INT;
            else if ("booleen".equals(typeStr)) declaredType = Type.BOOLEAN;
        } else {
            name = value;
        }

        int numChildren = node.jjtGetNumChildren();

        if (numChildren == 0) {
            // const x; or const entier x; or const booleen flag;
            Type type = (declaredType != null) ? declaredType : Type.INT;
            memory.declCst(name, (Object) null, type);
        } else {
            // const x = expr; or const entier x = expr; or const booleen flag = expr;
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

    // Typed array declarations: entier tab[10]; booleen flags[5];
    // Value format: "name|entier_tab" or "name|booleen_tab"
    @Override public Object visit(ASTTabDecl node, Object data) {
        String value = (String) node.jjtGetValue();
        String[] parts = value.split("\\|", 2);
        String name = parts[0];
        String typeStr = parts.length > 1 ? parts[1] : "entier";
        Type type = typeStr.contains("entier") ? Type.INT : Type.BOOLEAN;

        int numChildren = node.jjtGetNumChildren();
        if (numChildren != 1) {
            throw new RuntimeException("Array declaration requires size expression");
        }
        Object sizeObj = child(node, 0);
        int size = integer(sizeObj, "array size");
        if (size < 0) {
            throw new RuntimeException("Array size must be non-negative");
        }
        memory.declTab(name, size, type);
        return "";
    }

    // Typed variable declarations: entier x = 5; entier x; booleen flag = vrai; booleen flag;
    // Value format: "name|entier_var" or "name|booleen_var"
    @Override public Object visit(ASTVarDeclTyped node, Object data) {
        String value = (String) node.jjtGetValue();
        String[] parts = value.split("\\|", 2);
        String name = parts[0];
        String typeStr = parts.length > 1 ? parts[1] : "entier";
        Type type = typeStr.contains("entier") ? Type.INT : Type.BOOLEAN;

        int numChildren = node.jjtGetNumChildren();
        if (numChildren == 0) {
            // Uninitialized: entier x; or booleen flag;
            memory.declVar(name, (Object) null, type);
        } else {
            // Initialized: entier x = expr; or booleen flag = expr;
            Object initValue = child(node, 0);
            if (!type.isCompatible(initValue)) {
                throw new RuntimeException("Type error: cannot assign " +
                    (initValue != null ? initValue.getClass().getSimpleName() : "null") + " to variable '" + name + "' of type " + type.name().toLowerCase());
            }
            memory.declVar(name, initValue, type);
        }
        return "";
    }

    // Array assignment: tab[i] = 5;
    @Override public Object visit(ASTArrayAssign node, Object data) {
        String name = (String) node.jjtGetValue();
        int numChildren = node.jjtGetNumChildren();

        if (numChildren != 2) {
            throw new RuntimeException("Array assignment requires index and value");
        }
        Object indexObj = child(node, 0);
        Object valueObj = child(node, 1);

        int index = integer(indexObj, "array index");

        // Type check: array must exist and value must match element type
        if (memory.contient(name)) {
            Type arrayType = memory.sorte(name);
            if (valueObj != null && !arrayType.isCompatible(valueObj)) {
                throw new RuntimeException("Type error: cannot assign " + valueObj.getClass().getSimpleName() +
                    " to array '" + name + "' of element type " + arrayType);
            }
        }

        try {
            memory.setArrayElement(name, index, valueObj);
        } catch (UndeclaredVariableException e) {
            throw new RuntimeException("Array '" + name + "' is not declared");
        } catch (MemoryException e) {
            throw new RuntimeException(e.getMessage());
        }
        return "";
    }

    // Array access: tab[i]
    @Override public Object visit(ASTAccesTab node, Object data) {
        String name = (String) node.jjtGetValue();
        int numChildren = node.jjtGetNumChildren();

        if (numChildren != 1) {
            throw new RuntimeException("Array access requires index expression");
        }
        Object indexObj = child(node, 0);
        int index = integer(indexObj, "array index");

        try {
            return memory.getArrayElement(name, index);
        } catch (UndeclaredVariableException e) {
            throw new RuntimeException("Array '" + name + "' is not declared");
        } catch (UninitializedVariableException e) {
            throw new RuntimeException("Array element '" + name + "[" + index + "]' is not initialized");
        } catch (MemoryException e) {
            throw new RuntimeException(e.getMessage());
        }
    }

    // Array length: longueur(tab)
    @Override public Object visit(ASTLongueur node, Object data) {
        String name = (String) node.jjtGetValue();

        try {
            return memory.arrayLength(name);
        } catch (UndeclaredVariableException e) {
            throw new RuntimeException("Array '" + name + "' is not declared");
        } catch (MemoryException e) {
            throw new RuntimeException(e.getMessage());
        }
    }

}