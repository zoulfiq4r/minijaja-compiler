package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import fr.ufrst.mlinfo.gl.amohamm2.parser.ParseException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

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

    @ParameterizedTest
    @ValueSource(ints = {0, 3})
    void rejectsJumpTargetsOutsideTheProgram(int target) {
        JajaCodeProgram program = new JajaCodeProgram(List.of(
                JajaCodeInstruction.withOperands(Opcode.GOTO, target),
                JajaCodeInstruction.of(Opcode.JCSTOP)
        ));
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> interpreter.execute(program));
        assertEquals("JajaCode 'goto' has invalid address " + target, error.getMessage());
    }

    @Test
    void rejectsMissingOperandsAndIncorrectOperandTypes() {
        assertThrows(IllegalArgumentException.class, () -> JajaCodeInstruction.of(Opcode.LOAD));
        assertThrows(IllegalArgumentException.class, () -> JajaCodeInstruction.withOperands(Opcode.IF, "3"));
        assertThrows(IllegalArgumentException.class, () -> JajaCodeInstruction.push(2.5));
        assertThrows(IllegalArgumentException.class, () -> JajaCodeInstruction.withOperands(Opcode.NOP, 1));
    }

    @Test
    void stepsCanBeObservedWithoutMutatingPriorSnapshots() {
        JajaCodeInstruction stop = JajaCodeInstruction.of(Opcode.JCSTOP);
        JajaCodeProgram program = new JajaCodeProgram(List.of(
                JajaCodeInstruction.push(7),
                JajaCodeInstruction.push(3),
                JajaCodeInstruction.of(Opcode.SWAP),
                JajaCodeInstruction.of(Opcode.SUB),
                stop
        ));
        JajaCodeInterpreter.DebugSession session = interpreter.startDebug(program);
        assertThrows(IllegalStateException.class, session::result);
        assertEquals(1, session.nextInstructionNumber());
        assertEquals(List.of("7"), session.step().operandStack());
        JajaCodeInterpreter.DebugSnapshot beforeSwap = session.step();
        assertEquals(List.of("3", "7"), beforeSwap.operandStack());

        assertEquals(List.of("7", "3"), session.step().operandStack());
        assertEquals(List.of("3", "7"), beforeSwap.operandStack());
        assertSame(stop, session.step().instruction());
        assertTrue(session.step().completed());
        assertEquals(-4, session.result());
        assertTrue(session.step().completed());
    }

    @Test
    void compilerPatchesBranchTargetsToReachDifferentOutputs() throws Exception {
        JajaCodeProgram program = new MiniJajaCompiler().compile("""
                class Branches {
                    main {
                        if (true) { write("yes"); } else { write("no"); };
                    }
                }
                """);
        List<JajaCodeInstruction> instructions = program.instructions();
        JajaCodeInstruction conditional = instructions.stream().filter(i -> i.opcode() == Opcode.IF).findFirst().orElseThrow();
        JajaCodeInstruction skipElse = instructions.stream().filter(i -> i.opcode() == Opcode.GOTO).findFirst().orElseThrow();
        assertEquals(JajaCodeInstruction.push("no"), instructions.get((int) conditional.operand() - 1));
        assertEquals(Opcode.JCSTOP, instructions.get((int) skipElse.operand() - 1).opcode());
        assertEquals("yes", interpreter.execute(program));
    }

    @Test
    void supportsCompilingAnAlreadyParsedExpression() throws Exception {
        var root = new MiniJajaParser(new StringReader("2 + 3 * 4")).parse();
        JajaCodeProgram program = compiler.compile(root);
        assertEquals(JajaCodeProgram.Kind.EXPRESSION, program.kind());
        assertEquals(14, interpreter.execute(program));
    }

    @Test
    void completeProgramsRejectLeakedOperands() {
        JajaCodeProgram program = JajaCodeProgram.program(List.of(
                JajaCodeInstruction.push(1), JajaCodeInstruction.of(Opcode.JCSTOP)));
        IllegalStateException error = assertThrows(IllegalStateException.class, () -> interpreter.execute(program));
        assertTrue(error.getMessage().contains("left values on the operand stack"));
    }

    private Object execute(String expression) throws ParseException {
        return interpreter.execute(compiler.compile(expression));
    }
}
