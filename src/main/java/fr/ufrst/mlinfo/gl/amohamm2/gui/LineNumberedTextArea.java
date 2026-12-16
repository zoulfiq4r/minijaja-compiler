package fr.ufrst.mlinfo.gl.amohamm2.gui;

import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import org.fxmisc.flowless.VirtualizedScrollPane;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.LineNumberFactory;
import org.fxmisc.richtext.model.PlainTextChange;
import org.fxmisc.richtext.model.StyleSpans;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

/** Code editor with line numbers and MiniJaja syntax highlighting. */
public final class LineNumberedTextArea extends HBox {
    private final CodeArea textArea = new CodeArea();
    private final ReadOnlyIntegerWrapper caretPosition = new ReadOnlyIntegerWrapper(0);
    private final ReadOnlyStringWrapper text = new ReadOnlyStringWrapper("");
    private final Label prompt = new Label();
    private final List<Boolean> blockCommentAtLineEnd = new ArrayList<>(List.of(false));
    private String previousText = "";
    private int errorLine = -1;

    public LineNumberedTextArea() {
        getStyleClass().add("line-numbered-editor");
        setMinSize(0, 0);
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        Rectangle viewportClip = new Rectangle();
        viewportClip.widthProperty().bind(widthProperty());
        viewportClip.heightProperty().bind(heightProperty());
        setClip(viewportClip);

        textArea.getStyleClass().add("code-editor");
        textArea.setWrapText(false);
        textArea.setParagraphGraphicFactory(LineNumberFactory.get(textArea));

        VirtualizedScrollPane<CodeArea> scrollPane = new VirtualizedScrollPane<>(textArea);
        scrollPane.getStyleClass().add("code-scroll-pane");
        scrollPane.setMinSize(0, 0);
        scrollPane.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        StackPane editorSurface = new StackPane(scrollPane, prompt);
        editorSurface.setMinSize(0, 0);
        editorSurface.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        StackPane.setAlignment(prompt, Pos.TOP_LEFT);
        prompt.setPadding(new Insets(7, 0, 0, 52));
        prompt.setMouseTransparent(true);
        prompt.getStyleClass().add("editor-prompt");
        prompt.visibleProperty().bind(text.isEmpty());
        prompt.managedProperty().bind(prompt.visibleProperty());

        getChildren().add(editorSurface);
        HBox.setHgrow(editorSurface, Priority.ALWAYS);

        textArea.caretPositionProperty().addListener((observable, oldValue, newValue) ->
                caretPosition.set(newValue.intValue()));
        textArea.multiPlainChanges().subscribe(changes -> {
            String source = textArea.getText();
            text.set(source);
            restyleAfterChange(changes);
            previousText = source;
        });
    }

    public String getText() {
        return textArea.getText();
    }

    public void setText(String value) {
        textArea.replaceText(Objects.requireNonNullElse(value, ""));
    }

    public void setPromptText(String value) {
        prompt.setText(Objects.requireNonNullElse(value, ""));
    }

    public ReadOnlyIntegerProperty caretPositionProperty() {
        return caretPosition.getReadOnlyProperty();
    }

    public ReadOnlyStringProperty textProperty() {
        return text.getReadOnlyProperty();
    }

    public void selectAll() {
        textArea.selectAll();
    }

    public void requestEditorFocus() {
        textArea.requestFocus();
    }

    public void goToLine(int oneBasedLine, int oneBasedColumn) {
        int line = Math.max(0, Math.min(oneBasedLine - 1, textArea.getParagraphs().size() - 1));
        int start = textArea.getAbsolutePosition(line, 0);
        int lineLength = textArea.getParagraph(line).length();
        int column = Math.max(0, Math.min(oneBasedColumn - 1, lineLength));
        textArea.showParagraphInViewport(line);
        textArea.moveTo(start + column);
        highlightErrorLine(oneBasedLine);
        textArea.requestFocus();
    }

    public void highlightErrorLine(int oneBasedLine) {
        clearErrorHighlight();
        errorLine = oneBasedLine - 1;
        if (errorLine >= 0 && errorLine < textArea.getParagraphs().size()) {
            textArea.setParagraphStyle(errorLine, List.of("error-line"));
        } else {
            errorLine = -1;
        }
    }

    public void clearErrorHighlight() {
        if (errorLine >= 0 && errorLine < textArea.getParagraphs().size()) {
            textArea.setParagraphStyle(errorLine, List.of());
        }
        errorLine = -1;
    }

    public boolean hasErrorHighlightAt(int oneBasedLine) {
        return errorLine == oneBasedLine - 1;
    }

    private void restyleAfterChange(List<PlainTextChange> changes) {
        if (changes.size() != 1) {
            restyleAllLines();
            return;
        }

        PlainTextChange change = changes.get(0);
        if (change.getInserted().contains("\n") || change.getRemoved().contains("\n")
                || blockCommentAtLineEnd.size() != textArea.getParagraphs().size()) {
            restyleAllLines();
            return;
        }

        int changedLine = countNewlinesBefore(previousText, change.getPosition());
        restyleFromLine(changedLine);
    }

    private void restyleAllLines() {
        blockCommentAtLineEnd.clear();
        boolean insideBlockComment = false;
        for (int line = 0; line < textArea.getParagraphs().size(); line++) {
            MiniJajaHighlighter.LineStyles styles = MiniJajaHighlighter.highlightLine(
                    textArea.getParagraphs().get(line).getText(), insideBlockComment);
            applyLineStyles(line, styles.spans());
            insideBlockComment = styles.endsInsideBlockComment();
            blockCommentAtLineEnd.add(insideBlockComment);
        }
    }

    private void restyleFromLine(int firstLine) {
        if (firstLine < 0 || firstLine >= textArea.getParagraphs().size()) {
            restyleAllLines();
            return;
        }

        boolean insideBlockComment = firstLine == 0
                ? false : blockCommentAtLineEnd.get(firstLine - 1);
        for (int line = firstLine; line < textArea.getParagraphs().size(); line++) {
            boolean previousEndState = blockCommentAtLineEnd.get(line);
            MiniJajaHighlighter.LineStyles styles = MiniJajaHighlighter.highlightLine(
                    textArea.getParagraphs().get(line).getText(), insideBlockComment);
            applyLineStyles(line, styles.spans());
            insideBlockComment = styles.endsInsideBlockComment();
            blockCommentAtLineEnd.set(line, insideBlockComment);
            if (insideBlockComment == previousEndState) break;
        }
    }

    private void applyLineStyles(int line, StyleSpans<Collection<String>> styles) {
        if (styles.length() > 0) {
            int start = textArea.getAbsolutePosition(line, 0);
            textArea.setStyleSpans(start, styles);
        }
    }

    private static int countNewlinesBefore(String source, int position) {
        int line = 0;
        int end = Math.min(position, source.length());
        for (int i = 0; i < end; i++) {
            if (source.charAt(i) == '\n') line++;
        }
        return line;
    }
}
