package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import fr.ufrst.mlinfo.gl.amohamm2.memory.Memory;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Heap;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Nature;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Type;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Formats final MiniJaja memory states and compares them without relying on raw heap addresses. */
public final class MemorySnapshotComparison {
    private MemorySnapshotComparison() { }

    public static Comparison compare(Memory.Snapshot miniJaja, Memory.Snapshot jajaCode) {
        Side mini = view(miniJaja);
        Side jaja = view(jajaCode);
        return new Comparison(mini, jaja,
                mini.canonicalStack().equals(jaja.canonicalStack()),
                mini.canonicalHeap().equals(jaja.canonicalHeap()));
    }

    public static Side view(Memory.Snapshot snapshot) {
        if (snapshot == null) return new Side("Memory snapshot unavailable.", "Memory snapshot unavailable.",
                List.of(), List.of());

        Map<Integer, Integer> arrayNumbers = new HashMap<>();
        for (int index = 0; index < snapshot.heap().size(); index++) {
            arrayNumbers.put(snapshot.heap().get(index).address(), index + 1);
        }

        List<String> canonicalStack = new ArrayList<>();
        StringBuilder stackText = new StringBuilder();
        stackText.append("Runtime stack (top first):").append(System.lineSeparator());
        canonicalStack.add("Runtime stack (top first):");
        if (snapshot.stack().isEmpty()) {
            stackText.append("  <empty>").append(System.lineSeparator());
            canonicalStack.add("  <empty>");
        } else {
            for (Memory.QuadrupletSnapshot declaration : snapshot.stack()) {
                String line = formatDeclaration(declaration, arrayNumbers);
                stackText.append("  ").append(line).append(System.lineSeparator());
                canonicalStack.add("  " + line);
            }
        }
        stackText.append(System.lineSeparator()).append("Declaration scopes (current scope first):")
                .append(System.lineSeparator());
        canonicalStack.add("Declaration scopes (current scope first):");
        List<List<Memory.QuadrupletSnapshot>> scopes = snapshot.declarationStack();
        for (int scopeIndex = 0; scopeIndex < scopes.size(); scopeIndex++) {
            String heading = "Scope " + (scopeIndex + 1) + ":";
            stackText.append(heading).append(System.lineSeparator());
            canonicalStack.add(heading);
            List<Memory.QuadrupletSnapshot> declarations = scopes.get(scopeIndex);
            if (declarations.isEmpty()) {
                stackText.append("  <empty>").append(System.lineSeparator());
                canonicalStack.add("  <empty>");
            } else {
                for (Memory.QuadrupletSnapshot declaration : declarations) {
                    String line = formatDeclaration(declaration, arrayNumbers);
                    stackText.append("  ").append(line).append(System.lineSeparator());
                    canonicalStack.add("  " + line);
                }
            }
        }
        if (scopes.isEmpty()) {
            stackText.append("<empty>").append(System.lineSeparator());
            canonicalStack.add("<empty>");
        }

        List<String> canonicalHeap = new ArrayList<>();
        StringBuilder heapText = new StringBuilder();
        if (snapshot.heap().isEmpty()) {
            heapText.append("<empty>").append(System.lineSeparator());
        } else {
            for (int index = 0; index < snapshot.heap().size(); index++) {
                Heap.BlockSnapshot block = snapshot.heap().get(index);
                String line = "Array #" + (index + 1) + " (" + block.values().size() + " cells): "
                        + block.values();
                heapText.append(line).append(System.lineSeparator());
                canonicalHeap.add(line);
            }
        }
        return new Side(stackText.toString(), heapText.toString(),
                List.copyOf(canonicalStack), List.copyOf(canonicalHeap));
    }

    private static String formatDeclaration(Memory.QuadrupletSnapshot declaration,
                                            Map<Integer, Integer> arrayNumbers) {
        String type = displayType(declaration.type());
        if (declaration.nature() == Nature.TAB) type += "[]";
        // A method is an AST in MiniJaja and a one-based entry address in JajaCode.
        String value = declaration.nature() == Nature.METH ? "<method>" : declaration.value();
        if (declaration.nature() == Nature.TAB) {
            try {
                int address = Integer.parseInt(value);
                Integer number = arrayNumbers.get(address);
                value = number == null ? "<unavailable array>" : "Array #" + number;
            } catch (NumberFormatException ignored) {
                value = "<invalid array reference>";
            }
        }
        return declaration.id() + " : " + type + " = " + value
                + " (" + declaration.nature().name().toLowerCase() + ")";
    }

    private static String displayType(Type type) {
        if (type == null) return "unknown";
        return switch (type) {
            case INT -> "int";
            case BOOLEAN -> "boolean";
            case VOID -> "void";
            case OMEGA -> "unknown";
        };
    }

    public record Side(String stackText, String heapText,
                       List<String> canonicalStack, List<String> canonicalHeap) {
        public Side {
            canonicalStack = List.copyOf(canonicalStack);
            canonicalHeap = List.copyOf(canonicalHeap);
        }
    }

    public record Comparison(Side miniJaja, Side jajaCode,
                             boolean stackMatches, boolean heapMatches) { }
}
