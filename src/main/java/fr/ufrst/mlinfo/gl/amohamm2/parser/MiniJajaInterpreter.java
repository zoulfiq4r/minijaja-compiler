package fr.ufrst.mlinfo.gl.amohamm2.parser;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class MiniJajaInterpreter {
    private final Map<String, SimpleNode> methods = new LinkedHashMap<>();
    private final Deque<Frame> frames = new ArrayDeque<>();
    private final StringBuilder output = new StringBuilder();

    public Object execute(SimpleNode program) {
        if (program.jjtGetNumChildren() == 0) {
            throw new IllegalStateException("The program is empty.");
        }

        SimpleNode first = child(program, 0);
        if (!first.toString().equals("MethodDeclaration")) {
            return evaluate(first);
        }

        for (int i = 0; i < program.jjtGetNumChildren(); i++) {
            SimpleNode method = child(program, i);
            String name = (String) method.jjtGetValue();
            if (methods.putIfAbsent(name, method) != null) {
                throw new IllegalStateException("Duplicate method: " + name);
            }
        }

        callMethod("main", List.of());
        return output.toString();
    }

    private Object evaluate(SimpleNode node) {
        return switch (node.toString()) {
            case "Nbre", "Vrai", "Faux" -> node.jjtGetValue() == null
                    ? node.evaluate() : node.jjtGetValue();
            case "Identifier" -> readVariable((String) node.jjtGetValue());
            case "Plus" -> integerOperation(node, "+");
            case "Moins" -> integerOperation(node, "-");
            case "Mult" -> integerOperation(node, "*");
            case "Div" -> integerOperation(node, "/");
            case "MoinsUnaire" -> -requireInteger(evaluate(child(node, 0)), "-");
            case "GreaterThan" -> requireInteger(evaluate(child(node, 0)), ">")
                    > requireInteger(evaluate(child(node, 1)), ">");
            case "Equal" -> equal(
                    evaluate(child(node, 0)),
                    evaluate(child(node, 1))
            );
            case "Et" -> logicalAnd(node);
            case "Ou" -> logicalOr(node);
            case "Non" -> logicalNot(node);
            case "MethodCall" -> callMethod(
                    (String) node.jjtGetValue(),
                    evaluateArguments(node)
            );
            default -> throw new IllegalStateException(
                    "Cannot evaluate " + node
            );
        };
    }

    private Object integerOperation(SimpleNode node, String operator) {
        int left = requireInteger(evaluate(child(node, 0)), operator);
        int right = requireInteger(evaluate(child(node, 1)), operator);
        return switch (operator) {
            case "+" -> left + right;
            case "-" -> left - right;
            case "*" -> left * right;
            case "/" -> {
                if (right == 0) {
                    throw new ArithmeticException("Division by zero error");
                }
                yield left / right;
            }
            default -> throw new IllegalArgumentException(
                    "Unsupported operator: " + operator
            );
        };
    }

    private boolean logicalAnd(SimpleNode node) {
        boolean left = requireBoolean(evaluate(child(node, 0)), "&&");
        return left && requireBoolean(evaluate(child(node, 1)), "&&");
    }

    private boolean logicalNot(SimpleNode node) {
        Object value = evaluate(child(node, 0));
        if (!(value instanceof Boolean bool)) {
            throw new IllegalStateException(
                    "Type error: '!' requires a boolean"
            );
        }
        return !bool;
    }

    private boolean logicalOr(SimpleNode node) {
        boolean left = requireBoolean(evaluate(child(node, 0)), "||");
        return left || requireBoolean(evaluate(child(node, 1)), "||");
    }

    private boolean equal(Object left, Object right) {
        if (left == null || right == null || !left.getClass().equals(right.getClass())) {
            throw new IllegalStateException(
                    "Type error: '==' requires compatible types"
            );
        }
        return left.equals(right);
    }

    private List<Object> evaluateArguments(SimpleNode methodCall) {
        List<Object> arguments = new ArrayList<>();
        if (methodCall.jjtGetNumChildren() == 0) {
            return arguments;
        }
        SimpleNode argumentList = child(methodCall, 0);
        for (int i = 0; i < argumentList.jjtGetNumChildren(); i++) {
            arguments.add(evaluate(child(argumentList, i)));
        }
        return arguments;
    }

    private Object callMethod(String name, List<Object> arguments) {
        SimpleNode method = methods.get(name);
        if (method == null) {
            throw new IllegalStateException("Unknown method: " + name);
        }

        SimpleNode body = child(method, method.jjtGetNumChildren() - 1);
        List<SimpleNode> parameters = new ArrayList<>();
        for (int i = 1; i < method.jjtGetNumChildren() - 1; i++) {
            SimpleNode candidate = child(method, i);
            if (candidate.toString().equals("Parameter")) {
                parameters.add(candidate);
            }
        }
        if (parameters.size() != arguments.size()) {
            throw new IllegalStateException(
                    "Method " + name + " expects " + parameters.size()
                            + " argument(s), got " + arguments.size()
            );
        }

        Frame frame = new Frame();
        for (int i = 0; i < parameters.size(); i++) {
            SimpleNode parameter = parameters.get(i);
            String parameterName = (String) parameter.jjtGetValue();
            String type = (String) child(parameter, 0).jjtGetValue();
            Object value = arguments.get(i);
            requireType(value, type, "parameter " + parameterName);
            if (frame.scopes.peek().putIfAbsent(
                    parameterName,
                    new Binding(type, value)
            ) != null) {
                throw new IllegalStateException(
                        "Duplicate parameter: " + parameterName
                );
            }
        }

        frames.push(frame);
        try {
            Object result = null;
            try {
                executeBlock(body);
            } catch (ReturnSignal returned) {
                result = returned.value;
            }

            String returnType = (String) child(method, 0).jjtGetValue();
            if (returnType.equals("void")) {
                if (result != null) {
                    throw new IllegalStateException(
                            "Void method " + name + " cannot return a value."
                    );
                }
                return null;
            }
            if (result == null) {
                throw new IllegalStateException(
                        "Method " + name + " must return " + returnType + "."
                );
            }
            requireType(result, returnType, "return value of " + name);
            return result;
        } finally {
            frames.pop();
        }
    }

    private void executeBlock(SimpleNode block) {
        Frame frame = currentFrame();
        frame.scopes.push(new LinkedHashMap<>());
        try {
            for (int i = 0; i < block.jjtGetNumChildren(); i++) {
                executeStatement(child(block, i));
            }
        } finally {
            frame.scopes.pop();
        }
    }

    private void executeStatement(SimpleNode statement) {
        switch (statement.toString()) {
            case "EmptyStatement" -> { }
            case "Block" -> executeBlock(statement);
            case "VariableDeclaration" -> declareVariable(statement);
            case "AssignmentStatement" -> assignVariable(statement);
            case "MethodCall" -> evaluate(statement);
            case "WriteStatement" -> output.append(
                    String.valueOf(evaluate(child(statement, 0)))
            );
            case "WritelnStatement" -> output.append(
                    String.valueOf(evaluate(child(statement, 0)))
            ).append(System.lineSeparator());
            case "ReturnStatement" -> throw new ReturnSignal(
                    statement.jjtGetNumChildren() == 0
                            ? null : evaluate(child(statement, 0))
            );
            case "IfStatement" -> executeIf(statement);
            case "WhileStatement" -> executeWhile(statement);
            default -> throw new IllegalStateException(
                    "Cannot execute " + statement
            );
        }
    }

    private void declareVariable(SimpleNode declaration) {
        String name = (String) declaration.jjtGetValue();
        String type = (String) child(declaration, 0).jjtGetValue();
        Map<String, Binding> scope = currentFrame().scopes.peek();
        if (scope.containsKey(name)) {
            throw new IllegalStateException("Variable already declared: " + name);
        }
        Object value = declaration.jjtGetNumChildren() > 1
                ? evaluate(child(declaration, 1)) : null;
        if (value != null) {
            requireType(value, type, "variable " + name);
        }
        scope.put(name, new Binding(type, value));
    }

    private void assignVariable(SimpleNode assignment) {
        String name = (String) assignment.jjtGetValue();
        Binding binding = findVariable(name);
        Object value = evaluate(child(assignment, 0));
        requireType(value, binding.type, "variable " + name);
        binding.value = value;
    }

    private void executeIf(SimpleNode statement) {
        boolean condition = requireBoolean(
                evaluate(child(statement, 0)),
                "if"
        );
        if (condition) {
            executeBlock(child(statement, 1));
        } else if (statement.jjtGetNumChildren() > 2) {
            executeBlock(child(statement, 2));
        }
    }

    private void executeWhile(SimpleNode statement) {
        while (requireBoolean(evaluate(child(statement, 0)), "while")) {
            executeBlock(child(statement, 1));
        }
    }

    private Object readVariable(String name) {
        Binding binding = findVariable(name);
        if (binding.value == null) {
            throw new IllegalStateException("Variable is uninitialized: " + name);
        }
        return binding.value;
    }

    private Binding findVariable(String name) {
        for (Map<String, Binding> scope : currentFrame().scopes) {
            Binding binding = scope.get(name);
            if (binding != null) {
                return binding;
            }
        }
        throw new IllegalStateException("Unknown variable: " + name);
    }

    private Frame currentFrame() {
        Frame frame = frames.peek();
        if (frame == null) {
            throw new IllegalStateException("No method is currently executing.");
        }
        return frame;
    }

    private static void requireType(Object value, String type, String location) {
        boolean valid = switch (type) {
            case "int" -> value instanceof Integer;
            case "boolean" -> value instanceof Boolean;
            case "void" -> value == null;
            default -> false;
        };
        if (!valid) {
            throw new IllegalStateException(
                    "Type error: " + location + " requires " + type
            );
        }
    }

    private static int requireInteger(Object value, String operator) {
        if (!(value instanceof Integer integer)) {
            throw new IllegalStateException(
                    "Type error: '" + operator + "' requires integers"
            );
        }
        return integer;
    }

    private static boolean requireBoolean(Object value, String operator) {
        if (!(value instanceof Boolean bool)) {
            throw new IllegalStateException(
                    "Type error: '" + operator + "' requires booleans"
            );
        }
        return bool;
    }

    private static SimpleNode child(SimpleNode node, int index) {
        return (SimpleNode) node.jjtGetChild(index);
    }

    private static final class Frame {
        private final Deque<Map<String, Binding>> scopes = new ArrayDeque<>();

        private Frame() {
            scopes.push(new LinkedHashMap<>());
        }
    }

    private static final class Binding {
        private final String type;
        private Object value;

        private Binding(String type, Object value) {
            this.type = type;
            this.value = value;
        }
    }

    private static final class ReturnSignal extends RuntimeException {
        private final Object value;

        private ReturnSignal(Object value) {
            super(null, null, false, false);
            this.value = value;
        }
    }
}
