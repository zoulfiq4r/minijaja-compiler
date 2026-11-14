package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

/** Immutable sequence of JajaCode instructions. */
public final class JajaCodeProgram {
    private final List<JajaCodeInstruction> instructions;

    public JajaCodeProgram(List<JajaCodeInstruction> instructions) {
        Objects.requireNonNull(instructions, "instructions");
        this.instructions = List.copyOf(instructions);
    }

    public List<JajaCodeInstruction> instructions() {
        return instructions;
    }

    @Override
    public String toString() {
        return IntStream.range(0, instructions.size())
                .mapToObj(index -> (index + 1) + " " + instructions.get(index) + ";")
                .reduce((left, right) -> left + System.lineSeparator() + right)
                .orElse("");
    }
}
