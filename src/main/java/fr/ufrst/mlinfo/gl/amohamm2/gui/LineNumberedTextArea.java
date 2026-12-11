package fr.ufrst.mlinfo.gl.amohamm2.gui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyStringProperty;

public final class LineNumberedTextArea extends HBox {
    private static final double LINE_HEIGHT = 18;
    private static final double HORIZONTAL_PADDING = 8;
    private static final double GUTTER_PADDING = 8;

    private final TextArea textArea = new TextArea();
    private final VBox lineNumbers = new VBox();

    public LineNumberedTextArea() {
        getStyleClass().add("line-numbered-editor");
        textArea.setStyle("-fx-font-family: monospace; -fx-font-size: 13px;");
        textArea.getStyleClass().add("code-editor");
        textArea.setPadding(new Insets(4, HORIZONTAL_PADDING, 4, HORIZONTAL_PADDING));
        textArea.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        lineNumbers.setAlignment(Pos.TOP_RIGHT);
        lineNumbers.setPadding(new Insets(4, GUTTER_PADDING, 4, GUTTER_PADDING));
        lineNumbers.setMouseTransparent(true);
        lineNumbers.getStyleClass().add("line-number-gutter");

        getChildren().addAll(lineNumbers, textArea);
        HBox.setHgrow(textArea, Priority.ALWAYS);

        textArea.textProperty().addListener((observable, oldText, newText) ->
                updateLineNumbers(newText));
        textArea.scrollTopProperty().addListener((observable, oldValue, newValue) ->
                lineNumbers.setTranslateY(-newValue.doubleValue()));

        updateLineNumbers(textArea.getText());
    }

    public String getText() {
        return textArea.getText();
    }

    public void setText(String text) {
        textArea.setText(text);
    }

    public void setPromptText(String text) {
        textArea.setPromptText(text);
    }

    public ReadOnlyIntegerProperty caretPositionProperty() {
        return textArea.caretPositionProperty();
    }

    public ReadOnlyStringProperty textProperty() {
        return textArea.textProperty();
    }

    public void selectAll() {
        textArea.selectAll();
    }

    public void requestEditorFocus() {
        textArea.requestFocus();
    }

    private void updateLineNumbers(String text) {
        int lineCount = text.isEmpty() ? 1 : text.split("\\R", -1).length;
        lineNumbers.getChildren().clear();
        double width = gutterWidth(lineCount);
        lineNumbers.setMinWidth(width);
        lineNumbers.setPrefWidth(width);
        lineNumbers.setMaxWidth(width);

        for (int line = 1; line <= lineCount; line++) {
            Label number = new Label(Integer.toString(line));
            number.setPrefHeight(LINE_HEIGHT);
            number.setMinHeight(LINE_HEIGHT);
            number.setMaxHeight(LINE_HEIGHT);
            number.setStyle("-fx-text-fill: #777777; -fx-font-family: monospace; -fx-font-size: 13px;");
            lineNumbers.getChildren().add(number);
        }

        textArea.setPadding(new Insets(4, HORIZONTAL_PADDING, 4, HORIZONTAL_PADDING));
    }

    private static double gutterWidth(int lineCount) {
        int digits = Integer.toString(lineCount).length();
        return digits * 8 + 2 * GUTTER_PADDING + HORIZONTAL_PADDING;
    }
}
