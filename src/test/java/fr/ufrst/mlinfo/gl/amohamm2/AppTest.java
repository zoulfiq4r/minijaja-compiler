
package fr.ufrst.mlinfo.gl.amohamm2;

import fr.ufrst.mlinfo.gl.amohamm2.memory.Memory;
import fr.ufrst.mlinfo.gl.amohamm2.memory.MemoryEvaluator;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Nature;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Quadruplet;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Type;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.AlreadyDeclaredException;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.ConstantReassignmentException;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.TypeMismatchException;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.UndeclaredVariableException;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.UninitializedVariableException;
import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import fr.ufrst.mlinfo.gl.amohamm2.parser.SimpleNode;
import org.junit.jupiter.api.BeforeEach;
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
        assertTrue(evaluateExpressionBool("true"));
    }

    @Test
    public void testFalseLiteral() throws Exception {
        assertFalse(evaluateExpressionBool("false"));
    }

    @Test
    public void testBooleanEqualityTrue() throws Exception {
        assertTrue(evaluateExpressionBool("true == true"));
    }

    @Test
    public void testBooleanEqualityFalse() throws Exception {
        assertFalse(evaluateExpressionBool("true == false"));
    }

    // =========================
    // Logical operator tests
    // =========================

    @Test
    public void testLogicalAndTrue() throws Exception {
        assertTrue(evaluateExpressionBool("true && true"));
    }

    @Test
    public void testLogicalAndFalse() throws Exception {
        assertFalse(evaluateExpressionBool("true && false"));
    }

    @Test
    public void testLogicalOrTrue() throws Exception {
        assertTrue(evaluateExpressionBool("true || false"));
    }

    @Test
    public void testLogicalOrFalse() throws Exception {
        assertFalse(evaluateExpressionBool("false || false"));
    }

    @Test
    public void testLogicalNotTrue() throws Exception {
        assertTrue(evaluateExpressionBool("!false"));
    }

    @Test
    public void testLogicalNotFalse() throws Exception {
        assertFalse(evaluateExpressionBool("!true"));
    }

    @Test
    public void testCombinedLogicalExpression() throws Exception {
        assertTrue(evaluateExpressionBool("5 > 3 && true"));
    }

    // =========================
    // Type error tests
    // =========================

    @Test
    public void testInvalidGreaterThanType() {
        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> evaluateExpression("5 > true")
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
                () -> evaluateExpression("5 + true")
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
                () -> evaluateExpression("5 && true")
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
}