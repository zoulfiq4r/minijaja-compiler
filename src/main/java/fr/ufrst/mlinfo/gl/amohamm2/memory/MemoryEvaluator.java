package fr.ufrst.mlinfo.gl.amohamm2.memory;

import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.TypeMismatchException;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Utility to evaluate expressions and execute statements that declare and use
 * integer and boolean variables stored in Memory.
 */
public class MemoryEvaluator {

    private static final Pattern INT_DECL_WITH_VAL = Pattern.compile("^\\s*int\\s+([a-zA-Z_][a-zA-Z0-9_]*)\\s*=\\s*(-?[0-9]+)\\s*;?\\s*$");
    private static final Pattern INT_DECL_EMPTY = Pattern.compile("^\\s*int\\s+([a-zA-Z_][a-zA-Z0-9_]*)\\s*;?\\s*$");
    private static final Pattern BOOL_DECL_WITH_VAL = Pattern.compile("^\\s*boolean\\s+([a-zA-Z_][a-zA-Z0-9_]*)\\s*=\\s*(true|false)\\s*;?\\s*$");
    private static final Pattern BOOL_DECL_EMPTY = Pattern.compile("^\\s*boolean\\s+([a-zA-Z_][a-zA-Z0-9_]*)\\s*;?\\s*$");
    private static final Pattern ASSIGNMENT = Pattern.compile("^\\s*([a-zA-Z_][a-zA-Z0-9_]*)\\s*=\\s*(.+?)\\s*;?\\s*$");

    /**
     * Executes a statement such as variable declaration or assignment against the given memory.
     */
    public static void execute(String statement, Memory memory) {
        String trimmed = statement.trim();

        // 1. int variable declaration with initialization
        Matcher m = INT_DECL_WITH_VAL.matcher(trimmed);
        if (m.matches()) {
            String name = m.group(1);
            int val = Integer.parseInt(m.group(2));
            memory.declVar(name, val, Type.INT);
            return;
        }

        // 2. int variable declaration without initialization
        m = INT_DECL_EMPTY.matcher(trimmed);
        if (m.matches()) {
            String name = m.group(1);
            memory.declVar(name, Type.INT);
            return;
        }

        // 3. boolean variable declaration with initialization
        m = BOOL_DECL_WITH_VAL.matcher(trimmed);
        if (m.matches()) {
            String name = m.group(1);
            boolean val = Boolean.parseBoolean(m.group(2));
            memory.declVar(name, val, Type.BOOLEAN);
            return;
        }

        // 4. boolean variable declaration without initialization
        m = BOOL_DECL_EMPTY.matcher(trimmed);
        if (m.matches()) {
            String name = m.group(1);
            memory.declVar(name, Type.BOOLEAN);
            return;
        }

        // 5. Assignment statement: <id> = <expression>;
        m = ASSIGNMENT.matcher(trimmed);
        if (m.matches()) {
            String name = m.group(1);
            String expr = m.group(2);
            Object result = evaluate(expr, memory);
            memory.affecterVal(name, result);
            return;
        }

        throw new IllegalArgumentException("Unrecognized or unsupported statement: " + statement);
    }

    /**
     * Evaluates a mathematical or logical expression that may reference integer or boolean
     * variables stored in the given Memory.
     */
    public static Object evaluate(String expression, Memory memory) {
        String trimmed = expression.trim();

        // Boolean literal checks
        if ("true".equalsIgnoreCase(trimmed)) {
            return true;
        }
        if ("false".equalsIgnoreCase(trimmed)) {
            return false;
        }

        // Boolean NOT
        if (trimmed.startsWith("!")) {
            Object sub = evaluate(trimmed.substring(1), memory);
            if (!(sub instanceof Boolean b)) {
                throw new TypeMismatchException("Cannot apply NOT '!' operator to non-boolean value: " + sub);
            }
            return !b;
        }

        // Boolean OR (||) - evaluated first for lower precedence
        if (trimmed.contains("||")) {
            String[] parts = trimmed.split("\\|\\|", 2);
            Object left = evaluate(parts[0], memory);
            Object right = evaluate(parts[1], memory);
            if (left instanceof Boolean b1 && right instanceof Boolean b2) {
                return b1 || b2;
            }
            throw new TypeMismatchException("Operands for '||' must be boolean");
        }

        // Boolean AND (&&) - higher precedence than ||
        if (trimmed.contains("&&")) {
            String[] parts = trimmed.split("&&", 2);
            Object left = evaluate(parts[0], memory);
            Object right = evaluate(parts[1], memory);
            if (left instanceof Boolean b1 && right instanceof Boolean b2) {
                return b1 && b2;
            }
            throw new TypeMismatchException("Operands for '&&' must be boolean");
        }

        // Single identifier lookup
        if (trimmed.matches("^[a-zA-Z_][a-zA-Z0-9_]*$")) {
            return memory.val(trimmed);
        }

        // Single integer literal
        if (trimmed.matches("^-?[0-9]+$")) {
            return Integer.parseInt(trimmed);
        }

        // Arithmetic evaluation with variables substituted
        return evaluateArithmetic(trimmed, memory);
    }

    /**
     * Evaluates integer arithmetic containing variables, numbers, +, -, *, /.
     */
    public static int evaluateArithmetic(String expr, Memory memory) {
        // Substitute variables with their integer values
        String substituted = substituteVariables(expr, memory);
        return parseSimpleArithmetic(substituted);
    }

    private static String substituteVariables(String expr, Memory memory) {
        Matcher matcher = Pattern.compile("\\b[a-zA-Z_][a-zA-Z0-9_]*\\b").matcher(expr);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String varName = matcher.group();
            int val = memory.getIntValue(varName);
            matcher.appendReplacement(sb, String.valueOf(val));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    /**
     * Basic recursive-descent parser for arithmetic +, -, *, / with operator precedence.
     */
    private static int parseSimpleArithmetic(String expr) {
        return new Object() {
            int pos = -1, ch;

            void nextChar() {
                ch = (++pos < expr.length()) ? expr.charAt(pos) : -1;
            }

            boolean eat(int charToEat) {
                while (ch == ' ' || ch == '\t') nextChar();
                if (ch == charToEat) {
                    nextChar();
                    return true;
                }
                return false;
            }

            int parse() {
                nextChar();
                int x = parseExpression();
                while (ch == ' ' || ch == '\t') nextChar();
                if (pos < expr.length()) throw new IllegalArgumentException("Unexpected character: " + (char) ch);
                return x;
            }

            int parseExpression() {
                int x = parseTerm();
                for (;;) {
                    if (eat('+')) x += parseTerm();
                    else if (eat('-')) x -= parseTerm();
                    else return x;
                }
            }

            int parseTerm() {
                int x = parseFactor();
                for (;;) {
                    if (eat('*')) x *= parseFactor();
                    else if (eat('/')) {
                        int divisor = parseFactor();
                        if (divisor == 0) throw new ArithmeticException("Division by zero error");
                        x /= divisor;
                    } else return x;
                }
            }

            int parseFactor() {
                if (eat('+')) return parseFactor();
                if (eat('-')) return -parseFactor();

                int x;
                int startPos = this.pos;
                if (eat('(')) {
                    x = parseExpression();
                    if (!eat(')')) throw new IllegalArgumentException("Missing closing parenthesis");
                } else if ((ch >= '0' && ch <= '9')) {
                    while (ch >= '0' && ch <= '9') nextChar();
                    x = Integer.parseInt(expr.substring(startPos, this.pos).trim());
                } else {
                    throw new IllegalArgumentException("Unexpected token near position " + pos);
                }
                return x;
            }
        }.parse();
    }
}
