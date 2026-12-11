package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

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
        String summary
) {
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