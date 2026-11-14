package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import fr.ufrst.mlinfo.gl.amohamm2.parser.ParseException;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Nature;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Type;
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

    @Test
    void executesDeclarationsAssignmentsAndOutputUsingProjectMemory() {
        JajaCodeProgram program = new JajaCodeProgram(List.of(
                JajaCodeInstruction.push(10),
                JajaCodeInstruction.declare("value", Type.INT, Nature.VAR, true),
                JajaCodeInstruction.named(Opcode.LOAD, "value"),
                JajaCodeInstruction.push(5),
                JajaCodeInstruction.of(Opcode.ADD),
                JajaCodeInstruction.named(Opcode.STORE, "value"),
                JajaCodeInstruction.named(Opcode.LOAD, "value"),
                JajaCodeInstruction.of(Opcode.WRITE),
                JajaCodeInstruction.of(Opcode.JCSTOP)
        ));

        assertEquals("15", interpreter.executeProgram(program));
    }

    @Test
    void executesArrayAllocationAccessUpdateAndLength() {
        JajaCodeProgram program = new JajaCodeProgram(List.of(
                JajaCodeInstruction.push(3),
                JajaCodeInstruction.declareArray("values", Type.INT),
                JajaCodeInstruction.push(1),
                JajaCodeInstruction.push(7),
                JajaCodeInstruction.named(Opcode.ASTORE, "values"),
                JajaCodeInstruction.push(1),
                JajaCodeInstruction.named(Opcode.ALOAD, "values"),
                JajaCodeInstruction.of(Opcode.WRITE),
                JajaCodeInstruction.named(Opcode.LENGTH, "values"),
                JajaCodeInstruction.of(Opcode.WRITELN),
                JajaCodeInstruction.of(Opcode.JCSTOP)
        ));

        assertEquals("73" + System.lineSeparator(), interpreter.executeProgram(program));
    }

    @Test
    void executesConditionalBranchesAndMethodReturns() {
        JajaCodeProgram program = new JajaCodeProgram(List.of(
                JajaCodeInstruction.push(4),
                JajaCodeInstruction.declare("identity", Type.INT, Nature.METH, true),
                JajaCodeInstruction.address(Opcode.GOTO, 7),
                JajaCodeInstruction.declare("parameter", Type.INT, Nature.VAR, true),
                JajaCodeInstruction.named(Opcode.LOAD, "parameter"),
                JajaCodeInstruction.of(Opcode.RETURN),
                JajaCodeInstruction.push(9),
                JajaCodeInstruction.named(Opcode.INVOKE, "identity"),
                JajaCodeInstruction.of(Opcode.WRITE),
                JajaCodeInstruction.of(Opcode.JCSTOP)
        ));

        assertEquals("9", interpreter.executeProgram(program));
    }

    @Test
    void executesBooleanBranchAndStopsAtJcstop() {
        JajaCodeProgram program = new JajaCodeProgram(List.of(
                JajaCodeInstruction.push(true),
                JajaCodeInstruction.address(Opcode.IF, 5),
                JajaCodeInstruction.push("wrong"),
                JajaCodeInstruction.address(Opcode.GOTO, 6),
                JajaCodeInstruction.push("right"),
                JajaCodeInstruction.of(Opcode.WRITE),
                JajaCodeInstruction.of(Opcode.JCSTOP),
                JajaCodeInstruction.push("unreachable")
        ));

        assertEquals("right", interpreter.executeProgram(program));
    }

    private Object execute(String expression) throws ParseException {
        return interpreter.execute(compiler.compile(expression));
    }
}
