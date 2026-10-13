package fr.ufrst.mlinfo.gl.amohamm2;

import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import fr.ufrst.mlinfo.gl.amohamm2.parser.SimpleNode;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayInputStream;
import static org.junit.jupiter.api.Assertions.assertEquals;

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
}