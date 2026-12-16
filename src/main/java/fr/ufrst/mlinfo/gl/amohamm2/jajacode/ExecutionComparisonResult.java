package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import fr.ufrst.mlinfo.gl.amohamm2.memory.Memory;

import java.util.Objects;

/** Structured outcome comparing MiniJaja AST interpretation against JajaCode compilation and execution. */
public record ExecutionComparisonResult(
        String source,
        JajaCodeProgram.Kind kind,
        boolean matched,
        Object miniJajaResult,
        String miniJajaError,
        JajaCodeProgram generatedProgram,
        Object jajaCodeResult,
        String jajaCodeError,
        String summary,
        Memory.Snapshot miniJajaMemory,
        Memory.Snapshot jajaCodeMemory
) {
    /** Keeps source compatibility for callers that compare results without memory snapshots. */
    public ExecutionComparisonResult(String source, JajaCodeProgram.Kind kind, boolean matched,
                                     Object miniJajaResult, String miniJajaError,
                                     JajaCodeProgram generatedProgram, Object jajaCodeResult,
                                     String jajaCodeError, String summary) {
        this(source, kind, matched, miniJajaResult, miniJajaError, generatedProgram,
                jajaCodeResult, jajaCodeError, summary, null, null);
    }

    public ExecutionComparisonResult {
        Objects.requireNonNull(source, "source must not be null");
        Objects.requireNonNull(kind, "kind must not be null");
        Objects.requireNonNull(summary, "summary must not be null");
    }

    public boolean miniJajaSucceeded() {
        return miniJajaError == null;
    }

    public boolean jajaCodeSucceeded() {
        return jajaCodeError == null;
    }

    public boolean outputMatches() {
        return miniJajaSucceeded() && jajaCodeSucceeded()
                && Objects.equals(miniJajaResult, jajaCodeResult);
    }

    public MemorySnapshotComparison.Comparison memoryComparison() {
        if (miniJajaMemory == null || jajaCodeMemory == null) return null;
        return MemorySnapshotComparison.compare(miniJajaMemory, jajaCodeMemory);
    }

    public String formattedReport() {
        StringBuilder sb = new StringBuilder();
        sb.append(matched ? "[MATCH]" : "[MISMATCH]").append(" ").append(summary).append(System.lineSeparator());
        sb.append("MiniJaja: ")
          .append(miniJajaSucceeded() ? formatValue(miniJajaResult) : "ERROR (" + miniJajaError + ")")
          .append(System.lineSeparator());
        sb.append("JajaCode: ")
          .append(jajaCodeSucceeded() ? formatValue(jajaCodeResult) : "ERROR (" + jajaCodeError + ")")
          .append(System.lineSeparator());
        if (generatedProgram != null) {
            sb.append("Generated JajaCode:").append(System.lineSeparator())
              .append(generatedProgram);
        }
        return sb.toString();
    }

    private static String formatValue(Object value) {
        String text = String.valueOf(value);
        return text.isEmpty() ? "<empty>" : text;
    }
}
