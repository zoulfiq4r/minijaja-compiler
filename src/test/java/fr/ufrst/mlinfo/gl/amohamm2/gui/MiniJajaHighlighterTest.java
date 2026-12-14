package fr.ufrst.mlinfo.gl.amohamm2.gui;

import org.fxmisc.richtext.model.StyleSpans;
import org.fxmisc.richtext.model.StyleSpan;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;


class MiniJajaHighlighterTest {

    @Test
    void assignsStylesToMiniJajaTokensAndComments() {
        String source = "class Demo { final int count = 42; boolean active = true; "
                + "@Override void run() { /* block comment */ writeln(\"hello\"); // line comment\n} }";
        StyleSpans<Collection<String>> spans = MiniJajaHighlighter.computeHighlighting(source);

        assertStyle(source, spans, "class", "keyword");
        assertStyle(source, spans, "42", "number");
        assertStyle(source, spans, "true", "keyword");
        assertStyle(source, spans, "@Override", "annotation");
        assertStyle(source, spans, "/* block comment */", "comment");
        assertStyle(source, spans, "// line comment", "comment");
        assertStyle(source, spans, "\"hello\"", "string");
        assertStyle(source, spans, "=", "operator");
    }

    @Test
    void carriesBlockCommentStyleAcrossLines() {
        String source = "/* comment begins\ncontinues here\n*/ int after = 1;";
        StyleSpans<Collection<String>> spans = MiniJajaHighlighter.computeHighlighting(source);

        assertStyle(source, spans, "continues here", "comment");
        assertStyle(source, spans, "*/", "comment");
        assertStyle(source, spans, "int after", "keyword");
    }

    @Test
    void editingAnOpeningDelimiterClearsDownstreamCommentState() {
        String followingLine = "int count = 42;";
        var originalState = MiniJajaHighlighter.highlightLine("/* open", false);
        assertTrue(originalState.endsInsideBlockComment());
        assertStyle(followingLine, MiniJajaHighlighter.highlightLine(followingLine, true).spans(),
                "int", "comment");

        var editedState = MiniJajaHighlighter.highlightLine("// open", false);
        var followingStyle = MiniJajaHighlighter.highlightLine(followingLine, editedState.endsInsideBlockComment());
        assertStyle(followingLine, followingStyle.spans(), "int", "keyword");
        assertStyle(followingLine, followingStyle.spans(), "42", "number");
    }

    @Test
    void computesStylesForA5000LineSource() {
        String source = IntStream.range(0, 5_000)
                .mapToObj(line -> "int value" + line + " = " + line + " + 1; // line " + line)
                .collect(Collectors.joining("\n"));

        long start = System.nanoTime();
        StyleSpans<Collection<String>> spans = MiniJajaHighlighter.computeHighlighting(source);
        long elapsedMillis = (System.nanoTime() - start) / 1_000_000;

        assertEquals(source.length(), spans.length());
        assertTrue(elapsedMillis < 1_000,
                "Highlighting 5,000 lines took " + elapsedMillis + " ms");
    }

    @Test
    void highlightsAnEditedLineInUnderOneFrame() {
        String editedLine = "int value2500 = 2500 + 1; // edited line";
        for (int i = 0; i < 200; i++) {
            MiniJajaHighlighter.highlightLine(editedLine, false);
        }

        long start = System.nanoTime();
        for (int i = 0; i < 100; i++) {
            MiniJajaHighlighter.highlightLine(editedLine, false);
        }
        double averageMilliseconds = (System.nanoTime() - start) / 100_000_000.0;

        assertTrue(averageMilliseconds < 16,
                "Average edited-line highlighting took " + averageMilliseconds + " ms");
    }

    private static void assertStyle(String source, StyleSpans<Collection<String>> spans,
                                    String token, String expectedStyle) {
        int position = source.indexOf(token);
        assertTrue(position >= 0, "Test token is missing: " + token);
        int spanStart = 0;
        Collection<String> actualStyle = null;
        for (StyleSpan<Collection<String>> span : spans) {
            if (position < spanStart + span.getLength()) {
                actualStyle = span.getStyle();
                break;
            }
            spanStart += span.getLength();
        }
        assertTrue(actualStyle != null && actualStyle.contains(expectedStyle),
                "Expected " + token + " to have style " + expectedStyle);
    }
}
