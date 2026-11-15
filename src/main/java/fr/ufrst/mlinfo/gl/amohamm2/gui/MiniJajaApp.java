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
    private final LineNumberedTextArea editor = new LineNumberedTextArea();
    private final TextArea output = new TextArea();

    @Override
    public void start(Stage stage) {
        Button load = new Button("Load");
        Button compile = new Button("Compile");
        Button execute = new Button("Execute");
        Button runJajaCodeExpression = new Button("Run as JajaCode expression");

        editor.setPromptText("Class-wrapped MiniJaja program, or an arithmetic/logical expression for the JajaCode button");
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

        runJajaCodeExpression.setOnAction(e -> {
            try {
                output.setText(service.runJajaCodeExpression(editor.getText()));
            } catch (MiniJajaException ex) { showError(ex); }
        });

        HBox buttons = new HBox(8, load, compile, execute, runJajaCodeExpression);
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
    }

    public static void main(String[] args) { launch(args); }
}
