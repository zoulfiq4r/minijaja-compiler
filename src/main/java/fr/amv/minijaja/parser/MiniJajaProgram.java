package fr.amv.minijaja.parser;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

// This class stores a parsed program and runs its simple integer instructions.
public class MiniJajaProgram {
    private final List<Statement> statements;

    public MiniJajaProgram(List<Statement> statements) {
        this.statements = statements;
    }

    public String execute() {
        Map<String, Integer> variables = new HashMap<>();
        StringBuilder output = new StringBuilder();

        for (Statement statement : statements) {
            statement.execute(variables, output);
        }
        return output.toString().trim();
    }

    public interface Statement {
        void execute(Map<String, Integer> variables, StringBuilder output);
    }

    public interface Expression {
        int evaluate(Map<String, Integer> variables);
    }

    public static class Declaration implements Statement {
        private final String name;
        private final Expression expression;

        public Declaration(String name, Expression expression) {
            this.name = name;
            this.expression = expression;
        }

        @Override
        public void execute(Map<String, Integer> variables, StringBuilder output) {
            variables.put(name, expression.evaluate(variables));
        }
    }

    public static class Assignment implements Statement {
        private final String name;
        private final Expression expression;

        public Assignment(String name, Expression expression) {
            this.name = name;
            this.expression = expression;
        }

        @Override
        public void execute(Map<String, Integer> variables, StringBuilder output) {
            if (!variables.containsKey(name)) {
                throw new IllegalArgumentException("Unknown variable: " + name);
            }
            variables.put(name, expression.evaluate(variables));
        }
    }

    public static class Print implements Statement {
        private final Expression expression;

        public Print(Expression expression) {
            this.expression = expression;
        }

        @Override
        public void execute(Map<String, Integer> variables, StringBuilder output) {
            if (output.length() > 0) {
                output.append(System.lineSeparator());
            }
            output.append(expression.evaluate(variables));
        }
    }

    public static class Number implements Expression {
        private final int value;

        public Number(int value) {
            this.value = value;
        }

        @Override
        public int evaluate(Map<String, Integer> variables) {
            return value;
        }
    }

    public static class Variable implements Expression {
        private final String name;

        public Variable(String name) {
            this.name = name;
        }

        @Override
        public int evaluate(Map<String, Integer> variables) {
            Integer value = variables.get(name);
            if (value == null) {
                throw new IllegalArgumentException("Unknown variable: " + name);
            }
            return value;
        }
    }

    public static class BinaryExpression implements Expression {
        private final Expression left;
        private final String operator;
        private final Expression right;

        public BinaryExpression(Expression left, String operator, Expression right) {
            this.left = left;
            this.operator = operator;
            this.right = right;
        }

        @Override
        public int evaluate(Map<String, Integer> variables) {
            int leftValue = left.evaluate(variables);
            int rightValue = right.evaluate(variables);
            return operator.equals("+") ? leftValue + rightValue : leftValue - rightValue;
        }
    }
}
