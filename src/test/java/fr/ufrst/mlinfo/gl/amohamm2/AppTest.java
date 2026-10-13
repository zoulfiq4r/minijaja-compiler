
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

    private Memory memory;

    @BeforeEach
    public void setUp() {
        memory = new Memory();
    }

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

    // =========================================================
    // Memory & Variable Management Tests (Integer & Boolean)=> HUNAIN
    // =========================================================

    @Test
    public void testDeclareAndUseIntegerVariable() {
        // Declare an integer variable and check its value and type
        memory.declVar("x", 42, Type.INT);

        assertEquals(42, memory.getIntValue("x"));
        assertEquals(Type.INT, memory.getType("x"));
        assertEquals(Nature.VAR, memory.getNature("x"));
    }

    @Test
    public void testDeclareAndUseBooleanVariable() {
        // Declare boolean variables and check their values
        memory.declVar("isActive", true, Type.BOOLEAN);
        memory.declVar("isFinished", false, Type.BOOLEAN);

        assertTrue(memory.getBooleanValue("isActive"));
        assertFalse(memory.getBooleanValue("isFinished"));
        assertEquals(Type.BOOLEAN, memory.getType("isActive"));
    }

    @Test
    public void testUpdateVariableValue() {
        // Ensure variable values can be updated cleanly via affecterVal / assignVal
        memory.declVar("counter", 1, Type.INT);
        assertEquals(1, memory.getIntValue("counter"));

        memory.affecterVal("counter", 10);
        assertEquals(10, memory.getIntValue("counter"));

        memory.declVar("flag", false, Type.BOOLEAN);
        memory.affecterVal("flag", true);
        assertTrue(memory.getBooleanValue("flag"));
    }

    @Test
    public void testTypeMismatchOnDeclaration() {
        // Assigning a boolean literal to an integer variable at declaration time should fail
        assertThrows(TypeMismatchException.class, () -> {
            memory.declVar("x", true, Type.INT);
        });

        // Assigning an integer to a boolean variable should also fail
        assertThrows(TypeMismatchException.class, () -> {
            memory.declVar("flag", 123, Type.BOOLEAN);
        });
    }

    @Test
    public void testTypeMismatchOnAssignment() {
        // Initial declaration is valid, but changing type later must be blocked
        memory.declVar("score", 100, Type.INT);

        assertThrows(TypeMismatchException.class, () -> {
            memory.affecterVal("score", false);
        });
    }

    @Test
    public void testUndeclaredVariableAccess() {
        // Trying to read or write a variable that was never declared
        assertThrows(UndeclaredVariableException.class, () -> {
            memory.val("unknownVar");
        });

        assertThrows(UndeclaredVariableException.class, () -> {
            memory.affecterVal("unknownVar", 50);
        });
    }

    @Test
    public void testDuplicateDeclarationInSameScope() {
        // Declaring the same variable twice in the same scope is prohibited
        memory.declVar("total", 0, Type.INT);

        assertThrows(AlreadyDeclaredException.class, () -> {
            memory.declVar("total", 10, Type.INT);
        });
    }

    @Test
    public void testUninitializedVariableRead() {
        // Declaring a variable without an initial value and attempting to read it before assignment
        memory.declVar("uninit", Type.INT);

        assertThrows(UninitializedVariableException.class, () -> {
            memory.getIntValue("uninit");
        });

        // After assigning a value, it can be read normally
        memory.affecterVal("uninit", 77);
        assertEquals(77, memory.getIntValue("uninit"));
    }

    @Test
    public void testConstantDeclarationAndImmutability() {
        // Constants (final) cannot be reassigned once defined
        memory.declCst("MAX_SIZE", 100, Type.INT);
        assertEquals(100, memory.getIntValue("MAX_SIZE"));
        assertEquals(Nature.CST, memory.getNature("MAX_SIZE"));

        assertThrows(ConstantReassignmentException.class, () -> {
            memory.affecterVal("MAX_SIZE", 200);
        });
    }

    @Test
    public void testScopeShadowingAndRestoration() {
        // Outer scope variable
        memory.declVar("x", 10, Type.INT);
        assertEquals(10, memory.getIntValue("x"));

        // Enter a nested block / scope
        memory.pushScope();
        // Shadow variable x inside the inner scope
        memory.declVar("x", 99, Type.INT);
        assertEquals(99, memory.getIntValue("x"));

        // Exit scope and verify outer x is restored
        memory.popScope();
        assertEquals(10, memory.getIntValue("x"));
    }

    @Test
    public void testStackAxiomsEmpilerDepilerEchanger() {
        // Test basic stack primitives from the course slides
        Quadruplet q1 = new Quadruplet("a", 1, Nature.VAR, Type.INT);
        Quadruplet q2 = new Quadruplet("b", 2, Nature.VAR, Type.INT);

        memory.empiler(q1);
        memory.empiler(q2);
        assertEquals("b", memory.peek().getId());

        // Echanger (swap top two elements: q1:q2:m -> q2:q1:m)
        memory.echanger();
        assertEquals("a", memory.peek().getId());

        // Depiler (pop top element)
        Quadruplet popped = memory.depiler();
        assertEquals("a", popped.getId());
        assertEquals("b", memory.peek().getId());
    }

    @Test
    public void testRetirerDecl() {
        // retirerDecl removes the topmost declaration of a given variable
        memory.declVar("temp", 5, Type.INT);
        assertTrue(memory.contains("temp"));

        memory.retirerDecl("temp");
        assertFalse(memory.contains("temp"));
    }

    @Test
    public void testArithmeticOperationsWithMemoryVariables() {
        // Declare variables and perform direct calculations with memory helpers
        memory.declVar("a", 20, Type.INT);
        memory.declVar("b", 4, Type.INT);

        assertEquals(24, memory.add("a", "b"));
        assertEquals(16, memory.subtract("a", "b"));
        assertEquals(80, memory.multiply("a", "b"));
        assertEquals(5, memory.divide("a", "b"));
    }

    @Test
    public void testBooleanOperationsWithMemoryVariables() {
        memory.declVar("p", true, Type.BOOLEAN);
        memory.declVar("q", false, Type.BOOLEAN);

        assertFalse(memory.and("p", "q"));
        assertTrue(memory.or("p", "q"));
        assertFalse(memory.not("p"));
        assertTrue(memory.not("q"));
    }

    @Test
    public void testMemoryEvaluatorStatementsAndExpressions() {
        // Test high-level execution of variable declarations, assignments, and expressions
        MemoryEvaluator.execute("int x = 15;", memory);
        MemoryEvaluator.execute("int y = 5;", memory);
        MemoryEvaluator.execute("boolean flag = true;", memory);

        assertEquals(15, memory.getIntValue("x"));
        assertEquals(5, memory.getIntValue("y"));
        assertTrue(memory.getBooleanValue("flag"));

        // Expression evaluation using variables
        Object sum = MemoryEvaluator.evaluate("x + y * 2", memory);
        assertEquals(25, sum);

        // Variable assignment statement
        MemoryEvaluator.execute("x = x + 10;", memory);
        assertEquals(25, memory.getIntValue("x"));

        // Boolean expression evaluation
        Object notFlag = MemoryEvaluator.evaluate("!flag", memory);
        assertEquals(false, notFlag);
    }

    // =========================================================
    // Logical Operations Tests (|| and &&) => HUNAIN
    // =========================================================

    @Test
    public void testLogicalAndInstruction() throws Exception {
        // Truth table verification for AND (&&)
        assertEquals(1, evaluateExpression("true && true"));
        assertEquals(0, evaluateExpression("true && false"));
        assertEquals(0, evaluateExpression("false && true"));
        assertEquals(0, evaluateExpression("false && false"));
    }

    @Test
    public void testLogicalOrInstruction() throws Exception {
        // Truth table verification for OR (||)
        assertEquals(1, evaluateExpression("true || true"));
        assertEquals(1, evaluateExpression("true || false"));
        assertEquals(1, evaluateExpression("false || true"));
        assertEquals(0, evaluateExpression("false || false"));
    }

    @Test
    public void testLogicalPrecedenceAndParentheses() throws Exception {
        // && has higher precedence than ||: true || (false && false) = 1 (true)
        assertEquals(1, evaluateExpression("true || false && false"));

        // Parentheses override default precedence: (true || false) && false = 0 (false)
        assertEquals(0, evaluateExpression("(true || false) && false"));

        // Complex nested expression
        assertEquals(1, evaluateExpression("(false || true) && (true || false)"));
    }

    @Test
    public void testChainedLogicalOperations() throws Exception {
        // Chained AND operations
        assertEquals(1, evaluateExpression("true && true && true"));
        assertEquals(0, evaluateExpression("true && true && false"));

        // Chained OR operations
        assertEquals(1, evaluateExpression("false || false || true"));
        assertEquals(0, evaluateExpression("false || false || false"));
    }

    @Test
    public void testVmStackLogicalInstructions() {
        // Direct VM execution using stack-based instructions (oper2)
        memory.empiler(new Quadruplet("v1", true, Nature.VAR, Type.BOOLEAN));
        memory.empiler(new Quadruplet("v2", false, Nature.VAR, Type.BOOLEAN));
        memory.and();
        assertEquals(false, memory.depiler().getVal());

        memory.empiler(new Quadruplet("v1", true, Nature.VAR, Type.BOOLEAN));
        memory.empiler(new Quadruplet("v2", false, Nature.VAR, Type.BOOLEAN));
        memory.or();
        assertEquals(true, memory.depiler().getVal());
    }

    @Test
    public void testLogicalEvaluationWithMemoryVariables() {
        // Evaluating logical instructions with declared variables
        memory.declVar("condA", true, Type.BOOLEAN);
        memory.declVar("condB", false, Type.BOOLEAN);

        assertEquals(false, MemoryEvaluator.evaluate("condA && condB", memory));
        assertEquals(true, MemoryEvaluator.evaluate("condA || condB", memory));
        assertEquals(true, MemoryEvaluator.evaluate("condA || condB && false", memory));
    }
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
