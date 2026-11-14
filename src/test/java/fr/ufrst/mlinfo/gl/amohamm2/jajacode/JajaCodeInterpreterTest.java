package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import fr.ufrst.mlinfo.gl.amohamm2.parser.ParseException;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.List;

import static fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeInstruction.Opcode;
import static org.junit.jupiter.api.Assertions.*;

class JajaCodeInterpreterTest {
    private final JajaCodeInterpreter interpreter = new JajaCodeInterpreter();
    private final MiniJajaExpressionCompiler compiler = new MiniJajaExpressionCompiler();

    @Test
    void executesDirectArithmeticInstructions() {
        JajaCodeProgram program = new JajaCodeProgram(List.of(
                JajaCodeInstruction.push(7),
                JajaCodeInstruction.push(2),
                JajaCodeInstruction.of(Opcode.SUB),
                JajaCodeInstruction.of(Opcode.JCSTOP)
        ));

        assertEquals(5, interpreter.execute(program));
    }

    @Test
    void compilesArithmeticWithPrecedenceAndUnaryMinus() throws Exception {
        assertEquals(14, execute("2 + 3 * 4"));
        assertEquals(-5, execute("-(2 + 3)"));
        assertEquals(2, execute("20 / 2 - 8"));
    }

    @Test
    void compilesComparisonsAndLogicalOperators() throws Exception {
        assertEquals(true, execute("6 > 4 && 3 == 3"));
        assertEquals(false, execute("!(true || false)"));
        assertEquals(false, execute("true || false && false"));
        assertEquals(true, execute("true == true"));
    }

    @Test
    void generatedCodeMatchesTheExistingMiniJajaExpressionInterpreter() throws Exception {
        for (String expression : List.of(
                "1 + 2 * 3",
                "(8 - 3) * 2",
                "10 > 2 && !(3 == 4)",
                "false || true && false",
                "-8 / 2"
        )) {
            Object expected = new MiniJajaParser(new StringReader(expression)).parse().evaluate();
            assertEquals(expected, execute(expression), expression);
        }
    }

    @Test
    void reportsDivisionByZeroAndStackErrors() throws Exception {
        assertThrows(ArithmeticException.class, () -> execute("4 / 0"));
        JajaCodeProgram underflow = new JajaCodeProgram(List.of(
                JajaCodeInstruction.of(Opcode.ADD),
                JajaCodeInstruction.of(Opcode.JCSTOP)
        ));
        assertThrows(IllegalStateException.class, () -> interpreter.execute(underflow));
    }

    @Test
    void rejectsOperatorTypeErrors() throws Exception {
        JajaCodeProgram program = compiler.compile("true + 2");
        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> interpreter.execute(program)
        );
        assertTrue(error.getMessage().contains("integer operands"));
    }

    private Object execute(String expression) throws ParseException {
        return interpreter.execute(compiler.compile(expression));
    }
}
