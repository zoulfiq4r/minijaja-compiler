package fr.ufrst.mlinfo.gl.amohamm2;

import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import fr.ufrst.mlinfo.gl.amohamm2.parser.SimpleNode;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

public class AppTest {

    private Object evaluateExpression(String expression) throws Exception {
        ByteArrayInputStream in = new ByteArrayInputStream(
                expression.getBytes(StandardCharsets.UTF_8)
        );

        MiniJajaParser parser = new MiniJajaParser(in);
        SimpleNode root = parser.parse();

        return root.evaluate();
    }

    private int evaluateExpressionInt(String expression) throws Exception {
        Object result = evaluateExpression(expression);

        assertInstanceOf(Integer.class, result,
                "Expected an integer result for: " + expression);

        return (Integer) result;
    }

    private boolean evaluateExpressionBool(String expression)
            throws Exception {
        Object result = evaluateExpression(expression);

        assertInstanceOf(Boolean.class, result,
                "Expected a boolean result for: " + expression);

        return (Boolean) result;
    }


    private SimpleNode parseProgram(String program) throws Exception {
        ByteArrayInputStream in = new ByteArrayInputStream(
            program.getBytes(StandardCharsets.UTF_8)
        );

        MiniJajaParser parser = new MiniJajaParser(in);
        return parser.parseProgram();
    }


    // =========================
    // Arithmetic tests
    // =========================

    @Test
    public void testAddition() throws Exception {
        assertEquals(7, evaluateExpressionInt("5 + 2"));
    }

    @Test
    public void testSubtraction() throws Exception {
        assertEquals(4, evaluateExpressionInt("10 - 6"));
    }

    @Test
    public void testChainedOperations() throws Exception {
        assertEquals(15, evaluateExpressionInt("10 + 8 - 3"));
    }

    @Test
    public void testMultiplication() throws Exception {
        assertEquals(12, evaluateExpressionInt("3 * 4"));
    }

    @Test
    public void testDivision() throws Exception {
        assertEquals(5, evaluateExpressionInt("20 / 4"));
    }

    @Test
    public void testDivisionByZero() {
        ArithmeticException exception = assertThrows(
                ArithmeticException.class,
                () -> evaluateExpressionInt("10 / 0")
        );

        assertEquals("Division by zero error", exception.getMessage());
    }

    @Test
    public void testMathematicalPrecedence() throws Exception {
        assertEquals(14, evaluateExpressionInt("2 + 3 * 4"));
    }

    @Test
    public void testParenthesizedExpression() throws Exception {
        assertEquals(20, evaluateExpressionInt("(2 + 3) * 4"));
    }

    @Test
    public void testUnaryMinus() throws Exception {
        assertEquals(-5, evaluateExpressionInt("-5"));
    }

    @Test
    public void testUnaryMinusExpression() throws Exception {
        assertEquals(-9, evaluateExpressionInt("-(2 + 7)"));
    }

    // =========================
    // Comparison tests
    // =========================

    @Test
    public void testGreaterThanTrue() throws Exception {
        assertTrue(evaluateExpressionBool("5 > 3"));
    }

    @Test
    public void testGreaterThanFalse() throws Exception {
        assertFalse(evaluateExpressionBool("3 > 5"));
    }

    @Test
    public void testGreaterThanEqualValues() throws Exception {
        assertFalse(evaluateExpressionBool("5 > 5"));
    }

    @Test
    public void testEqualTrue() throws Exception {
        assertTrue(evaluateExpressionBool("5 == 5"));
    }

    @Test
    public void testEqualFalse() throws Exception {
        assertFalse(evaluateExpressionBool("5 == 4"));
    }

    @Test
    public void testComparisonWithAddition() throws Exception {
        assertTrue(evaluateExpressionBool("2 + 3 > 4"));
    }

    @Test
    public void testComparisonWithMultiplication() throws Exception {
        assertTrue(evaluateExpressionBool("2 * 3 > 4"));
    }

    @Test
    public void testComparisonPrecedence() throws Exception {
        assertTrue(evaluateExpressionBool("2 + 3 * 4 > 10"));
    }

    // =========================
    // Boolean literal tests
    // =========================

    @Test
    public void testTrueLiteral() throws Exception {
        assertTrue(evaluateExpressionBool("vrai"));
    }

    @Test
    public void testFalseLiteral() throws Exception {
        assertFalse(evaluateExpressionBool("faux"));
    }

    @Test
    public void testBooleanEqualityTrue() throws Exception {
        assertTrue(evaluateExpressionBool("vrai == vrai"));
    }

    @Test
    public void testBooleanEqualityFalse() throws Exception {
        assertFalse(evaluateExpressionBool("vrai == faux"));
    }

    // =========================
    // Logical operator tests
    // =========================

    @Test
    public void testLogicalAndTrue() throws Exception {
        assertTrue(evaluateExpressionBool("vrai && vrai"));
    }

    @Test
    public void testLogicalAndFalse() throws Exception {
        assertFalse(evaluateExpressionBool("vrai && faux"));
    }

    @Test
    public void testLogicalOrTrue() throws Exception {
        assertTrue(evaluateExpressionBool("vrai || faux"));
    }

    @Test
    public void testLogicalOrFalse() throws Exception {
        assertFalse(evaluateExpressionBool("faux || faux"));
    }

    @Test
    public void testLogicalNotTrue() throws Exception {
        assertTrue(evaluateExpressionBool("!faux"));
    }

    @Test
    public void testLogicalNotFalse() throws Exception {
        assertFalse(evaluateExpressionBool("!vrai"));
    }

    @Test
    public void testCombinedLogicalExpression() throws Exception {
        assertTrue(evaluateExpressionBool("5 > 3 && vrai"));
    }

    // =========================
    // Type error tests
    // =========================

    @Test
    public void testInvalidGreaterThanType() {
        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> evaluateExpression("5 > vrai")
        );

        assertEquals(
                "Type error: '>' requires integers",
                exception.getMessage()
        );
    }

    @Test
    public void testInvalidAdditionType() {
        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> evaluateExpression("5 + vrai")
        );

        assertEquals(
                "Type error: '+' requires integers",
                exception.getMessage()
        );
    }

    @Test
    public void testInvalidLogicalAndType() {
        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> evaluateExpression("5 && vrai")
        );

        assertEquals(
                "Type error: '&&' requires booleans",
                exception.getMessage()
        );
    }

    @Test
    public void testInvalidUnaryNotType() {
        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> evaluateExpression("!5")
        );

        assertEquals(
                "Type error: '!' requires a boolean",
                exception.getMessage()
        );
    }

    // ================================
    // SI (IF) tests
    // ================================

    @Test
    void testIfWithoutElse() throws Exception {
        String program =
            "si (5 > 3) {" +
            "} ;";

        SimpleNode root = parseProgram(program);

        assertNotNull(root);
    }

    @Test
    void testIfWithElse() throws Exception {
        String program =
            "si (5 == 5) {" +
            "} sinon {" +
            "} ;";

        SimpleNode root = parseProgram(program);

        assertNotNull(root);
    }

    @Test
    void testIfElseFalseCondition() throws Exception {
        String program =
            "si (5 > 10) {" +
            "} sinon {" +
            "} ;";

        SimpleNode root = parseProgram(program);

        assertNotNull(root);
    }


    // ================================
    // TANTQUE (WHILE) tests
    // ================================

    @Test
    void testWhileLoop() throws Exception {
        String program =
            "tantque (5 > 3) {" +
            "} ;";

        SimpleNode root = parseProgram(program);

        assertNotNull(root);
    }

    @Test
    void testWhileWithFalseCondition() throws Exception {
        String program =
            "tantque (5 > 10) {" +
            "} ;";

        SimpleNode root = parseProgram(program);

        assertNotNull(root);
    }


    // ================================
    // Nested control-flow tests
    // ================================

    @Test
    void testIfInsideWhile() throws Exception {
        String program =
            "tantque (5 > 3) {" +
                "si (2 == 2) {" +
                "} ;" +
            "} ;";

        SimpleNode root = parseProgram(program);

        assertNotNull(root);
    }

    @Test
    void testWhileInsideIf() throws Exception {
        String program =
            "si (5 > 3) {" +
                "tantque (2 == 2) {" +
                "} ;" +
            "} sinon {" +
            "} ;";

        SimpleNode root = parseProgram(program);

        assertNotNull(root);
    }

    @Test
    void testNestedIfElse() throws Exception {
        String program =
            "si (5 > 3) {" +
                "si (2 == 2) {" +
                "} sinon {" +
                "} ;" +
            "} sinon {" +
            "} ;";

        SimpleNode root = parseProgram(program);

        assertNotNull(root);
    }


    // ================================
    // ECRIRE (WRITE) tests
    // ================================

    @Test
    void testWriteNumber() throws Exception {
        String program =
            "ecrire(1);";

        SimpleNode root = parseProgram(program);

        assertNotNull(root);
    }

    @Test
    void testWritelnNumber() throws Exception {
        String program =
            "ecrireln(1);";

        SimpleNode root = parseProgram(program);

        assertNotNull(root);
    }

    @Test
    void testWriteString() throws Exception {
        String program =
            "ecrire(\"Hello MiniJaja\");";

        SimpleNode root = parseProgram(program);

        assertNotNull(root);
    }

    @Test
    void testWritelnString() throws Exception {
        String program =
            "ecrireln(\"Hello MiniJaja\");";

        SimpleNode root = parseProgram(program);

        assertNotNull(root);
    }


    // ================================
    // ECRIRE inside SI / TANTQUE tests
    // ================================

    @Test
    void testWriteInsideIf() throws Exception {
        String program =
            "si (3 > 1) {" +
                "ecrire(1);" +
            "};";

        SimpleNode root = parseProgram(program);

        assertNotNull(root);
    }

    @Test
    void testWritelnInsideIfElse() throws Exception {
        String program =
            "si (3 > 1) {" +
                "ecrireln(\"Vrai\");" +
            "} sinon {" +
                "ecrireln(\"Faux\");" +
            "};";

        SimpleNode root = parseProgram(program);

        assertNotNull(root);
    }

    @Test
    void testWriteInsideWhile() throws Exception {
        String program =
            "tantque (3 > 1) {" +
                "ecrire(1);" +
            "};";

        SimpleNode root = parseProgram(program);

        assertNotNull(root);
    }

    @Test
    void testIfWriteAndWritelnExecution() throws Exception {
        String program =
            "si (3 > 1) {" +
                "ecrire(1);" +
                "ecrireln(\"Hello MiniJaja\");" +
            "};";

        SimpleNode root = parseProgram(program);

        assertEquals(
            "1Hello MiniJaja" + System.lineSeparator(),
            root.evaluate()
        );
    }

}