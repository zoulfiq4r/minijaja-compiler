package fr.ufrst.mlinfo.gl.amohamm2.gui;

import org.fxmisc.richtext.model.StyleSpans;
import org.fxmisc.richtext.model.StyleSpansBuilder;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/** Produces MiniJaja token styles while carrying block-comment state between lines. */
public final class MiniJajaHighlighter {
    private static final Collection<String> NO_STYLE = List.of();
    private static final Collection<String> KEYWORD = List.of("keyword");
    private static final Collection<String> STRING = List.of("string");
    private static final Collection<String> NUMBER = List.of("number");
    private static final Collection<String> COMMENT = List.of("comment");
    private static final Collection<String> OPERATOR = List.of("operator");
    private static final Collection<String> ANNOTATION = List.of("annotation");
    private static final List<String> OPERATORS = List.of("++", "+=", "==", "&&", "||");
    private static final Set<String> KEYWORDS = Set.of(
            "class", "main", "void", "int", "boolean", "final", "return",
            "write", "writeln", "if", "else", "while", "length", "true", "false");

    private MiniJajaHighlighter() {
    }

    static StyleSpans<Collection<String>> computeHighlighting(String text) {
        if (text.isEmpty()) return StyleSpans.singleton(NO_STYLE, 0);

        StyleSpansBuilder<Collection<String>> allLines = new StyleSpansBuilder<>();
        boolean insideBlockComment = false;
        int lineStart = 0;
        while (lineStart < text.length()) {
            int newline = text.indexOf('\n', lineStart);
            int lineEnd = newline < 0 ? text.length() : newline + 1;
            LineStyles line = highlightLine(text.substring(lineStart, lineEnd), insideBlockComment);
            allLines.addAll(line.spans());
            insideBlockComment = line.endsInsideBlockComment();
            lineStart = lineEnd;
        }
        return allLines.create();
    }

    static LineStyles highlightLine(String line, boolean startsInsideBlockComment) {
        StyleSpansBuilder<Collection<String>> spans = new StyleSpansBuilder<>();
        boolean insideBlockComment = startsInsideBlockComment;
        int position = 0;
        int plainStart = 0;

        while (position < line.length()) {
            if (insideBlockComment) {
                int close = line.indexOf("*/", position);
                if (close < 0) {
                    append(spans, NO_STYLE, line, plainStart, position);
                    append(spans, COMMENT, line, position, line.length());
                    position = line.length();
                    plainStart = position;
                    break;
                }
                append(spans, NO_STYLE, line, plainStart, position);
                append(spans, COMMENT, line, position, close + 2);
                position = close + 2;
                plainStart = position;
                insideBlockComment = false;
                continue;
            }

            if (line.startsWith("//", position)) {
                append(spans, NO_STYLE, line, plainStart, position);
                append(spans, COMMENT, line, position, line.length());
                position = line.length();
                plainStart = position;
                break;
            }

            if (line.startsWith("/*", position)) {
                append(spans, NO_STYLE, line, plainStart, position);
                int close = line.indexOf("*/", position + 2);
                if (close < 0) {
                    append(spans, COMMENT, line, position, line.length());
                    position = line.length();
                    plainStart = position;
                    insideBlockComment = true;
                    break;
                }
                append(spans, COMMENT, line, position, close + 2);
                position = close + 2;
                plainStart = position;
                continue;
            }

            if (line.charAt(position) == '"') {
                int end = stringEnd(line, position);
                append(spans, NO_STYLE, line, plainStart, position);
                append(spans, STRING, line, position, end);
                position = end;
                plainStart = position;
                continue;
            }

            if (line.charAt(position) == '@' && position + 1 < line.length()
                    && isIdentifierStart(line.charAt(position + 1))) {
                int end = identifierEnd(line, position + 1);
                append(spans, NO_STYLE, line, plainStart, position);
                append(spans, ANNOTATION, line, position, end);
                position = end;
                plainStart = position;
                continue;
            }

            if (isIdentifierStart(line.charAt(position))) {
                int end = identifierEnd(line, position);
                String identifier = line.substring(position, end);
                if (KEYWORDS.contains(identifier)) {
                    append(spans, NO_STYLE, line, plainStart, position);
                    append(spans, KEYWORD, line, position, end);
                    plainStart = end;
                }
                position = end;
                continue;
            }

            if (Character.isDigit(line.charAt(position))) {
                int end = position + 1;
                while (end < line.length() && Character.isDigit(line.charAt(end))) end++;
                append(spans, NO_STYLE, line, plainStart, position);
                append(spans, NUMBER, line, position, end);
                position = end;
                plainStart = end;
                continue;
            }

            int operatorEnd = operatorEnd(line, position);
            if (operatorEnd > position) {
                append(spans, NO_STYLE, line, plainStart, position);
                append(spans, OPERATOR, line, position, operatorEnd);
                position = operatorEnd;
                plainStart = position;
                continue;
            }
            position++;
        }

        append(spans, NO_STYLE, line, plainStart, line.length());
        if (line.isEmpty()) return new LineStyles(StyleSpans.singleton(NO_STYLE, 0), insideBlockComment);
        return new LineStyles(spans.create(), insideBlockComment);
    }

    private static int stringEnd(String line, int start) {
        int position = start + 1;
        while (position < line.length()) {
            char current = line.charAt(position);
            if (current == '\\') {
                position += Math.min(2, line.length() - position);
            } else if (current == '"') {
                return position + 1;
            } else {
                position++;
            }
        }
        return line.length();
    }

    private static int identifierEnd(String line, int start) {
        int end = start + 1;
        while (end < line.length() && isIdentifierPart(line.charAt(end))) end++;
        return end;
    }

    private static boolean isIdentifierStart(char value) {
        return value == '_' || value >= 'a' && value <= 'z'
                || value >= 'A' && value <= 'Z';
    }

    private static boolean isIdentifierPart(char value) {
        return isIdentifierStart(value) || Character.isDigit(value);
    }

    private static int operatorEnd(String line, int start) {
        for (String operator : OPERATORS) {
            if (line.startsWith(operator, start)) return start + operator.length();
        }
        return "+-*/>=!".indexOf(line.charAt(start)) >= 0 ? start + 1 : start;
    }

    private static void append(StyleSpansBuilder<Collection<String>> spans,
                               Collection<String> style, String line, int start, int end) {
        if (end > start) spans.add(style, end - start);
    }

    record LineStyles(StyleSpans<Collection<String>> spans, boolean endsInsideBlockComment) {
    }
}
