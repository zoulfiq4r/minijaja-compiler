package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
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
    private final int mainEntryAddress;
    private final int mainCleanupAddress;

    public JajaCodeProgram(List<JajaCodeInstruction> instructions) {
        this(instructions, Kind.EXPRESSION);
    }

    public JajaCodeProgram(List<JajaCodeInstruction> instructions, Kind kind) {
        this(instructions, kind, List.of());
    }

    public JajaCodeProgram(List<JajaCodeInstruction> instructions, Kind kind,
                           List<ClassDefinition> classes) {
        this(instructions, kind, classes, -1);
    }

    public JajaCodeProgram(List<JajaCodeInstruction> instructions, Kind kind,
                           List<ClassDefinition> classes, int mainEntryAddress) {
        this(instructions, kind, classes, mainEntryAddress, -1);
    }

    JajaCodeProgram(List<JajaCodeInstruction> instructions, Kind kind,
                    List<ClassDefinition> classes, int mainEntryAddress, int mainCleanupAddress) {
        Objects.requireNonNull(instructions, "instructions");
        this.kind = Objects.requireNonNull(kind, "kind");
        this.instructions = List.copyOf(instructions);
        this.classes = List.copyOf(classes);
        if (mainEntryAddress != -1 && (mainEntryAddress < 1 || mainEntryAddress > instructions.size())) {
            throw new IllegalArgumentException("Main entry address is outside the JajaCode program");
        }
        if (mainCleanupAddress != -1 && (mainEntryAddress < 1 || mainCleanupAddress < mainEntryAddress
                || mainCleanupAddress > instructions.size())) {
            throw new IllegalArgumentException("Invalid main cleanup address");
        }
        this.mainEntryAddress = mainEntryAddress;
        this.mainCleanupAddress = mainCleanupAddress;
    }

    public static JajaCodeProgram program(List<JajaCodeInstruction> instructions) {
        return new JajaCodeProgram(instructions, Kind.PROGRAM);
    }

    public static JajaCodeProgram program(List<JajaCodeInstruction> instructions,
                                          List<ClassDefinition> classes) {
        return new JajaCodeProgram(instructions, Kind.PROGRAM, classes);
    }

    public static JajaCodeProgram program(List<JajaCodeInstruction> instructions,
                                          List<ClassDefinition> classes, int mainEntryAddress) {
        return new JajaCodeProgram(instructions, Kind.PROGRAM, classes, mainEntryAddress);
    }

    public List<JajaCodeInstruction> instructions() {
        return instructions;
    }

    public Kind kind() {
        return kind;
    }

    public List<ClassDefinition> classes() { return classes; }
    public int mainEntryAddress() { return mainEntryAddress; }
    /** First instruction after main's body, before its result and cleanup. */
    public int mainCleanupAddress() { return mainCleanupAddress; }

    @Override
    public String toString() {
        return IntStream.range(0, instructions.size())
                .mapToObj(index -> (index + 1) + " " + instructions.get(index) + ";")
                .collect(Collectors.joining(System.lineSeparator()));
    }
}
