package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

/** Immutable sequence of JajaCode instructions. */
public final class JajaCodeProgram {
    public enum Kind { EXPRESSION, PROGRAM }

    private final List<JajaCodeInstruction> instructions;
    private final Kind kind;

    public JajaCodeProgram(List<JajaCodeInstruction> instructions) {
        this(instructions, Kind.EXPRESSION);
    }

    public JajaCodeProgram(List<JajaCodeInstruction> instructions, Kind kind) {
        Objects.requireNonNull(instructions, "instructions");
        this.kind = Objects.requireNonNull(kind, "kind");
        this.instructions = List.copyOf(instructions);
    }

    public static JajaCodeProgram program(List<JajaCodeInstruction> instructions) {
        return new JajaCodeProgram(instructions, Kind.PROGRAM);
    }

    public List<JajaCodeInstruction> instructions() {
        return instructions;
    }

    public Kind kind() {
        return kind;
    }

    @Override
    public String toString() {
        return IntStream.range(0, instructions.size())
                .mapToObj(index -> (index + 1) + " " + instructions.get(index) + ";")
                .reduce((left, right) -> left + System.lineSeparator() + right)
                .orElse("");
    }
}
