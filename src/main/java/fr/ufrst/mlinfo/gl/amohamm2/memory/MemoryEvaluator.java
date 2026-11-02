package fr.ufrst.mlinfo.gl.amohamm2.memory;

import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.TypeMismatchException;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Utility to evaluate expressions and execute statements that declare, use,
 * and print integer and boolean variables stored in Memory.
 */
public class MemoryEvaluator {

    // Regex patterns for statements
    private static final Pattern PRINT_STMT = Pattern.compile("^(?:print|println|write|writeln)\\s*\\((.+)\\)\\s*;?$");
    private static final Pattern DUMP_STMT = Pattern.compile("^dump\\s*\\(\\s*\\)\\s*$");
    private static final Pattern INT_DECL = Pattern.compile("^int\\s+([a-zA-Z_][a-zA-Z0-9_]*)(?:\\s*=\\s*(.+))?\\s*;?$");
    private static final Pattern BOOL_DECL = Pattern.compile("^boolean\\s+([a-zA-Z_][a-zA-Z0-9_]*)(?:\\s*=\\s*(.+))?\\s*;?$");
    private static final Pattern CST_INT_DECL = Pattern.compile("^(?:final|cst)\\s+int\\s+([a-zA-Z_][a-zA-Z0-9_]*)(?:\\s*=\\s*(.+))?\\s*;?$");
    private static final Pattern CST_BOOL_DECL = Pattern.compile("^(?:final|cst)\\s+boolean\\s+([a-zA-Z_][a-zA-Z0-9_]*)(?:\\s*=\\s*(.+))?\\s*;?$");
    private static final Pattern ASSIGNMENT = Pattern.compile("^([a-zA-Z_][a-zA-Z0-9_]*)\\s*=\\s*(.+)\\s*;?$");

    /**
     * Executes a statement such as variable declaration, assignment, or print.
     */
    public static void execute(String statement, Memory memory) {
        String trimmed = statement.trim();
        while (trimmed.endsWith(";")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1).trim();
        }

        if (DUMP_STMT.matcher(trimmed).matches()) {
            memory.print(memory.dump());
            return;
        }

        // 1. print(...) statement
        Matcher m = PRINT_STMT.matcher(trimmed);
        if (m.matches()) {
            String expr = m.group(1);
            Object result = evaluate(expr, memory);
            memory.print(result);
            return;
        }

        // 2. int declaration: int x = <expr>; or int x;
        m = INT_DECL.matcher(trimmed);
        if (m.matches()) {
            String name = m.group(1);
            String rhs = m.group(2);
            if (rhs != null && !rhs.isBlank()) {
                Object val = evaluate(rhs, memory);
                memory.declVar(name, val, Type.INT);
            } else {
                memory.declVar(name, Type.INT);
            }
            return;
        }

        // 3. boolean declaration: boolean b = <expr>; or boolean b;
        m = BOOL_DECL.matcher(trimmed);
        if (m.matches()) {
            String name = m.group(1);
            String rhs = m.group(2);
            if (rhs != null && !rhs.isBlank()) {
                Object val = evaluate(rhs, memory);
                memory.declVar(name, val, Type.BOOLEAN);
            } else {
                memory.declVar(name, Type.BOOLEAN);
            }
            return;
        }

        // 4. final/cst int declaration
        m = CST_INT_DECL.matcher(trimmed);
        if (m.matches()) {
            String name = m.group(1);
            String rhs = m.group(2);
            Object val = (rhs != null && !rhs.isBlank()) ? evaluate(rhs, memory) : null;
            memory.declCst(name, val, Type.INT);
            return;
        }

        // 5. final/cst boolean declaration
        m = CST_BOOL_DECL.matcher(trimmed);
        if (m.matches()) {
            String name = m.group(1);
            String rhs = m.group(2);
            Object val = (rhs != null && !rhs.isBlank()) ? evaluate(rhs, memory) : null;
            memory.declCst(name, val, Type.BOOLEAN);
            return;
        }

        // 6. Assignment statement: <id> = <expression>
        m = ASSIGNMENT.matcher(trimmed);
        if (m.matches()) {
            String name = m.group(1);
            String expr = m.group(2);
            Object result = evaluate(expr, memory);
            memory.affecterVal(name, result);
            return;
        }

        // 7. Otherwise, treat as an expression
        evaluate(trimmed, memory);
    }

    /**
     * Evaluates a mathematical or logical expression that may reference integer or boolean
     * variables stored in the given Memory.
     */
    public static Object evaluate(String expression, Memory memory) {
        String trimmed = expression.trim();
        while (trimmed.endsWith(";")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1).trim();
        }

        // Strip matching outer parentheses
        while (hasEnclosingParens(trimmed)) {
            trimmed = trimmed.substring(1, trimmed.length() - 1).trim();
        }

        // Boolean literals
        if ("true".equalsIgnoreCase(trimmed)) {
            return Boolean.TRUE;
        }
        if ("false".equalsIgnoreCase(trimmed)) {
            return Boolean.FALSE;
        }

        // Boolean OR (||) - split on top-level operator
        int orIdx = findTopLevelOperator(trimmed, "||");
        if (orIdx != -1) {
            Object left = evaluate(trimmed.substring(0, orIdx), memory);
            Object right = evaluate(trimmed.substring(orIdx + 2), memory);
            if (left instanceof Boolean b1 && right instanceof Boolean b2) {
                return b1 || b2;
            }
            throw new TypeMismatchException("Operands for '||' must be boolean");
        }

        // Boolean AND (&&) - split on top-level operator
        int andIdx = findTopLevelOperator(trimmed, "&&");
        if (andIdx != -1) {
            Object left = evaluate(trimmed.substring(0, andIdx), memory);
            Object right = evaluate(trimmed.substring(andIdx + 2), memory);
            if (left instanceof Boolean b1 && right instanceof Boolean b2) {
                return b1 && b2;
            }
            throw new TypeMismatchException("Operands for '&&' must be boolean");
        }

        // Boolean NOT (!)
        if (trimmed.startsWith("!")) {
            Object sub = evaluate(trimmed.substring(1), memory);
            if (sub instanceof Boolean b) {
                return !b;
            }
            throw new TypeMismatchException("Cannot apply NOT '!' operator to non-boolean value: " + sub);
        }

        // Single identifier lookup
        if (trimmed.matches("^[a-zA-Z_][a-zA-Z0-9_]*$")) {
            return memory.val(trimmed);
        }

        // Single integer literal
        if (trimmed.matches("^-?[0-9]+$")) {
            return Integer.parseInt(trimmed);
        }

        // Arithmetic expression (substituting variables from memory)
        return evaluateArithmetic(trimmed, memory);
    }

    private static boolean hasEnclosingParens(String s) {
        if (!s.startsWith("(") || !s.endsWith(")")) return false;
        int depth = 0;
        for (int i = 0; i < s.length() - 1; i++) {
            char c = s.charAt(i);
            if (c == '(') depth++;
            else if (c == ')') depth--;
            if (depth == 0) return false;
        }
        return depth == 1;
    }

    private static int findTopLevelOperator(String expr, String op) {
        int depth = 0;
        int len = op.length();
        for (int i = 0; i <= expr.length() - len; i++) {
            char c = expr.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
            } else if (depth == 0 && expr.startsWith(op, i)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Evaluates integer arithmetic containing variables, numbers, +, -, *, /.
     */
    public static int evaluateArithmetic(String expr, Memory memory) {
        String substituted = substituteVariables(expr, memory);
        return parseSimpleArithmetic(substituted);
    }

    private static String substituteVariables(String expr, Memory memory) {
        Matcher matcher = Pattern.compile("\\b[a-zA-Z_][a-zA-Z0-9_]*\\b").matcher(expr);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String varName = matcher.group();
            if ("true".equalsIgnoreCase(varName) || "false".equalsIgnoreCase(varName)) {
                continue;
            }
            int val = memory.getIntValue(varName);
            matcher.appendReplacement(sb, String.valueOf(val));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    /**
     * Recursive-descent parser for arithmetic +, -, *, / with operator precedence.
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
