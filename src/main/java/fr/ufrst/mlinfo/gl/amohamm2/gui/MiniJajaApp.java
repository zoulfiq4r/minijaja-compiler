package fr.ufrst.mlinfo.gl.amohamm2.gui;

import fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeInterpreter;
import fr.ufrst.mlinfo.gl.amohamm2.jajacode.ExecutionComparisonResult;
import fr.ufrst.mlinfo.gl.amohamm2.jajacode.ExecutionComparisonService;
import fr.ufrst.mlinfo.gl.amohamm2.jajacode.MemorySnapshotComparison;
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
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.util.Duration;
import javafx.concurrent.Task;


import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MiniJajaApp extends Application {
    private static final int MAX_PENDING_RUN_OUTPUT_CHARS = 65_536;
    private final BiFunction<FileChooser, Stage, File> chooseOpenFile;
    private final BiFunction<FileChooser, Stage, File> chooseSaveFile;
    private final MiniJajaService service = new MiniJajaService();
    private final ExecutionComparisonService comparisonService = new ExecutionComparisonService();
    private final MiniJajaDocumentWorkflow projectWorkflow = new MiniJajaDocumentWorkflow(service);
    private final TabPane editorTabs = new TabPane();
    private final TabPane bottomTabs = new TabPane();
    private final TextArea console = outputArea();
    private final TextArea problems = outputArea();
    private final TextArea buildLog = outputArea();
    private final TextArea memoryInspector = outputArea();
    private final TextArea jajaCodeComparisonOutput = comparisonArea("compare-jajacode-output");
    private final TextArea jajaCodeComparisonStack = comparisonArea("compare-jajacode-stack");
    private final TextArea jajaCodeComparisonHeap = comparisonArea("compare-jajacode-heap");
    private final TextArea miniJajaComparisonOutput = comparisonArea("compare-minijaja-output");
    private final TextArea miniJajaComparisonStack = comparisonArea("compare-minijaja-stack");
    private final TextArea miniJajaComparisonHeap = comparisonArea("compare-minijaja-heap");
    private final Label comparisonHeadline = new Label("Compare a program to see both execution results.");
    private final Label comparisonOutputStatus = new Label("Output: —");
    private final Label comparisonStackStatus = new Label("Stack: —");
    private final Label comparisonHeapStatus = new Label("Heap: —");
    private final Label comparisonDocument = new Label("Active document only");
    private final VBox problemLinks = new VBox(3);
    private ScrollPane problemLinkScroll;
    private final TextField breakpointInstruction = new TextField();
    private final MenuButton breakpointList = new MenuButton("Breakpoints: none");
    private final Label status = new Label("Ready");
    private final Label cursor = new Label("Ln 1, Col 1");
    private final Label fileType = new Label("MiniJaja");
    private final List<EditorDocument> documents = new ArrayList<>();
    private Stage stage;
    private Scene scene;
    private Timeline debugTimeline;
    private Button stopExecutionButton;
    private Task<MiniJajaDocumentWorkflow.ActionResult> executionTask;
    private Task<ExecutionComparisonResult> comparisonTask;
    private volatile Thread executionThread;
    private final Object pendingRunOutputLock = new Object();
    private final StringBuilder pendingRunOutput = new StringBuilder();
    private long executionGeneration;
    private boolean runOutputFlushScheduled;
    private boolean pendingRunOutputTruncated;
    private String plainProblemText;
    private boolean autoScrollConsole = true;
    private long consoleScrollGeneration;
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
        status.setId("status-label");
        cursor.setId("cursor-status");
        bottomTabs.setId("bottom-panel");
        BorderPane root = new BorderPane();
        root.getStyleClass().add("app-root");
        root.setTop(new VBox(createMenuBar(), createToolbar(), createDebugToolbar()));

        editorTabs.setId("editor-tabs");
        editorTabs.getStyleClass().add("editor-tabs");
        editorTabs.getSelectionModel().selectedItemProperty().addListener(
                (observable, oldTab, newTab) -> {
                    if (oldTab != null && oldTab.getUserData() instanceof EditorDocument oldDocument) {
                        oldDocument.editor.clearErrorHighlight();
                    }
                    stopDebugTimeline();
                    updateStatusForCurrentDocument();
                    refreshMemoryView();
                });

        bottomTabs.getStyleClass().add("bottom-tabs");
        bottomTabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        BorderPane consolePanel = new BorderPane(console);
        CheckBox followOutput = new CheckBox("Auto-scroll");
        followOutput.setSelected(true);
        followOutput.setId("console-auto-scroll");
        followOutput.selectedProperty().addListener((observable, oldValue, selected) -> autoScrollConsole = selected);
        console.setContextMenu(new ContextMenu(
                contextMenuItem("Clear", console::clear),
                contextMenuItem("Copy All", this::copyConsole)));
        consolePanel.setTop(new ToolBar(toolbarButton("Clear Console", console::clear), followOutput));
        ScrollPane problemLinkScroll = new ScrollPane(problemLinks);
        problemLinkScroll.setFitToWidth(true);
        problemLinkScroll.setMaxHeight(92);
        problemLinkScroll.setVisible(false);
        problemLinkScroll.setManaged(false);
        BorderPane problemsPanel = new BorderPane(problems);
        problemsPanel.setTop(problemLinkScroll);
        this.problemLinkScroll = problemLinkScroll;
        bottomTabs.getTabs().addAll(
                panelTab("Console", consolePanel),
                panelTab("Problems", problemsPanel),
                panelTab("Build Log", buildLog),
                panelTab("Memory", memoryInspector),
                panelTab("Compare", createComparisonPanel()));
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
        newDocument();
        primaryStage.show();
    }

    private void startDebug() {
        stopDebugTimeline();
        displayedDebugOutput = "";
        renderDebugResult(projectWorkflow.startProjectDebug(currentProjectSources()));
    }

    private void stepDebug() {
        stopDebugTimeline();
        renderDebugResult(projectWorkflow.stepProjectDebug(currentProjectSources()));
    }

    private void continueDebug() {
        MiniJajaDocumentWorkflow.DebugActionResult result =
                projectWorkflow.continueProjectDebug(currentProjectSources());
        renderDebugResult(result);
        if (!result.successful() || !result.running()) return;

        stopDebugTimeline();
        debugTimeline = new Timeline(new KeyFrame(Duration.millis(20), event -> {
            MiniJajaDocumentWorkflow.DebugActionResult next =
                    projectWorkflow.advanceProjectDebug(currentProjectSources());
            renderDebugResult(next);
            if (!next.running()) stopDebugTimeline();
        }));
        debugTimeline.setCycleCount(Timeline.INDEFINITE);
        debugTimeline.play();
    }

    private void stopDebug() {
        stopDebugTimeline();
        renderDebugResult(projectWorkflow.stopProjectDebug(currentProjectSources()));
    }

    private void toggleBreakpoint() {
        EditorDocument document = currentDocument().orElse(null);
        if (document == null) return;
        try {
            int instruction = Integer.parseInt(breakpointInstruction.getText().trim());
            boolean added = projectWorkflow.toggleBreakpoint(instruction);
            breakpointInstruction.selectAll();
            updateBreakpointMenu();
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
                    + "Temporary values and return addresses (top first): " + snapshot.operandStack()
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
            appendConsole(output.substring(displayedDebugOutput.length()));
        }
        displayedDebugOutput = output;
    }

    void appendConsole(String text) {
        double previousScrollTop = console.getScrollTop();
        double previousScrollLeft = console.getScrollLeft();
        long scrollGeneration = ++consoleScrollGeneration;
        console.appendText(text);
        int newlineCount = 0;
        String current = console.getText();
        for (int index = 0; index < current.length(); index++) {
            if (current.charAt(index) == '\n') newlineCount++;
        }
        int lineCount = newlineCount + (current.endsWith("\n") ? 0 : 1);
        if (lineCount > 10_000) {
            int toRemove = lineCount - 10_000;
            int removeThrough = 0;
            for (int index = 0; index < current.length() && toRemove > 0; index++) {
                if (current.charAt(index) == '\n') {
                    removeThrough = index + 1;
                    toRemove--;
                }
            }
            if (removeThrough > 0) {
                console.deleteText(0, removeThrough);
            }
        }
        if (autoScrollConsole) {
            console.positionCaret(console.getLength());
            console.setScrollTop(Double.MAX_VALUE);
        } else {
            // TextArea scrolls its caret into view during layout, so restore the saved
            // viewport after the control has finished processing the appended text.
            PauseTransition restoreViewport = new PauseTransition(Duration.millis(50));
            restoreViewport.setOnFinished(event -> {
                if (!autoScrollConsole && scrollGeneration == consoleScrollGeneration) {
                    console.setScrollLeft(previousScrollLeft);
                    console.setScrollTop(previousScrollTop);
                }
            });
            restoreViewport.play();
        }
    }

    private void copyConsole() {
        int caret = console.getCaretPosition();
        console.selectAll();
        console.copy();
        console.positionCaret(caret);
    }

    private static MenuItem contextMenuItem(String text, Runnable action) {
        MenuItem item = new MenuItem(text);
        item.setOnAction(event -> action.run());
        return item;
    }

    private void refreshMemoryView() {
        java.util.Optional.ofNullable(projectWorkflow.lastMemorySnapshot())
                .ifPresentOrElse(snapshot -> memoryInspector.setText(snapshot.toDisplayString()),
                        memoryInspector::clear);
    }

    private void updateBreakpointMenu() {
        List<Integer> numbers = projectWorkflow.breakpoints().stream().sorted().toList();
        breakpointList.getItems().clear();
        breakpointList.setDisable(numbers.isEmpty());
        breakpointList.setText(numbers.isEmpty() ? "Breakpoints: none" : "Breakpoints: " + numbers);
        if (numbers.isEmpty()) return;

        breakpointList.getItems().add(contextMenuItem("Clear All Breakpoints", () -> {
            projectWorkflow.clearBreakpoints();
            updateBreakpointMenu();
            setStatus("Cleared all breakpoints");
        }));
        breakpointList.getItems().add(new SeparatorMenuItem());
        for (int number : numbers) {
            breakpointList.getItems().add(contextMenuItem("Remove #" + number, () -> {
                projectWorkflow.removeBreakpoint(number);
                updateBreakpointMenu();
                setStatus("Removed breakpoint at instruction " + number);
            }));
        }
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
                menuItem("Evaluate Expression", "Shift+F5", this::evaluateExpression),
                menuItem("Compare MiniJaja and JajaCode", "Ctrl+Shift+F5", this::compareActiveDocument));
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
        stopExecutionButton = toolbarButton("Stop", "Stop the running MiniJaja program.", this::stopExecution);
        stopExecutionButton.setId("stop-execution");
        stopExecutionButton.setDisable(true);
        Button showJajaCodeButton = toolbarButton("Show JajaCode",
                "Inspect the generated instructions for this document's compiled program.", this::showJajaCode);
        Button expressionButton = toolbarButton("Evaluate Expression",
                "Evaluate a standalone arithmetic or logical expression.", this::evaluateExpression);
        Button compareButton = toolbarButton("Compare",
                "Run the active program through MiniJaja and JajaCode, then compare output and memory.",
                this::compareActiveDocument);
        Separator separator = new Separator();
        ToolBar toolbar = new ToolBar(newButton, openButton, saveButton, separator,
                compileButton, runButton, stopExecutionButton, showJajaCodeButton, expressionButton, compareButton);
        toolbar.getStyleClass().add("main-toolbar");
        return toolbar;
    }

    private ToolBar createDebugToolbar() {
        Button debugButton = toolbarButton("Debug", "Start a JajaCode debug session.", this::startDebug);
        Button stepButton = toolbarButton("Step", "Execute one JajaCode instruction.", this::stepDebug);
        Button continueButton = toolbarButton("Continue",
                "Continue execution until a breakpoint or program completion.", this::continueDebug);
        Button stopDebugButton = toolbarButton("Stop Debug", "Stop the current debug session.", this::stopDebug);
        breakpointInstruction.setPromptText("Instruction #");
        breakpointInstruction.setPrefColumnCount(9);
        breakpointInstruction.setId("breakpoint-instruction");
        breakpointInstruction.setOnAction(event -> toggleBreakpoint());
        breakpointList.setId("breakpoint-list");
        breakpointList.setMaxWidth(220);
        breakpointList.setTooltip(new Tooltip("Remove one JajaCode breakpoint or clear all."));
        updateBreakpointMenu();
        Button toggleBreakpointButton = toolbarButton("Toggle Breakpoint",
                "Add or remove a breakpoint at a one-based JajaCode instruction.", this::toggleBreakpoint);
        ToolBar toolbar = new ToolBar(debugButton, stepButton, continueButton, stopDebugButton,
                breakpointInstruction, toggleBreakpointButton, breakpointList);
        toolbar.getStyleClass().add("main-toolbar");
        return toolbar;
    }

    private Node createComparisonPanel() {
        comparisonHeadline.setId("comparison-headline");
        comparisonHeadline.getStyleClass().add("comparison-headline");
        comparisonDocument.setId("comparison-document");
        HBox statuses = new HBox(18, comparisonOutputStatus, comparisonStackStatus, comparisonHeapStatus);
        statuses.getStyleClass().add("comparison-statuses");
        VBox header = new VBox(4, comparisonHeadline, statuses, comparisonDocument);
        header.setPadding(new Insets(8));

        SplitPane sides = new SplitPane(
                comparisonSide("JajaCode VM", jajaCodeComparisonOutput,
                        jajaCodeComparisonStack, jajaCodeComparisonHeap),
                comparisonSide("MiniJaja interpreter", miniJajaComparisonOutput,
                        miniJajaComparisonStack, miniJajaComparisonHeap));
        sides.setOrientation(javafx.geometry.Orientation.HORIZONTAL);
        sides.setDividerPositions(0.5);
        sides.setPadding(new Insets(4));
        BorderPane panel = new BorderPane(sides);
        panel.setTop(header);
        panel.setMinHeight(190);
        return panel;
    }

    private static VBox comparisonSide(String title, TextArea output, TextArea stack, TextArea heap) {
        Label heading = new Label(title);
        heading.getStyleClass().add("comparison-side-heading");
        VBox side = new VBox(5, heading,
                comparisonSection("Output", output, 3),
                comparisonSection("Stack", stack, 5),
                comparisonSection("Heap", heap, 4));
        side.setPadding(new Insets(5));
        side.getStyleClass().add("comparison-side");
        return side;
    }

    private static VBox comparisonSection(String title, TextArea area, int rows) {
        Label heading = new Label(title);
        area.setPrefRowCount(rows);
        VBox section = new VBox(2, heading, area);
        VBox.setVgrow(area, Priority.ALWAYS);
        return section;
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
        newDocument(helloWorldTemplate(untitledNumber));
    }

    private static String helloWorldTemplate(int documentNumber) {
        return "class Untitled" + documentNumber + " {\n"
                + "  main {\n"
                + "    writeln(\"Hello World!\");\n"
                + "  }\n"
                + "}";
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
                document.diagnostic = null;
                document.editor.clearErrorHighlight();
                plainProblemText = null;
                stopDebugTimeline();
                projectWorkflow.invalidateCompiledProgram();
                documents.forEach(item -> item.workflow.invalidateCompiledProgram());
                memoryInspector.clear();
                updateTabTitle(document);
                updateBreakpointMenu();
                renderProblemPanel();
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
        List<MiniJajaService.SourceUnit> sources = currentProjectSources();
        buildLog.setText("Parsing " + sources.size() + " project source file(s)..." + System.lineSeparator()
                + "Running semantic checks..." + System.lineSeparator());
        MiniJajaDocumentWorkflow.ActionResult result = projectWorkflow.compileProject(sources);
        memoryInspector.clear();
        updateBreakpointMenu();
        if (!result.successful()) {
            buildLog.appendText("Compilation failed." + System.lineSeparator());
            for (EditorDocument item : documents) item.diagnostic = null;
            plainProblemText = null;
            EditorDocument target = documentForDiagnostic(result.sourceName(), document);
            target.diagnostic = new MiniJajaException(result.text(), result.line(), result.column(), target.name);
            renderProblemPanel();
            bottomTabs.getSelectionModel().select(1);
            setStatus("Error");
            return;
        }
        for (EditorDocument item : documents) {
            item.diagnostic = null;
            item.editor.clearErrorHighlight();
        }
        plainProblemText = null;
        renderProblemPanel();
        buildLog.appendText("Compilation successful." + System.lineSeparator());
        appendConsole("[compile] " + sources.size() + " project source file(s) compiled" + System.lineSeparator());
        setStatus("Ready");
        bottomTabs.getSelectionModel().select(0);
    }

    private void runCompiledProgram() {
        if (executionTask != null || comparisonTask != null || currentDocument().isEmpty()) return;
        List<MiniJajaService.SourceUnit> sources = currentProjectSources();
        long runId = beginStreamingExecution();
        appendConsole("[run]" + System.lineSeparator());
        bottomTabs.getSelectionModel().select(0);
        setStatus("Running...");
        Task<MiniJajaDocumentWorkflow.ActionResult> task = new Task<>() {
            @Override
            protected MiniJajaDocumentWorkflow.ActionResult call() {
                executionThread = Thread.currentThread();
                return projectWorkflow.executeCompiledProject(sources,
                        output -> queueExecutionOutput(runId, output));
            }
        };
        executionTask = task;
        task.setOnSucceeded(event -> finishExecution(task.getValue(), runId));
        task.setOnFailed(event -> finishExecutionFailure(task.getException(), runId));
        task.setOnCancelled(event -> finishStoppedExecution(runId));
        executionThread = new Thread(executionTask, "MiniJaja-program-execution");
        executionThread.setDaemon(true);
        stopExecutionButton.setDisable(false);
        executionThread.start();
    }

    private void compareActiveDocument() {
        EditorDocument document = currentDocument().orElse(null);
        if (document == null || executionTask != null || comparisonTask != null) return;
        String source = document.editor.getText();
        if (source.isBlank()) {
            showError(new MiniJajaException("The active document is empty."));
            return;
        }

        comparisonHeadline.setText("Comparison is running...");
        comparisonDocument.setText("Active document: " + document.name
                + " (other open tabs are not included)");
        clearComparisonDetails();
        bottomTabs.getSelectionModel().select(4);
        setStatus("Comparing MiniJaja and JajaCode...");

        Task<ExecutionComparisonResult> task = new Task<>() {
            @Override
            protected ExecutionComparisonResult call() {
                executionThread = Thread.currentThread();
                return comparisonService.compareProgram(source);
            }
        };
        comparisonTask = task;
        task.setOnSucceeded(event -> finishComparison(task.getValue(), document.name));
        task.setOnFailed(event -> finishComparisonFailure(task.getException()));
        task.setOnCancelled(event -> finishComparisonCancelled());
        executionThread = new Thread(task, "MiniJaja-execution-comparison");
        executionThread.setDaemon(true);
        stopExecutionButton.setDisable(false);
        executionThread.start();
    }

    private void finishComparison(ExecutionComparisonResult result, String documentName) {
        comparisonTask = null;
        executionThread = null;
        stopExecutionButton.setDisable(true);
        renderComparison(result, documentName);
        bottomTabs.getSelectionModel().select(4);
        setStatus("Comparison complete");
    }

    private void finishComparisonFailure(Throwable failure) {
        comparisonTask = null;
        executionThread = null;
        stopExecutionButton.setDisable(true);
        comparisonHeadline.setText("Comparison failed");
        setComparisonStatus(comparisonOutputStatus, "Output", "ERROR");
        setComparisonStatus(comparisonStackStatus, "Stack", "UNAVAILABLE");
        setComparisonStatus(comparisonHeapStatus, "Heap", "UNAVAILABLE");
        miniJajaComparisonOutput.setText(failureMessage(failure));
        bottomTabs.getSelectionModel().select(4);
        setStatus("Comparison failed");
    }

    private void finishComparisonCancelled() {
        comparisonTask = null;
        executionThread = null;
        stopExecutionButton.setDisable(true);
        comparisonHeadline.setText("Comparison stopped");
        miniJajaComparisonOutput.setText("Execution terminated by user.");
        jajaCodeComparisonOutput.setText("Execution terminated by user.");
        setComparisonStatus(comparisonOutputStatus, "Output", "ERROR");
        setComparisonStatus(comparisonStackStatus, "Stack", "UNAVAILABLE");
        setComparisonStatus(comparisonHeapStatus, "Heap", "UNAVAILABLE");
        appendConsole("[stop] Comparison terminated by user" + System.lineSeparator());
        setStatus("Ready");
    }

    private void renderComparison(ExecutionComparisonResult result, String documentName) {
        boolean bothSucceeded = result.miniJajaSucceeded() && result.jajaCodeSucceeded();
        String outputStatus = !bothSucceeded ? "ERROR"
                : result.outputMatches() ? "MATCH" : "DIFFERENT";
        MemorySnapshotComparison.Comparison memory = result.memoryComparison();
        String stackStatus = !bothSucceeded ? "ERROR"
                : memory == null ? "UNAVAILABLE" : memory.stackMatches() ? "MATCH" : "DIFFERENT";
        String heapStatus = !bothSucceeded ? "ERROR"
                : memory == null ? "UNAVAILABLE" : memory.heapMatches() ? "MATCH" : "DIFFERENT";

        boolean hasDifferent = "DIFFERENT".equals(outputStatus) || "DIFFERENT".equals(stackStatus)
                || "DIFFERENT".equals(heapStatus);
        boolean hasError = "ERROR".equals(outputStatus) || "ERROR".equals(stackStatus)
                || "ERROR".equals(heapStatus) || "UNAVAILABLE".equals(stackStatus)
                || "UNAVAILABLE".equals(heapStatus);
        comparisonHeadline.setText(hasError ? "Comparison: EXECUTION ERROR"
                : hasDifferent ? "Comparison: DIFFERENCES FOUND" : "Comparison: ALL MATCH");
        comparisonDocument.setText("Active document: " + documentName
                + (bothSucceeded ? "  •  Memory at the end of main, before cleanup" : ""));
        setComparisonStatus(comparisonOutputStatus, "Output", outputStatus);
        setComparisonStatus(comparisonStackStatus, "Stack", stackStatus);
        setComparisonStatus(comparisonHeapStatus, "Heap", heapStatus);

        jajaCodeComparisonOutput.setText(displayResult(result.jajaCodeResult(), result.jajaCodeError()));
        miniJajaComparisonOutput.setText(displayResult(result.miniJajaResult(), result.miniJajaError()));
        MemorySnapshotComparison.Side jajaView = MemorySnapshotComparison.view(result.jajaCodeMemory());
        MemorySnapshotComparison.Side miniView = MemorySnapshotComparison.view(result.miniJajaMemory());
        jajaCodeComparisonStack.setText(jajaView.stackText());
        jajaCodeComparisonHeap.setText(jajaView.heapText());
        miniJajaComparisonStack.setText(miniView.stackText());
        miniJajaComparisonHeap.setText(miniView.heapText());
    }

    private void clearComparisonDetails() {
        jajaCodeComparisonOutput.clear();
        jajaCodeComparisonStack.clear();
        jajaCodeComparisonHeap.clear();
        miniJajaComparisonOutput.clear();
        miniJajaComparisonStack.clear();
        miniJajaComparisonHeap.clear();
        setComparisonStatus(comparisonOutputStatus, "Output", "—");
        setComparisonStatus(comparisonStackStatus, "Stack", "—");
        setComparisonStatus(comparisonHeapStatus, "Heap", "—");
    }

    private static String displayResult(Object value, String error) {
        String text = value == null ? "" : value.toString();
        if (error != null) {
            if (!text.isEmpty() && !text.endsWith("\n")) text += System.lineSeparator();
            return text + "ERROR: " + error;
        }
        return text.isEmpty() ? "<empty output>" : text;
    }

    private static String failureMessage(Throwable failure) {
        return failure == null || failure.getMessage() == null
                ? "Unknown comparison error." : failure.getMessage();
    }

    private static void setComparisonStatus(Label label, String name, String value) {
        label.setText(name + ": " + value);
        label.getStyleClass().removeAll("comparison-match", "comparison-different", "comparison-error");
        label.getStyleClass().add(switch (value) {
            case "MATCH" -> "comparison-match";
            case "DIFFERENT" -> "comparison-different";
            case "ERROR", "UNAVAILABLE" -> "comparison-error";
            default -> "comparison-neutral";
        });
    }

    private long beginStreamingExecution() {
        synchronized (pendingRunOutputLock) {
            executionGeneration++;
            pendingRunOutput.setLength(0);
            runOutputFlushScheduled = false;
            pendingRunOutputTruncated = false;
            return executionGeneration;
        }
    }

    private void queueExecutionOutput(long runId, String text) {
        boolean scheduleFlush = false;
        synchronized (pendingRunOutputLock) {
            if (runId != executionGeneration) return;
            pendingRunOutput.append(text);
            if (pendingRunOutput.length() > MAX_PENDING_RUN_OUTPUT_CHARS) {
                int excess = pendingRunOutput.length() - MAX_PENDING_RUN_OUTPUT_CHARS;
                int nextLine = pendingRunOutput.indexOf(System.lineSeparator(), excess);
                int removeThrough = nextLine < 0 ? excess : nextLine + System.lineSeparator().length();
                pendingRunOutput.delete(0, removeThrough);
                pendingRunOutputTruncated = true;
            }
            if (!runOutputFlushScheduled) {
                runOutputFlushScheduled = true;
                scheduleFlush = true;
            }
        }
        if (scheduleFlush) javafx.application.Platform.runLater(() -> flushExecutionOutput(runId));
    }

    private void flushExecutionOutput(long runId) {
        String batch;
        boolean truncated;
        synchronized (pendingRunOutputLock) {
            if (runId != executionGeneration) return;
            batch = pendingRunOutput.toString();
            pendingRunOutput.setLength(0);
            truncated = pendingRunOutputTruncated;
            pendingRunOutputTruncated = false;
            runOutputFlushScheduled = false;
        }
        appendExecutionOutput(batch, truncated);
    }

    private void finishStreamingExecution(long runId) {
        String batch;
        boolean truncated;
        synchronized (pendingRunOutputLock) {
            if (runId != executionGeneration) return;
            executionGeneration++;
            batch = pendingRunOutput.toString();
            pendingRunOutput.setLength(0);
            truncated = pendingRunOutputTruncated;
            pendingRunOutputTruncated = false;
            runOutputFlushScheduled = false;
        }
        appendExecutionOutput(batch, truncated);
    }

    private void appendExecutionOutput(String batch, boolean truncated) {
        if (truncated) {
            appendConsole("[earlier output trimmed while the program was running]"
                    + System.lineSeparator());
        }
        if (!batch.isEmpty()) appendConsole(batch);
    }

    private void stopExecution() {
        Task<MiniJajaDocumentWorkflow.ActionResult> running = executionTask;
        Task<ExecutionComparisonResult> comparing = comparisonTask;
        Thread worker = executionThread;
        if (running == null && comparing == null) return;
        if (running != null) running.cancel(true);
        if (comparing != null) comparing.cancel(true);
        if (worker != null) worker.interrupt();
    }

    private void finishExecution(MiniJajaDocumentWorkflow.ActionResult result, long runId) {
        finishStreamingExecution(runId);
        executionTask = null;
        executionThread = null;
        stopExecutionButton.setDisable(true);
        if (result.successful()) {
            if (!result.text().isEmpty() && !result.text().endsWith(System.lineSeparator())) {
                appendConsole(System.lineSeparator());
            }
            refreshMemoryView();
            bottomTabs.getSelectionModel().select(0);
            setStatus("Ready");
        } else {
            showError(new MiniJajaException(result.text()));
        }
    }

    private void finishExecutionFailure(Throwable failure, long runId) {
        finishStreamingExecution(runId);
        executionTask = null;
        executionThread = null;
        stopExecutionButton.setDisable(true);
        showError(new MiniJajaException("Execution failed: "
                + (failure == null ? "unknown error" : failure.getMessage())));
        setStatus("Ready");
    }

    private void finishStoppedExecution(long runId) {
        finishStreamingExecution(runId);
        executionTask = null;
        executionThread = null;
        stopExecutionButton.setDisable(true);
        appendConsole("[stop] Execution terminated by user" + System.lineSeparator());
        setStatus("Ready");
    }

    private void showJajaCode() {
        EditorDocument document = currentDocument().orElse(null);
        if (document == null) return;
        MiniJajaDocumentWorkflow.ActionResult result = projectWorkflow.showJajaCodeProject(currentProjectSources());
        if (result.successful()) {
            appendConsole(result.text() + System.lineSeparator());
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
            appendConsole("[expression]" + System.lineSeparator()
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

    private static TextArea comparisonArea(String id) {
        TextArea area = outputArea();
        area.setWrapText(true);
        area.setId(id);
        return area;
    }

    private void showError(MiniJajaException ex) {
        plainProblemText = ex.getMessage();
        renderProblemPanel();
        bottomTabs.getSelectionModel().select(1);
        setStatus("Error");
    }

    private List<MiniJajaService.SourceUnit> currentProjectSources() {
        List<MiniJajaService.SourceUnit> sources = new ArrayList<>();
        EditorDocument active = currentDocument().orElse(null);
        if (active == null) return sources;
        addSourceIfPresent(sources, active);
        for (EditorDocument document : documents) {
            if (document != active) addSourceIfPresent(sources, document);
        }
        if (sources.isEmpty()) sources.add(new MiniJajaService.SourceUnit(active.name, active.editor.getText()));
        return List.copyOf(sources);
    }

    private static void addSourceIfPresent(List<MiniJajaService.SourceUnit> sources, EditorDocument document) {
        String source = document.editor.getText();
        if (!source.isBlank()) sources.add(new MiniJajaService.SourceUnit(document.name, source));
    }

    private EditorDocument documentForDiagnostic(String sourceName, EditorDocument fallback) {
        if (sourceName != null) {
            for (EditorDocument document : documents) {
                if (document.name.equals(sourceName)
                        || (document.file != null && document.file.toString().equals(sourceName))) return document;
            }
        }
        return fallback;
    }

    private void renderProblemPanel() {
        problemLinks.getChildren().clear();
        List<String> messages = new ArrayList<>();
        if (plainProblemText != null && !plainProblemText.isBlank()) messages.add(plainProblemText);
        for (EditorDocument document : documents) {
            MiniJajaException diagnostic = document.diagnostic;
            if (diagnostic == null) continue;
            if (diagnostic.line() > 0) {
                String summary = conciseDiagnostic(diagnostic.getMessage());
                String location = document.name + ":" + diagnostic.line() + ":" + diagnostic.column();
                Hyperlink link = new Hyperlink(location + ": " + summary);
                link.setTooltip(new Tooltip(diagnostic.getMessage()));
                link.setId("problem-link-" + problemLinks.getChildren().size());
                link.setOnAction(event -> {
                    editorTabs.getSelectionModel().select(document.tab);
                    document.editor.goToLine(diagnostic.line(), diagnostic.column());
                });
                problemLinks.getChildren().add(link);
            } else {
                messages.add(document.name + ": " + conciseDiagnostic(diagnostic.getMessage()));
            }
        }
        boolean hasLinks = !problemLinks.getChildren().isEmpty();
        if (hasLinks && messages.isEmpty()) messages.add("Hover over an error above for details.");
        problems.setText(String.join(System.lineSeparator(), messages));
        problemLinkScroll.setVisible(hasLinks);
        problemLinkScroll.setManaged(hasLinks);
    }

    private static String conciseDiagnostic(String message) {
        if (message == null || message.isBlank()) return "Compilation error";
        if (message.startsWith("Syntax error:")) return conciseSyntaxDiagnostic(message);
        String firstLine = message.lines().findFirst().orElse(message).trim();
        return firstLine.length() <= 100 ? firstLine : firstLine.substring(0, 97) + "...";
    }

    private static String conciseSyntaxDiagnostic(String message) {
        String firstLine = message.lines().findFirst().orElse("");
        int encounteredAt = firstLine.toLowerCase().indexOf("encountered");
        if (encounteredAt < 0) return "Syntax error";

        String tokenDescription = firstLine.substring(encounteredAt + "encountered".length()).trim();
        int locationAt = tokenDescription.toLowerCase().indexOf(" at line ");
        if (locationAt >= 0) tokenDescription = tokenDescription.substring(0, locationAt).trim();

        Matcher namedToken = Pattern.compile("\"[^\"]*\"\\s+\"([^\"]+)\"").matcher(tokenDescription);
        if (namedToken.find()) tokenDescription = namedToken.group(1).trim();
        else {
            Matcher sourceToken = Pattern.compile("\"([^\"]+)\"").matcher(tokenDescription);
            if (sourceToken.find()) tokenDescription = sourceToken.group(1).trim();
        }

        if (tokenDescription.isBlank() || tokenDescription.equals("<EOF>")) {
            tokenDescription = "end of input";
        }
        return "Syntax error: unexpected " + tokenDescription;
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
        private MiniJajaException diagnostic;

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
