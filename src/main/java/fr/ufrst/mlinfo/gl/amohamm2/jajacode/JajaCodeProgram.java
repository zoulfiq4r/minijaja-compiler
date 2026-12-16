package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

/** Immutable sequence of JajaCode instructions. */
public final class JajaCodeProgram {
    public enum Kind { EXPRESSION, PROGRAM }

    public record ClassDefinition(String name, List<String> fields, List<String> methods) {
        public ClassDefinition {
            Objects.requireNonNull(name, "name");
            fields = List.copyOf(fields);
            methods = List.copyOf(methods);
        }
    }

    private final List<JajaCodeInstruction> instructions;
    private final Kind kind;
    private final List<ClassDefinition> classes;

    public JajaCodeProgram(List<JajaCodeInstruction> instructions) {
        this(instructions, Kind.EXPRESSION);
    }

    public JajaCodeProgram(List<JajaCodeInstruction> instructions, Kind kind) {
        this(instructions, kind, List.of());
    }

    public JajaCodeProgram(List<JajaCodeInstruction> instructions, Kind kind,
                           List<ClassDefinition> classes) {
        Objects.requireNonNull(instructions, "instructions");
        this.kind = Objects.requireNonNull(kind, "kind");
        this.instructions = List.copyOf(instructions);
        this.classes = List.copyOf(classes);
    }

    public static JajaCodeProgram program(List<JajaCodeInstruction> instructions) {
        return new JajaCodeProgram(instructions, Kind.PROGRAM);
    }

    public static JajaCodeProgram program(List<JajaCodeInstruction> instructions,
                                          List<ClassDefinition> classes) {
        return new JajaCodeProgram(instructions, Kind.PROGRAM, classes);
    }

    public List<JajaCodeInstruction> instructions() {
        return instructions;
    }

    public Kind kind() {
        return kind;
    }

    public List<ClassDefinition> classes() { return classes; }

    @Override
    public String toString() {
        String instructionText = IntStream.range(0, instructions.size())
                .mapToObj(index -> (index + 1) + " " + instructions.get(index) + ";")
                .reduce((left, right) -> left + System.lineSeparator() + right)
                .orElse("");
        if (classes.isEmpty()) return instructionText;
        String classText = classes.stream()
                .map(definition -> "class " + definition.name() + " { fields=" + definition.fields()
                        + ", methods=" + definition.methods() + " }")
                .reduce((left, right) -> left + System.lineSeparator() + right)
                .orElse("");
        return classText + System.lineSeparator() + instructionText;
    }
}
