package fr.ufrst.mlinfo.gl.amohamm2.gui;

import javafx.scene.control.TabPane;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.TextArea;
import javafx.scene.input.KeyCode;
import javafx.stage.Stage;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(ApplicationExtension.class)
class MiniJajaAppTestFX {

    @TempDir
    Path files;
    private MiniJajaApp app;

    @Start
    void start(Stage stage) {
        app = new MiniJajaApp(
                (chooser, owner) -> files.resolve("original.mjj").toFile(),
                (chooser, owner) -> files.resolve("copy.mjj").toFile()
        );
        app.start(stage);
    }

    @Test
    @Tag("smoke")
    void toolbarCompilesRunsAndShowsGeneratedCode(FxRobot robot) throws Exception {
        replaceEditor(robot, "class HelloWorld { main { writeln(\"Hello World!\"); } }");
        robot.clickOn("Compile");
        robot.clickOn("Build Log");
        assertTrue(output(robot, "build-log-output").contains("Compilation successful."));
        robot.clickOn("Console");
        assertTrue(output(robot, "console-output").contains("[compile]"));

        runAndWait(robot);
        assertTrue(output(robot, "console-output").lines().anyMatch("Hello World!"::equals));

        robot.clickOn("Show JajaCode");
        assertTrue(output(robot, "console-output").contains("Generated JajaCode:"));
    }

    @Test
    void newButtonCreatesCompilableHelloWorldTemplate(FxRobot robot) throws Exception {
        assertTrue(selectedEditor(robot).getText().contains("class Untitled1"));
        assertTrue(selectedEditor(robot).getText().contains("writeln(\"Hello World!\")"));
        robot.clickOn("New");

        String source = selectedEditor(robot).getText();
        assertTrue(source.contains("class Untitled2"));
        assertTrue(source.contains("writeln(\"Hello World!\")"));
        robot.clickOn("Compile");
        runAndWait(robot);

        assertTrue(output(robot, "console-output").lines().anyMatch("Hello World!"::equals));
    }

    @Test
    void clearsConsoleAndCanRunAgain(FxRobot robot) throws Exception {
        replaceEditor(robot, "class HelloWorld { main { writeln(\"Hello World!\"); } }");
        robot.clickOn("Compile");
        runAndWait(robot);
        assertTrue(output(robot, "console-output").lines().anyMatch("Hello World!"::equals));

        robot.clickOn("Clear Console");
        assertTrue(output(robot, "console-output").isEmpty());
        assertTrue(output(robot, "build-log-output").contains("Compilation successful."));

        runAndWait(robot);
        assertTrue(output(robot, "console-output").lines().anyMatch("Hello World!"::equals));
    }

    @Test
    void runAndFailedCompilationReportProblems(FxRobot robot) throws Exception {
        replaceEditor(robot, "class UiError { main { write(1 +); } }");

        runAndWait(robot);
        assertTrue(output(robot, "problems-output").contains("Compile this document"));

        robot.clickOn("Compile");
        assertTrue(robot.lookup("#problem-link-0").queryAs(Hyperlink.class)
                .getText().contains(": Syntax error"));
        robot.clickOn("Build Log");
        assertTrue(output(robot, "build-log-output").contains("Compilation failed."));
    }

    @Test
    void evaluateExpressionAndRejectFullPrograms(FxRobot robot) {
        replaceEditor(robot, "2 + 3 * 4");
        robot.clickOn("Evaluate Expression");
        assertTrue(output(robot, "console-output").contains("Result: 14"));

        replaceEditor(robot, "class UiProgram { main { write(14); } }");
        robot.clickOn("Evaluate Expression");
        assertTrue(output(robot, "problems-output").contains("not a full MiniJaja program"));
    }

    @Test
    void viewMenuTogglesTheBottomPanel(FxRobot robot) {
        assertTrue(robot.lookup("#bottom-panel").query().isVisible());

        robot.clickOn("View");
        robot.clickOn("Show bottom panel");
        assertFalse(robot.lookup("#bottom-panel").query().isVisible());

        robot.clickOn("View");
        robot.clickOn("Show bottom panel");
        assertTrue(robot.lookup("#bottom-panel").query().isVisible());
    }

    @Test
    void compareShowsBothStacksAndHeapsBeforeCleanup(FxRobot robot) throws Exception {
        robot.interact(() -> selectedEditor(robot).setText("""
                class Compare {
                    int values[3] = [1,2,3];
                    int total = 0;
                    main {
                        int i = 0;
                        while (3 > i) { total += values[i]; i++; };
                        write(total);
                    }
                }
                """));
        robot.push(KeyCode.CONTROL, KeyCode.SHIFT, KeyCode.F5);
        waitForComparison(robot, "Comparison: ALL MATCH");
        assertTrue(robot.lookup("#comparison-document").queryAs(Label.class).getText().contains("before cleanup"));
        for (String mode : new String[]{"jajacode", "minijaja"}) {
            String prefix = "compare-" + mode + "-";
            assertEquals("6", output(robot, prefix + "output"));
            assertTrue(output(robot, prefix + "stack").contains("i : int = 3"));
            assertTrue(output(robot, prefix + "stack").contains("total : int = 6"));
            assertTrue(output(robot, prefix + "heap").contains("[1, 2, 3]"));
        }
    }

    @Test
    void compareKeepsOutputPrintedBeforeARuntimeError(FxRobot robot) throws Exception {
        robot.interact(() -> selectedEditor(robot).setText("class C { main { write(7); write(1/0); } }"));
        robot.push(KeyCode.CONTROL, KeyCode.SHIFT, KeyCode.F5);
        waitForComparison(robot, "Comparison: EXECUTION ERROR");
        String actual = output(robot, "compare-jajacode-output");
        assertEquals(output(robot, "compare-minijaja-output"), actual);
        assertEquals("7", actual.lines().findFirst().orElseThrow());
        assertTrue(actual.contains("Division by zero"));
    }

    @Test
    void debuggerStepsAndPausesAtInstructionBreakpoint(FxRobot robot) throws Exception {
        replaceEditor(robot, "class UiDebug { main { int answer = 6 * 7; write(answer); } }");
        robot.clickOn("Compile");
        robot.clickOn("#breakpoint-instruction").write("6");
        robot.clickOn("Toggle Breakpoint");
        robot.clickOn("Debug");

        robot.clickOn("Step");
        assertTrue(output(robot, "memory-output").contains("#2 push(6)"));
        robot.clickOn("Step");
        assertTrue(output(robot, "memory-output").contains("#3 push(7)"));

        robot.clickOn("Continue");
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS,
                () -> output(robot, "memory-output").contains("Paused at breakpoint 6"));
        assertTrue(output(robot, "memory-output").contains("#6 load(answer"));
        assertTrue(output(robot, "memory-output").contains("Paused at breakpoint 6"));

        robot.clickOn("Continue");
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS,
                () -> output(robot, "memory-output").contains("program complete"));
        assertTrue(output(robot, "console-output").lines().anyMatch("42"::equals));
        assertTrue(output(robot, "memory-output").contains("program complete"));

        robot.clickOn("Stop Debug");
        robot.clickOn("Step");
        assertTrue(output(robot, "problems-output").contains("Start a debug session"));
    }

    @Test
    void removesBreakpointsWhilePausedWithoutRestarting(FxRobot robot) throws Exception {
        replaceEditor(robot, "class Stops { main { writeln(42); } }");
        robot.clickOn("Compile");
        MenuButton menu = robot.lookup("#breakpoint-list").queryAs(MenuButton.class);
        assertTrue(menu.isDisabled());
        robot.clickOn("#breakpoint-instruction").write("3").type(KeyCode.ENTER);
        robot.write("1").type(KeyCode.ENTER);
        robot.write("2").type(KeyCode.ENTER);
        assertEquals("Breakpoints: [1, 2, 3]", menu.getText());

        robot.clickOn("Debug").clickOn("Continue");
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS,
                () -> output(robot, "memory-output").contains("Paused at breakpoint 1."));
        robot.clickOn(menu).clickOn("Remove #1");
        assertEquals("Breakpoints: [2, 3]", menu.getText());
        robot.clickOn("Continue");
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS,
                () -> output(robot, "memory-output").contains("Paused at breakpoint 2."));

        robot.clickOn(menu).clickOn("Clear All Breakpoints");
        assertTrue(menu.isDisabled());
        assertEquals("Breakpoints: none", menu.getText());
        robot.clickOn("Continue");
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS,
                () -> output(robot, "memory-output").contains("program complete"));
        assertEquals(1, output(robot, "console-output").lines().filter("42"::equals).count());
    }

    @Test
    void opensSavesAndSavesAs(FxRobot robot) throws Exception {
        String original = "class Original { main { write(1); } }";
        String edited = "class Edited { main { write(2); } }";
        String copied = "class Copy { main { write(3); } }";
        Path sourceFile = Files.writeString(files.resolve("original.mjj"), original);

        robot.clickOn("Open");
        assertEquals("original.mjj", editorTabs(robot).getSelectionModel().getSelectedItem().getText());
        assertEquals(original, selectedEditor(robot).getText());

        replaceEditor(robot, edited);
        assertEquals("● original.mjj", editorTabs(robot).getSelectionModel().getSelectedItem().getText());
        robot.clickOn("Save");
        assertEquals(edited, Files.readString(sourceFile));
        assertEquals("original.mjj", editorTabs(robot).getSelectionModel().getSelectedItem().getText());

        replaceEditor(robot, copied);
        robot.clickOn("File").clickOn("Save As");
        assertEquals(copied, Files.readString(files.resolve("copy.mjj")));
        assertEquals(edited, Files.readString(sourceFile));
        assertEquals("copy.mjj", editorTabs(robot).getSelectionModel().getSelectedItem().getText());
    }

    @Test
    void decliningAndConfirmingClosePreserveTheSavedFile(FxRobot robot) throws Exception {
        String saved = "class Saved { main { write(1); } }";
        String edited = "class Edited { main { write(2); } }";
        Path sourceFile = Files.writeString(files.resolve("original.mjj"), saved);
        robot.clickOn("Open");
        replaceEditor(robot, edited);

        robot.clickOn("File").clickOn("Close Tab");
        robot.clickOn("No");
        assertEquals(2, editorTabs(robot).getTabs().size());
        assertEquals(edited, selectedEditor(robot).getText());

        robot.clickOn("File").clickOn("Close Tab");
        robot.clickOn("Yes");
        assertEquals(1, editorTabs(robot).getTabs().size());
        assertEquals("Untitled-1.mjj", editorTabs(robot).getSelectionModel().getSelectedItem().getText());
        assertEquals(saved, Files.readString(sourceFile));
    }

    @Test
    void editingRequiresRecompilationBeforeTheToolbarCanRun(FxRobot robot) throws Exception {
        replaceEditor(robot, "class HelloWorld { main { writeln(\"Hello World!\"); } }");
        robot.clickOn("Compile");
        replaceEditor(robot, "class Edited { main { int answer = 84; write(answer); } }");
        runAndWait(robot);
        assertTrue(output(robot, "problems-output").contains("Compile this document"));
        assertFalse(output(robot, "console-output").contains("Hello World!"));

        robot.clickOn("Compile");
        runAndWait(robot);
        assertTrue(output(robot, "console-output").lines().anyMatch("84"::equals));
        assertTrue(output(robot, "problems-output").isEmpty());
    }

    @Test
    void switchingTabsRunsTheSelectedCompiledProgram(FxRobot robot) throws Exception {
        replaceEditor(robot, "class First { main { write(1); } }");
        robot.clickOn("Compile");
        robot.clickOn("New");
        assertTrue(selectedEditor(robot).getText().contains("writeln(\"Hello World!\")"));
        replaceEditor(robot, "class Second { main { int answer = 84; write(answer); } }");
        robot.clickOn("Compile");
        robot.clickOn("Clear Console");
        runAndWait(robot);
        assertTrue(output(robot, "console-output").lines().anyMatch("84"::equals));

        selectEditorTab(robot, 0);
        robot.clickOn("Clear Console");
        runAndWait(robot);
        assertTrue(output(robot, "console-output").lines().anyMatch("84"::equals));
        assertFalse(output(robot, "console-output").lines().anyMatch("1"::equals));
    }

    @Test
    void problemLinkSelectsDocumentAndNavigatesToDiagnosticLine(FxRobot robot) {
        replaceEditor(robot, "class Broken {\n main {\n  write(missing);\n }\n}");
        robot.clickOn("Compile");

        assertTrue(robot.lookup("#problem-link-0").queryAs(Hyperlink.class)
                .getText().contains("Untitled-1.mjj:3:"));
        robot.clickOn("#problem-link-0");
        assertTrue(robot.lookup("#cursor-status").queryAs(Label.class).getText().startsWith("Ln 3"));
        assertTrue(selectedEditor(robot).hasErrorHighlightAt(3));
        replaceEditor(robot, "class Fixed { main { write(1); } }");
        assertFalse(selectedEditor(robot).hasErrorHighlightAt(3));
    }

    @Test
    void parserProblemLinkIsConciseAndKeepsDetailsInTooltip(FxRobot robot) {
        replaceEditor(robot, "class Broken { main { write(1 +); } }");
        robot.clickOn("Compile");

        Hyperlink link = robot.lookup("#problem-link-0").queryAs(Hyperlink.class);
        assertTrue(link.getText().contains(": Syntax error: unexpected +"), link.getText());
        assertFalse(output(robot, "problems-output").contains("Was expecting one of:"));
        assertTrue(output(robot, "problems-output").contains("Hover over an error above for details."));
        assertTrue(link.getTooltip().getText().contains("Encountered"));
    }

    @Test
    void compilingEitherTabUsesThatClassField(FxRobot robot) throws Exception {
        replaceEditor(robot, "class Untitled1 { int i = 1; main { writeln(i); } }");
        robot.clickOn("New");
        replaceEditor(robot, "class Untitled2 { int i = 2; main { writeln(i); } }");
        for (int index : new int[]{0, 1}) {
            selectEditorTab(robot, index);
            robot.clickOn("Clear Console").clickOn("Compile").clickOn("Run Compiled Program");
            String expected = Integer.toString(index + 1);
            WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS,
                    () -> output(robot, "console-output").lines().anyMatch(expected::equals));
            assertFalse(output(robot, "problems-output").contains("declared more than once"));
        }
    }

    @Test
    void compileCombinesOpenTabsAndRunsCrossClassCalls(FxRobot robot) throws Exception {
        replaceEditor(robot, "class Entry { main { write(doubleValue(5)); } }");
        robot.clickOn("New");
        replaceEditor(robot, "class Helpers { int doubleValue(int value) { return value * 2; }; main { } }");
        selectEditorTab(robot, 0);
        robot.clickOn("Compile");
        runAndWait(robot);

        assertTrue(output(robot, "console-output").lines().anyMatch("10"::equals));
        robot.clickOn("Show JajaCode");
        assertTrue(output(robot, "console-output").contains("class Entry"));
        assertTrue(output(robot, "console-output").contains("class Helpers"));
    }

    @Test
    void stopCancelsComparisonAndAllowsAnotherComparison(FxRobot robot) throws Exception {
        robot.interact(() -> selectedEditor(robot).setText("class Loop { main { while (true) { }; } }"));
        robot.push(KeyCode.CONTROL, KeyCode.SHIFT, KeyCode.F5);
        waitForComparison(robot, "Comparison is running...");
        robot.clickOn("#stop-execution");
        waitForComparison(robot, "Comparison stopped");
        assertTrue(robot.lookup("#stop-execution").queryAs(Button.class).isDisabled());

        robot.interact(() -> selectedEditor(robot).setText("class Done { main { write(42); } }"));
        robot.push(KeyCode.CONTROL, KeyCode.SHIFT, KeyCode.F5);
        waitForComparison(robot, "Comparison: ALL MATCH");
        assertEquals("42", output(robot, "compare-jajacode-output"));
    }

    @Test
    void stopTerminatesInfiniteProgramAndReturnsToReady(FxRobot robot) throws Exception {
        replaceEditor(robot, "class Infinite { main { while (true) { writeln(1); }; } }");
        robot.clickOn("Compile");
        assertTrue(robot.lookup("#stop-execution").queryAs(Button.class).isDisable());
        robot.clickOn("Run Compiled Program");
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS,
                () -> !robot.lookup("#stop-execution").queryAs(Button.class).isDisable());
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS,
                () -> output(robot, "console-output").lines().filter("1"::equals).limit(3).count() >= 3);
        robot.clickOn("#stop-execution");
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS,
                () -> output(robot, "console-output").contains("[stop] Execution terminated by user"));
        assertTrue(output(robot, "console-output").lines().filter("1"::equals).limit(3).count() >= 3);
        assertEquals("Ready", robot.lookup("#status-label").queryAs(Label.class).getText());
        assertTrue(robot.lookup("#stop-execution").queryAs(Button.class).isDisable());
    }

    @Test
    void consoleTruncatesOldOutputAtTenThousandLines(FxRobot robot) {
        robot.interact(() -> app.appendConsole("oldest\n" + "line\n".repeat(10_000)));
        String text = output(robot, "console-output");

        assertEquals(10_000, text.lines().count());
        assertFalse(text.startsWith("oldest\n"));
        assertTrue(robot.lookup("#console-auto-scroll").query().isVisible());
    }

    @Test
    void consoleAutoScrollCanBeDisabledAndEnabled(FxRobot robot) throws Exception {
        TextArea console = robot.lookup("#console-output").queryAs(TextArea.class);
        CheckBox autoScroll = robot.lookup("#console-auto-scroll").queryAs(CheckBox.class);
        robot.interact(() -> app.appendConsole("line\n".repeat(200)));
        WaitForAsyncUtils.waitForFxEvents();
        robot.interact(() -> {
            console.setScrollTop(0);
            autoScroll.setSelected(false);
        });
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(0.0, console.getScrollTop(), 1.0);

        robot.interact(() -> app.appendConsole("new output\n"));
        WaitForAsyncUtils.waitForFxEvents();
        WaitForAsyncUtils.waitFor(1, TimeUnit.SECONDS, () -> console.getScrollTop() <= 1.0);
        assertEquals(0.0, console.getScrollTop(), 1.0);

        robot.interact(() -> {
            autoScroll.setSelected(true);
            app.appendConsole("follow latest output\n");
        });
        WaitForAsyncUtils.waitForFxEvents();
        assertTrue(console.getScrollTop() > 0);
    }

    private static void runAndWait(FxRobot robot) throws Exception {
        robot.clickOn("Run Compiled Program");
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> WaitForAsyncUtils.waitForAsyncFx(
                5000, () -> robot.lookup("#stop-execution").queryAs(Button.class).isDisabled()));
    }

    private static void waitForComparison(FxRobot robot, String headline) throws Exception {
        // The headline is set before the output panels. Read it on the FX thread
        // so the test cannot observe a partially rendered comparison.
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> WaitForAsyncUtils.waitForAsyncFx(
                5000, () -> headline.equals(robot.lookup("#comparison-headline").queryAs(Label.class).getText())));
    }

    private static TabPane editorTabs(FxRobot robot) {
        return robot.lookup("#editor-tabs").queryAs(TabPane.class);
    }

    private static void selectEditorTab(FxRobot robot, int index) {
        robot.interact(() -> editorTabs(robot).getSelectionModel().select(index));
    }

    private static LineNumberedTextArea selectedEditor(FxRobot robot) {
        return (LineNumberedTextArea) editorTabs(robot).getSelectionModel().getSelectedItem().getContent();
    }

    private static String output(FxRobot robot, String id) {
        return WaitForAsyncUtils.waitForAsyncFx(5000,
                () -> robot.lookup("#" + id).queryAs(TextArea.class).getText());
    }

    private static void replaceEditor(FxRobot robot, String source) {
        robot.clickOn(".code-editor").press(KeyCode.CONTROL).type(KeyCode.A)
                .release(KeyCode.CONTROL).write(source);
    }
}
