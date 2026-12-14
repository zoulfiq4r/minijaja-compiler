package fr.ufrst.mlinfo.gl.amohamm2.gui;

import fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeInterpreter;
import javafx.application.Application;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.util.Duration;


import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

public class MiniJajaApp extends Application {
    private final BiFunction<FileChooser, Stage, File> chooseOpenFile;
    private final BiFunction<FileChooser, Stage, File> chooseSaveFile;
    private final MiniJajaService service = new MiniJajaService();
    private final TabPane editorTabs = new TabPane();
    private final TabPane bottomTabs = new TabPane();
    private final TextArea console = outputArea();
    private final TextArea problems = outputArea();
    private final TextArea buildLog = outputArea();
    private final TextArea memoryInspector = outputArea();
    private final TextField breakpointInstruction = new TextField();
    private final Label breakpointList = new Label("Breakpoints: none");
    private final Label status = new Label("Ready");
    private final Label cursor = new Label("Ln 1, Col 1");
    private final Label fileType = new Label("MiniJaja");
    private final List<EditorDocument> documents = new ArrayList<>();
    private Stage stage;
    private Scene scene;
    private Timeline debugTimeline;
    private String displayedDebugOutput = "";
    private int untitledNumber = 1;

    public MiniJajaApp() {
        this(FileChooser::showOpenDialog, FileChooser::showSaveDialog);
    }

    MiniJajaApp(BiFunction<FileChooser, Stage, File> chooseOpenFile,
                BiFunction<FileChooser, Stage, File> chooseSaveFile) {
        this.chooseOpenFile = chooseOpenFile;
        this.chooseSaveFile = chooseSaveFile;
    }

    @Override
    public void start(Stage primaryStage) {
        stage = primaryStage;
        console.setId("console-output");
        problems.setId("problems-output");
        buildLog.setId("build-log-output");
        memoryInspector.setId("memory-output");
        bottomTabs.setId("bottom-panel");
        BorderPane root = new BorderPane();
        root.getStyleClass().add("app-root");
        root.setTop(new VBox(createMenuBar(), createToolbar(), createDebugToolbar()));

        editorTabs.setId("editor-tabs");
        editorTabs.getStyleClass().add("editor-tabs");
        editorTabs.getSelectionModel().selectedItemProperty().addListener(
                (observable, oldTab, newTab) -> {
                    stopDebugTimeline();
                    updateStatusForCurrentDocument();
                    updateBreakpointLabel();
                    refreshMemoryView();
                });

        bottomTabs.getStyleClass().add("bottom-tabs");
        bottomTabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        BorderPane consolePanel = new BorderPane(console);
        consolePanel.setTop(new ToolBar(toolbarButton("Clear Console", console::clear)));
        bottomTabs.getTabs().addAll(
                panelTab("Console", consolePanel),
                panelTab("Problems", problems),
                panelTab("Build Log", buildLog),
                panelTab("Memory", memoryInspector));
        bottomTabs.setPrefHeight(170);

        SplitPane center = new SplitPane(editorTabs, bottomTabs);
        center.setOrientation(javafx.geometry.Orientation.VERTICAL);
        center.setDividerPositions(0.72);
        root.setCenter(center);
        root.setBottom(createStatusBar());

        scene = new Scene(root, 1100, 720);
        applyTheme(false);
        primaryStage.setTitle("MiniJaja Workbench");
        primaryStage.setScene(scene);
        primaryStage.setOnCloseRequest(event -> {
            if (!confirmCloseAll()) event.consume();
        });
        newDocument("""
                class HelloWorld {
                    main {
                        writeln("Hello World!");
                    }
                }
                """);
        primaryStage.show();
    }

    private void startDebug() {
        stopDebugTimeline();
        EditorDocument document = currentDocument().orElse(null);
        if (document == null) return;
        displayedDebugOutput = "";
        renderDebugResult(document.workflow.startDebug(document.editor.getText()));
    }

    private void stepDebug() {
        stopDebugTimeline();
        EditorDocument document = currentDocument().orElse(null);
        if (document == null) return;
        renderDebugResult(document.workflow.stepDebug(document.editor.getText()));
    }

    private void continueDebug() {
        EditorDocument document = currentDocument().orElse(null);
        if (document == null) return;
        MiniJajaDocumentWorkflow.DebugActionResult result =
                document.workflow.continueDebug(document.editor.getText());
        renderDebugResult(result);
        if (!result.successful() || !result.running()) return;

        stopDebugTimeline();
        debugTimeline = new Timeline(new KeyFrame(Duration.millis(20), event -> {
            MiniJajaDocumentWorkflow.DebugActionResult next =
                    document.workflow.advanceDebug(document.editor.getText());
            renderDebugResult(next);
            if (!next.running()) stopDebugTimeline();
        }));
        debugTimeline.setCycleCount(Timeline.INDEFINITE);
        debugTimeline.play();
    }

    private void stopDebug() {
        stopDebugTimeline();
        EditorDocument document = currentDocument().orElse(null);
        if (document == null) return;
        renderDebugResult(document.workflow.stopDebug(document.editor.getText()));
    }

    private void toggleBreakpoint() {
        EditorDocument document = currentDocument().orElse(null);
        if (document == null) return;
        try {
            int instruction = Integer.parseInt(breakpointInstruction.getText().trim());
            boolean added = document.workflow.toggleBreakpoint(instruction);
            updateBreakpointLabel();
            setStatus((added ? "Added" : "Removed") + " breakpoint at instruction " + instruction);
        } catch (NumberFormatException exception) {
            showError(new MiniJajaException("Enter a one-based JajaCode instruction number."));
        } catch (IllegalArgumentException exception) {
            showError(new MiniJajaException(exception.getMessage()));
        }
    }

    private void renderDebugResult(MiniJajaDocumentWorkflow.DebugActionResult result) {
        JajaCodeInterpreter.DebugSnapshot snapshot = result.snapshot();
        if (snapshot != null) {
            appendDebugOutput(snapshot.output());
            String current = snapshot.completed() ? "program complete"
                    : "#" + snapshot.instructionNumber() + " " + snapshot.instruction();
            memoryInspector.setText("Debugger: " + result.text() + System.lineSeparator()
                    + "Current JajaCode instruction: " + current
                    + System.lineSeparator()
                    + "Operand stack (top first): " + snapshot.operandStack()
                    + System.lineSeparator()
                    + "Program output:" + System.lineSeparator() + snapshot.output()
                    + System.lineSeparator()
                    + snapshot.memory().toDisplayString());
        }
        if (!result.successful()) {
            showError(new MiniJajaException(result.text()));
        } else {
            setStatus(result.text());
            if (snapshot != null) bottomTabs.getSelectionModel().select(3);
        }
    }

    private void appendDebugOutput(String output) {
        if (output.startsWith(displayedDebugOutput) && output.length() > displayedDebugOutput.length()) {
            console.appendText(output.substring(displayedDebugOutput.length()));
        }
        displayedDebugOutput = output;
    }

    private void refreshMemoryView() {
        currentDocument().map(document -> document.workflow.lastMemorySnapshot())
                .ifPresentOrElse(snapshot -> memoryInspector.setText(snapshot.toDisplayString()),
                        memoryInspector::clear);
    }

    private void updateBreakpointLabel() {
        currentDocument().ifPresentOrElse(
                document -> breakpointList.setText(document.workflow.breakpoints().isEmpty()
                        ? "Breakpoints: none" : "Breakpoints: " + document.workflow.breakpoints()),
                () -> breakpointList.setText("Breakpoints: none"));
    }

    private void stopDebugTimeline() {
        if (debugTimeline != null) {
            debugTimeline.stop();
            debugTimeline = null;
        }
    }

    private MenuBar createMenuBar() {
        Menu file = new Menu("File");
        MenuItem newFile = menuItem("New", "Ctrl+N", this::newDocument);
        MenuItem open = menuItem("Open", "Ctrl+O", () -> openFile(stage));
        MenuItem save = menuItem("Save", "Ctrl+S", () -> saveCurrent(stage));
        MenuItem saveAs = menuItem("Save As", "Ctrl+Shift+S", () -> saveAs(stage));
        MenuItem close = menuItem("Close Tab", "Ctrl+W", this::closeCurrentDocument);
        file.getItems().addAll(newFile, open, save, saveAs, new SeparatorMenuItem(), close);

        Menu edit = new Menu("Edit");
        MenuItem selectAll = new MenuItem("Select All");
        selectAll.setAccelerator(new KeyCodeCombination(KeyCode.A, KeyCombination.SHORTCUT_DOWN));
        selectAll.setOnAction(event -> currentEditor().ifPresent(LineNumberedTextArea::selectAll));
        edit.getItems().add(selectAll);

        Menu run = new Menu("Run");
        run.getItems().addAll(
                menuItem("Compile", "F6", this::compileCurrent),
                menuItem("Run Compiled Program", "F5", this::runCompiledProgram),
                menuItem("Show JajaCode", "Ctrl+F5", this::showJajaCode),
                menuItem("Evaluate Expression", "Shift+F5", this::evaluateExpression));
        run.getItems().addAll(
                new SeparatorMenuItem(),
                menuItem("Start Debug", "F7", this::startDebug),
                menuItem("Step", "F8", this::stepDebug),
                menuItem("Continue", "F9", this::continueDebug),
                menuItem("Stop Debug", "Shift+F9", this::stopDebug));

        Menu view = new Menu("View");
        CheckMenuItem showBottom = new CheckMenuItem("Show bottom panel");
        showBottom.setSelected(true);
        showBottom.setOnAction(event -> {
            bottomTabs.setVisible(showBottom.isSelected());
            bottomTabs.setManaged(showBottom.isSelected());
        });
        ToggleGroup themeGroup = new ToggleGroup();
        RadioMenuItem darkTheme = new RadioMenuItem("Dark");
        RadioMenuItem lightTheme = new RadioMenuItem("Light");
        darkTheme.setToggleGroup(themeGroup);
        lightTheme.setToggleGroup(themeGroup);
        darkTheme.setSelected(true);
        darkTheme.setOnAction(event -> applyTheme(false));
        lightTheme.setOnAction(event -> applyTheme(true));
        Menu theme = new Menu("Theme");
        theme.getItems().addAll(darkTheme, lightTheme);

        view.getItems().addAll(showBottom, new SeparatorMenuItem(), theme);

        Menu help = new Menu("Help");
        MenuItem about = new MenuItem("About MiniJaja Workbench");
        about.setOnAction(event -> showInfo("MiniJaja Workbench", "A JavaFX environment for MiniJaja compilation."));
        help.getItems().add(about);
        return new MenuBar(file, edit, view, run, help);
    }

    private void applyTheme(boolean light) {
        String stylesheet = light ? "/light-theme.css" : "/dark-theme.css";
        scene.getStylesheets().setAll(getClass().getResource(stylesheet).toExternalForm());
    }

    private ToolBar createToolbar() {
        Button newButton = toolbarButton("New", this::newDocument);
        Button openButton = toolbarButton("Open", () -> openFile(stage));
        Button saveButton = toolbarButton("Save", () -> saveCurrent(stage));
        Button compileButton = toolbarButton("Compile",
                "Compile a complete class-wrapped MiniJaja program.", this::compileCurrent);
        Button runButton = toolbarButton("Run Compiled Program",
                "Run this document's compiled MiniJaja program.", this::runCompiledProgram);
        Button showJajaCodeButton = toolbarButton("Show JajaCode",
                "Inspect the generated instructions for this document's compiled program.", this::showJajaCode);
        Button expressionButton = toolbarButton("Evaluate Expression",
                "Evaluate a standalone arithmetic or logical expression.", this::evaluateExpression);
        Separator separator = new Separator();
        ToolBar toolbar = new ToolBar(newButton, openButton, saveButton, separator,
                compileButton, runButton, showJajaCodeButton, expressionButton);
        toolbar.getStyleClass().add("main-toolbar");
        return toolbar;
    }

    private ToolBar createDebugToolbar() {
        Button debugButton = toolbarButton("Debug", "Start a JajaCode debug session.", this::startDebug);
        Button stepButton = toolbarButton("Step", "Execute one JajaCode instruction.", this::stepDebug);
        Button continueButton = toolbarButton("Continue",
                "Continue execution until a breakpoint or program completion.", this::continueDebug);
        Button stopDebugButton = toolbarButton("Stop", "Stop the current debug session.", this::stopDebug);
        breakpointInstruction.setPromptText("Instruction #");
        breakpointInstruction.setPrefColumnCount(9);
        breakpointInstruction.setId("breakpoint-instruction");
        Button toggleBreakpointButton = toolbarButton("Toggle Breakpoint",
                "Add or remove a breakpoint at a one-based JajaCode instruction.", this::toggleBreakpoint);
        ToolBar toolbar = new ToolBar(debugButton, stepButton, continueButton, stopDebugButton,
                breakpointInstruction, toggleBreakpointButton, breakpointList);
        toolbar.getStyleClass().add("main-toolbar");
        return toolbar;
    }

    private HBox createStatusBar() {
        HBox bar = new HBox(14, status, new Separator(javafx.geometry.Orientation.VERTICAL),
                cursor, fileType);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(5, 10, 5, 10));
        bar.getStyleClass().add("status-bar");
        HBox.setHgrow(status, Priority.ALWAYS);
        return bar;
    }

    private void newDocument() {
        newDocument("");
    }

    private void newDocument(String source) {
        LineNumberedTextArea editor = new LineNumberedTextArea();
        editor.setText(source);
        EditorDocument document = new EditorDocument(editor, null,
                "Untitled-" + untitledNumber++ + ".mjj", new MiniJajaDocumentWorkflow(service));
        addDocument(document);
        editor.requestEditorFocus();
    }

    private void addDocument(EditorDocument document) {
        documents.add(document);
        Tab tab = new Tab(document.displayName(), document.editor);
        tab.setUserData(document);
        tab.setOnClosed(event -> documents.remove(document));
        tab.setOnCloseRequest(event -> {
            if (document.dirty && !confirm("Unsaved changes", "Close without saving " + document.name + "?")) {
                event.consume();
            }
        });
        document.tab = tab;
        document.editor.setPromptText("Write a class-wrapped MiniJaja program here...");
        document.editor.caretPositionProperty().addListener((observable, oldValue, newValue) ->
                updateCursor(document.editor, newValue.intValue()));
        document.editor.textProperty().addListener((observable, oldText, newText) -> {
            if (!document.loading) {
                document.dirty = true;
                stopDebugTimeline();
                document.workflow.invalidateCompiledProgram();
                memoryInspector.clear();
                updateTabTitle(document);
                updateBreakpointLabel();
            }
        });
        editorTabs.getTabs().add(tab);
        editorTabs.getSelectionModel().select(tab);
        updateCursor(document.editor, document.editor.caretPositionProperty().get());
    }

    private void openFile(Stage owner) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Open MiniJaja File");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("MiniJaja files", "*.mjj", "*.mj", "*.txt"));
        File file = chooseOpenFile.apply(chooser, owner);
        if (file == null) return;
        try {
            EditorDocument document = new EditorDocument(new LineNumberedTextArea(),
                    file.toPath(), file.getName(), new MiniJajaDocumentWorkflow(service));
            document.loading = true;
            document.editor.setText(service.load(file.toPath()));
            document.loading = false;
            document.dirty = false;
            addDocument(document);
            setStatus("Loaded " + file.getName());
        } catch (MiniJajaException ex) {
            showError(ex);
        }
    }

    private void saveCurrent(Stage owner) {
        currentDocument().ifPresent(document -> {
            if (document.file == null) saveAs(owner);
            else saveDocument(document);
        });
    }

    private void saveAs(Stage owner) {
        EditorDocument document = currentDocument().orElse(null);
        if (document == null) return;
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save MiniJaja File");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("MiniJaja files", "*.mjj", "*.mj"));
        File file = chooseSaveFile.apply(chooser, owner);
        if (file == null) return;
        if (saveDocument(document, file.toPath())) {
            document.file = file.toPath();
            document.name = file.getName();
            updateTabTitle(document);
            setStatus("Saved " + document.name);
        }
    }

    private boolean saveDocument(EditorDocument document) {
        return saveDocument(document, document.file);
    }

    private boolean saveDocument(EditorDocument document, Path file) {
        try {
            service.save(file, document.editor.getText());
            document.dirty = false;
            updateTabTitle(document);
            setStatus("Saved " + document.name);
            return true;
        } catch (MiniJajaException ex) {
            showError(ex);
            return false;
        }
    }

    private void compileCurrent() {
        EditorDocument document = currentDocument().orElse(null);
        if (document == null) return;
        stopDebugTimeline();
        setStatus("Compiling...");
        buildLog.setText("Parsing " + document.name + System.lineSeparator()
                + "Running semantic checks..." + System.lineSeparator());
        MiniJajaDocumentWorkflow.ActionResult result = document.workflow.compile(document.editor.getText());
        memoryInspector.clear();
        updateBreakpointLabel();
        if (!result.successful()) {
            buildLog.appendText("Compilation failed." + System.lineSeparator());
            showError(new MiniJajaException(result.text()));
            return;
        }
        problems.clear();
        buildLog.appendText("Compilation successful." + System.lineSeparator());
        console.appendText("[compile] " + document.name + " succeeded" + System.lineSeparator());
        setStatus("Ready");
        bottomTabs.getSelectionModel().select(0);
    }

    private void runCompiledProgram() {
        setStatus("Running...");
        EditorDocument document = currentDocument().orElse(null);
        if (document == null) return;
        MiniJajaDocumentWorkflow.ActionResult result =
                document.workflow.executeCompiledProgram(document.editor.getText());
        if (result.successful()) {
            console.appendText("[run]" + System.lineSeparator() + result.text() + System.lineSeparator());
            refreshMemoryView();
            bottomTabs.getSelectionModel().select(0);
            setStatus("Ready");
        } else {
            showError(new MiniJajaException(result.text()));
        }
    }

    private void showJajaCode() {
        EditorDocument document = currentDocument().orElse(null);
        if (document == null) return;
        MiniJajaDocumentWorkflow.ActionResult result =
                document.workflow.showJajaCode(document.editor.getText());
        if (result.successful()) {
            console.appendText(result.text() + System.lineSeparator());
            bottomTabs.getSelectionModel().select(0);
            setStatus("Ready");
        } else {
            showError(new MiniJajaException(result.text()));
        }
    }

    private void evaluateExpression() {
        EditorDocument document = currentDocument().orElse(null);
        if (document == null) return;
        setStatus("Evaluating expression...");
        MiniJajaDocumentWorkflow.ActionResult result =
                document.workflow.evaluateExpression(document.editor.getText());
        if (result.successful()) {
            console.appendText("[expression]" + System.lineSeparator()
                    + result.text() + System.lineSeparator());
            bottomTabs.getSelectionModel().select(0);
            setStatus("Ready");
        } else {
            showError(new MiniJajaException(result.text()));
        }
    }

    private void closeCurrentDocument() {
        Tab tab = editorTabs.getSelectionModel().getSelectedItem();
        if (tab == null) return;
        EditorDocument document = (EditorDocument) tab.getUserData();
        if (document.dirty && !confirm("Unsaved changes", "Close without saving " + document.name + "?")) return;
        editorTabs.getTabs().remove(tab);
        documents.remove(document);
        if (editorTabs.getTabs().isEmpty()) newDocument();
    }

    private boolean confirmCloseAll() {
        for (EditorDocument document : new ArrayList<>(documents)) {
            if (document.dirty && !confirm("Unsaved changes", "Close without saving " + document.name + "?")) {
                return false;
            }
        }
        return true;
    }

    private java.util.Optional<EditorDocument> currentDocument() {
        Tab tab = editorTabs.getSelectionModel().getSelectedItem();
        return tab == null ? java.util.Optional.empty()
                : java.util.Optional.of((EditorDocument) tab.getUserData());
    }

    private java.util.Optional<LineNumberedTextArea> currentEditor() {
        return currentDocument().map(document -> document.editor);
    }

    private void updateTabTitle(EditorDocument document) {
        if (document.tab != null) document.tab.setText((document.dirty ? "● " : "") + document.displayName());
    }

    private void updateStatusForCurrentDocument() {
        currentDocument().ifPresent(document ->
                updateCursor(document.editor, document.editor.caretPositionProperty().get()));
    }

    private void updateCursor(LineNumberedTextArea editor, int caret) {
        String text = editor.getText();
        int line = 1;
        int column = 1;
        for (int index = 0; index < caret && index < text.length(); index++) {
            if (text.charAt(index) == '\n') {
                line++;
                column = 1;
            } else {
                column++;
            }
        }
        cursor.setText("Ln " + line + ", Col " + column);
        fileType.setText("MiniJaja");
    }

    private MenuItem menuItem(String text, String shortcut, Runnable action) {
        MenuItem item = new MenuItem(text);
        item.setAccelerator(KeyCombination.keyCombination(shortcut));
        item.setOnAction(event -> action.run());
        return item;
    }

    private Button toolbarButton(String text, Runnable action) {
        return toolbarButton(text, text, action);
    }

    private Button toolbarButton(String text, String tooltip, Runnable action) {
        Button button = new Button(text);
        button.setOnAction(event -> action.run());
        button.setTooltip(new Tooltip(tooltip));
        return button;
    }

    private Tab panelTab(String name, Node content) {
        Tab tab = new Tab(name, content);
        tab.setClosable(false);
        return tab;
    }

    private static TextArea outputArea() {
        TextArea area = new TextArea();
        area.setEditable(false);
        area.setWrapText(false);
        return area;
    }

    private void showError(MiniJajaException ex) {
        problems.setText(ex.getMessage());
        bottomTabs.getSelectionModel().select(1);
        setStatus("Error");
    }

    private void setStatus(String message) {
        status.setText(message);
    }

    private void showInfo(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    private boolean confirm(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.YES, ButtonType.NO);
        alert.setTitle(title);
        alert.setHeaderText(null);
        return alert.showAndWait().orElse(ButtonType.NO) == ButtonType.YES;
    }

    private static final class EditorDocument {
        private final LineNumberedTextArea editor;
        private Path file;
        private String name;
        private boolean dirty;
        private boolean loading;
        private final MiniJajaDocumentWorkflow workflow;
        private Tab tab;

        private EditorDocument(LineNumberedTextArea editor, Path file, String name,
                               MiniJajaDocumentWorkflow workflow) {
            this.editor = editor;
            this.file = file;
            this.name = name;
            this.workflow = workflow;
        }

        private String displayName() {
            return name + (file == null ? "" : "");
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
