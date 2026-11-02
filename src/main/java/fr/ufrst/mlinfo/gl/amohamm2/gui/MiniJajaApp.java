package fr.ufrst.mlinfo.gl.amohamm2.gui;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;

public class MiniJajaApp extends Application {
    private final MiniJajaService service = new MiniJajaService();
    private final TextArea editor = new TextArea();
    private final TextArea output = new TextArea();

    @Override
    public void start(Stage stage) {
        Button load = new Button("Load");
        Button compile = new Button("Compile");
        Button execute = new Button("Execute");

        editor.setPromptText("MiniJaja program");
        output.setEditable(false);
        output.setPromptText("Output");

        load.setOnAction(e -> {
            File f = new FileChooser().showOpenDialog(stage);
            if (f == null) return;
            try {
                editor.setText(service.load(f.toPath()));
                output.setText("File loaded. Click Compile to check it.");
            } catch (MiniJajaException ex) { showError(ex); }
        });

        compile.setOnAction(e -> {
            try {
                service.compile(editor.getText());
                output.setText("Compilation successful.");
            } catch (MiniJajaException ex) { showError(ex); }
        });

        execute.setOnAction(e -> {
            try {
                output.setText(service.execute());
            } catch (MiniJajaException ex) { showError(ex); }
        });

        HBox buttons = new HBox(8, load, compile, execute);
        VBox root = new VBox(8, buttons, editor, output);
        root.setPadding(new Insets(10));
        VBox.setVgrow(editor, Priority.ALWAYS);
        VBox.setVgrow(output, Priority.SOMETIMES);

        stage.setTitle("MiniJaja");
        stage.setScene(new Scene(root, 800, 600));
        stage.show();
    }

    private void showError(MiniJajaException ex) {
        output.setText("Error: " + ex.getMessage());
        if (ex.hasPosition()) highlight(ex.getLine(), ex.getColumn());
    }

    private void highlight(int line, int column) {
        String[] lines = editor.getText().split("\n", -1);
        int offset = 0;
        for (int i = 0; i < line - 1 && i < lines.length; i++) offset += lines[i].length() + 1;
        int pos = Math.min(offset + Math.max(0, column - 1), editor.getLength());
        editor.requestFocus();
        editor.selectRange(pos, Math.min(pos + 1, editor.getLength()));
    }

    public static void main(String[] args) { launch(args); }
}
