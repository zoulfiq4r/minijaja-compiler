package fr.ufrst.mlinfo.gl.amohamm2;

import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import fr.ufrst.mlinfo.gl.amohamm2.parser.SimpleNode;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayInputStream;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;



public class AppTest {

    private int evaluateExpression(String expression) throws Exception {
        ByteArrayInputStream in = new ByteArrayInputStream(expression.getBytes());
        MiniJajaParser parser = new MiniJajaParser(in);
        SimpleNode root = parser.parse(); // Parses the text into an AST
        return root.evaluate();           // Runs your math logic
    }

    @Test
    public void testAddition() throws Exception {
        assertEquals(7, evaluateExpression("5 + 2"));
    }

    @Test
    public void testSubtraction() throws Exception {
        assertEquals(4, evaluateExpression("10 - 6"));
    }

    @Test
    public void testChainedOperations() throws Exception {
        assertEquals(15, evaluateExpression("10 + 8 - 3"));
    }
    
    @Test
    public void testMultiplication() throws Exception {
        assertEquals(12, evaluateExpression("3 * 4"));
    }

    @Test
    public void testDivision() throws Exception {
        assertEquals(5, evaluateExpression("20 / 4"));
    }

    @Test
    public void testDivisionByZero() {
        Exception exception = assertThrows(ArithmeticException.class, () -> {
            evaluateExpression("10 / 0");
        });
        assertEquals("Division by zero error", exception.getMessage());
    }

    @Test
    public void testMathematicalPrecedence() throws Exception {
        // Verifies that multiplication happens before addition: 2 + (3 * 4) = 14
        assertEquals(14, evaluateExpression("2 + 3 * 4"));
    }
}