package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import fr.ufrst.mlinfo.gl.amohamm2.memory.Nature;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Type;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.UndeclaredVariableException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeInstruction.Opcode.*;
import static fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeInstruction.*;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JajaCodeErrorPathTest {
    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidPrograms")
    void rejectsInvalidExecutionAtTheResponsibleInstruction(
            String description, JajaCodeProgram program, Class<? extends RuntimeException> errorType,
            String diagnostic) {
        RuntimeException error = assertThrows(
                errorType, () -> new JajaCodeInterpreter().execute(program), description);
        assertTrue(error.getMessage().contains(diagnostic), error::getMessage);
    }

    private static Stream<Arguments> invalidPrograms() {
        return Stream.of(
                Arguments.of("return without a call frame",
                        JajaCodeProgram.program(List.of(of(RETURN))),
                        IllegalStateException.class, "return outside a method"),
                Arguments.of("invoke an unknown method",
                        JajaCodeProgram.program(List.of(withOperands(INVOKE, "missing"))),
                        UndeclaredVariableException.class, "'missing' is not declared"),
                Arguments.of("stop with an active call frame",
                        JajaCodeProgram.program(List.of(
                                push(4), withOperands(NEW, "method", Type.VOID, Nature.METH, 0),
                                withOperands(INVOKE, "method"), of(JCSTOP))),
                        IllegalStateException.class, "stopped while a method was active"),
                Arguments.of("use an array reference as an integer",
                        JajaCodeProgram.program(List.of(
                                push(1), withOperands(NEWARRAY, "array", Type.INT), withOperands(LOAD, "array"), of(NEG))),
                        IllegalArgumentException.class, "'neg' requires integer operands"),
                Arguments.of("read a method through scalar load",
                        JajaCodeProgram.program(List.of(
                                push(3), withOperands(NEW, "method", Type.VOID, Nature.METH, 0), withOperands(LOAD, "method"))),
                        IllegalArgumentException.class, "'load' requires a variable or constant"),
                Arguments.of("branch with an integer condition",
                        JajaCodeProgram.program(List.of(push(1), withOperands(IF, 3), of(JCSTOP))),
                        IllegalArgumentException.class, "'if' requires boolean operands"),
                Arguments.of("expression stops with no value",
                        new JajaCodeProgram(List.of(of(JCSTOP))),
                        IllegalStateException.class, "exactly one result on the stack; found 0"),
                Arguments.of("expression stops with two values",
                        new JajaCodeProgram(List.of(push(1), push(2), of(JCSTOP))),
                        IllegalStateException.class, "exactly one result on the stack; found 2")
        );
    }
}
