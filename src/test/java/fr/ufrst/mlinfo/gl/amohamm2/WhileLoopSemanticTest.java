package fr.ufrst.mlinfo.gl.amohamm2;

import fr.ufrst.mlinfo.gl.amohamm2.gui.MiniJajaService;
import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import fr.ufrst.mlinfo.gl.amohamm2.parser.SimpleNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(value = 5, unit = TimeUnit.SECONDS)
public class WhileLoopSemanticTest {

    private SimpleNode parseProgram(String program) throws Exception {
        ByteArrayInputStream in = new ByteArrayInputStream(
                program.getBytes(StandardCharsets.UTF_8));
        MiniJajaParser parser = new MiniJajaParser(in);
        return parser.parseProgram();
    }

    private String evaluateProgram(String program) throws Exception {
        SimpleNode root = parseProgram(program);
        Object result = root.evaluate();
        return result != null ? result.toString() : "";
    }

    @Test
    void testWhileConditionInitiallyFalse() throws Exception {
        String program = "var x = 10;" +
                "while (x > 20) {" +
                "x = x + 1;" +
                "};" +
                "write(x);";

        assertEquals("10", evaluateProgram(program));
    }

    @Test
    void testWhileCounterIncrement() throws Exception {
        String program = "var i = 0;" +
                "while (3 > i) {" +
                "i = i + 1;" +
                "};" +
                "write(i);";

        assertEquals("3", evaluateProgram(program));
    }

    @Test
    void testWhileAccumulatorSum() throws Exception {
        String program = "var sum = 0;" +
                "var i = 1;" +
                "while (4 > i) {" +
                "sum = sum + i;" +
                "i = i + 1;" +
                "};" +
                "write(sum);";

        assertEquals("6", evaluateProgram(program));
    }

    @Test
    void testWhileOutputAccumulation() throws Exception {
        String program = "var i = 1;" +
                "while (4 > i) {" +
                "write(i);" +
                "i = i + 1;" +
                "};";

        assertEquals("123", evaluateProgram(program));
    }

    @Test
    void testWhileWithWriteln() throws Exception {
        String program = "var i = 1;" +
                "while (3 > i) {" +
                "writeln(i);" +
                "i = i + 1;" +
                "};";

        String expected = "1" + System.lineSeparator() + "2" + System.lineSeparator();
        assertEquals(expected, evaluateProgram(program));
    }

    @Test
    void testWhileBooleanFlag() throws Exception {
        String program = "var keepGoing = true;" +
                "var count = 0;" +
                "while (keepGoing) {" +
                "count = count + 1;" +
                "if (count == 3) {" +
                "keepGoing = false;" +
                "};" +
                "};" +
                "write(count);";

        assertEquals("3", evaluateProgram(program));
    }

    @Test
    void testWhileWithComplexCondition() throws Exception {
        String program = "var i = 0;" +
                "var done = false;" +
                "while (5 > i && !done) {" +
                "i = i + 1;" +
                "if (i == 2) {" +
                "done = true;" +
                "};" +
                "};" +
                "write(i);";

        assertEquals("2", evaluateProgram(program));
    }

    @Test
    void testNestedWhileLoops() throws Exception {
        String program = "var i = 0;" +
                "var j = 0;" +
                "var count = 0;" +
                "while (2 > i) {" +
                "j = 0;" +
                "while (3 > j) {" +
                "count = count + 1;" +
                "j = j + 1;" +
                "};" +
                "i = i + 1;" +
                "};" +
                "write(count);";

        assertEquals("6", evaluateProgram(program));
    }

    @Test
    void testWhileWithIfElse() throws Exception {
        String program = "var i = 0;" +
                "var evenCount = 0;" +
                "while (4 > i) {" +
                "if (i == 0 || i == 2) {" +
                "evenCount = evenCount + 1;" +
                "};" +
                "i = i + 1;" +
                "};" +
                "write(evenCount);";

        assertEquals("2", evaluateProgram(program));
    }

    @Test
    void testWhileExecutionThroughService() throws Exception {
        MiniJajaService service = new MiniJajaService();
        service.compile("var i = 0; while (3 > i) { i = i + 1; }; write(i);");
        assertEquals("3", service.execute());
    }

    // Semantic and type error tests

    @Test
    void testWhileNonBooleanConditionInteger() {
        String program = "while (42) { write(1); };";
        RuntimeException ex = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertEquals("Type error: 'while' requires booleans", ex.getMessage());
    }

    @Test
    void testWhileNonBooleanConditionArithmetic() {
        String program = "var x = 5;" +
                "while (x + 2) {" +
                "write(1);" +
                "};";
        RuntimeException ex = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertEquals("Type error: 'while' requires booleans", ex.getMessage());
    }

    @Test
    void testWhileUndeclaredVariableInCondition() {
        String program = "while (y > 0) { write(1); };";
        RuntimeException ex = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertEquals("Variable 'y' is not declared", ex.getMessage());
    }

    @Test
    void testWhileUninitializedVariableInCondition() {
        String program = "var y;" +
                "while (y > 0) {" +
                "write(1);" +
                "};";
        RuntimeException ex = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertEquals("Variable 'y' is not initialized", ex.getMessage());
    }

    @Test
    void testWhileUndeclaredVariableInBody() {
        String program = "var i = 0;" +
                "while (2 > i) {" +
                "unknownVar = 10;" +
                "i = i + 1;" +
                "};";
        RuntimeException ex = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertEquals("Variable 'unknownVar' is not declared", ex.getMessage());
    }

    @Test
    void testWhileConstantReassignmentInBody() {
        String program = "const MAX = 10;" +
                "var i = 0;" +
                "while (2 > i) {" +
                "MAX = 20;" +
                "i = i + 1;" +
                "};";
        RuntimeException ex = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertEquals("Cannot reassign constant 'MAX'", ex.getMessage());
    }

    @Test
    void testWhileTypeMismatchInBody() {
        String program = "var x = 1;" +
                "var i = 0;" +
                "while (2 > i) {" +
                "x = true;" +
                "i = i + 1;" +
                "};";
        RuntimeException ex = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(ex.getMessage().contains("Type error") || ex.getMessage().contains("Type mismatch"));
    }

    @Test
    void testWhileDivisionByZeroInBody() {
        String program = "var i = 2;" +
                "while (i > 0) {" +
                "i = i - 1;" +
                "var x = 10 / i;" +
                "};";
        ArithmeticException ex = assertThrows(ArithmeticException.class, () -> evaluateProgram(program));
        assertEquals("Division by zero error", ex.getMessage());
    }

    @Test
    void testWhileLiteralFalseCondition() throws Exception {
        String program = "while (false) { write(99); }; write(42);";
        assertEquals("42", evaluateProgram(program));
    }

    @Test
    void testWhileSingleIteration() throws Exception {
        String program = "var x = 0; while (1 > x) { x = x + 1; }; write(x);";
        assertEquals("1", evaluateProgram(program));
    }

    @Test
    void testWhileFactorial() throws Exception {
        String program = "var n = 4; var fact = 1;" +
                "while (n > 0) {" +
                "fact = fact * n;" +
                "n = n - 1;" +
                "};" +
                "write(fact);";
        assertEquals("24", evaluateProgram(program));
    }

    @Test
    void testWhileStatePersistenceAfterLoop() throws Exception {
        String program = "var i = 0;" +
                "while (3 > i) {" +
                "i = i + 1;" +
                "};" +
                "var finalVal = i + 10;" +
                "write(finalVal);";
        assertEquals("13", evaluateProgram(program));
    }

    @Test
    void testWhileEmptyBody() throws Exception {
        String program = "var i = 10; while (i > 20) {}; write(i);";
        assertEquals("10", evaluateProgram(program));
    }
}
