package fr.amv.minijaja;

import fr.amv.minijaja.parser.MiniJajaCompiler;
import org.junit.jupiter.api.Test;
import java.io.StringReader;
import static org.junit.jupiter.api.Assertions.*;

class MiniJajaTest {
    @Test
    void acceptsMultiplicationAndDivision() throws Exception {
        new MiniJaja(new StringReader("8*3/2")).Start();
    }

    @Test
    void rejectsExpressionEndingWithAnArithmeticOperator() {
        assertThrows(ParseException.class,
            () -> new MiniJaja(new StringReader("8 * 3 /")).Start());
    }

    @Test
    void addsToAnIntegerVariableAndPrintsSeven() throws Exception {
        assertEquals("7", run("""
            int x = 5;
            x = x + 2;
            print(x);
            """));
    }

    @Test
    void subtractsFromAnIntegerVariableAndPrintsSeven() throws Exception {
        assertEquals("7", run("""
            int x = 10;
            x = x - 3;
            print(x);
            """));
    }

    @Test
    void evaluatesAnExpressionWithTwoVariables() throws Exception {
        assertEquals("6", run("""
            int x = 5;
            int y = 2;
            print(x + y - 1);
            """));
    }

    @Test
    void rejectsAnIncompleteAddition() {
        assertArithmeticSyntaxError("""
            int x = 5;
            x = x + ;
            print(x);
            """);
    }

    @Test
    void rejectsAnIncompleteSubtraction() {
        assertArithmeticSyntaxError("""
            int x = 5;
            x = - ;
            print(x);
            """);
    }

    private String run(String source) throws Exception {
        return new MiniJajaCompiler().compile(source).execute();
    }

    private void assertArithmeticSyntaxError(String source) {
        ParseException error = assertThrows(ParseException.class,
            () -> new MiniJajaCompiler().compile(source));
        assertTrue(error.getMessage().contains("Arithmetic syntax error"));
    }
}