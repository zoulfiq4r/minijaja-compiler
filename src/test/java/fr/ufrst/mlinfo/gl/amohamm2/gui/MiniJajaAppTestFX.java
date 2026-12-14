package fr.ufrst.mlinfo.gl.amohamm2.gui;

import javafx.scene.control.TabPane;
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

    @Start
    void start(Stage stage) {
        new MiniJajaApp(
                (chooser, owner) -> files.resolve("original.mjj").toFile(),
                (chooser, owner) -> files.resolve("copy.mjj").toFile()
        ).start(stage);
    }

    @Test
    @Tag("smoke")
    void toolbarCompilesRunsAndShowsGeneratedCode(FxRobot robot) {
        robot.clickOn("Compile");
        robot.clickOn("Build Log");
        assertTrue(output(robot, "build-log-output").contains("Compilation successful."));
        robot.clickOn("Console");
        assertTrue(output(robot, "console-output").contains("[compile]"));

        robot.clickOn("Run Compiled Program");
        assertTrue(output(robot, "console-output").lines().anyMatch("Hello World!"::equals));

        robot.clickOn("Show JajaCode");
        assertTrue(output(robot, "console-output").contains("Generated JajaCode:"));
    }

    @Test
    void clearsConsoleAndCanRunAgain(FxRobot robot) {
        robot.clickOn("Compile");
        robot.clickOn("Run Compiled Program");
        assertTrue(output(robot, "console-output").lines().anyMatch("Hello World!"::equals));

        robot.clickOn("Clear Console");
        assertTrue(output(robot, "console-output").isEmpty());
        assertTrue(output(robot, "build-log-output").contains("Compilation successful."));

        robot.clickOn("Run Compiled Program");
        assertTrue(output(robot, "console-output").lines().anyMatch("Hello World!"::equals));
    }

    @Test
    void runAndFailedCompilationReportProblems(FxRobot robot) {
        replaceEditor(robot, "class UiError { main { write(1 +); } }");

        robot.clickOn("Run Compiled Program");
        assertTrue(output(robot, "problems-output").contains("Compile this document"));

        robot.clickOn("Compile");
        assertTrue(output(robot, "problems-output").contains("Syntax error:"));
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
    void debuggerStepsAndPausesAtInstructionBreakpoint(FxRobot robot) throws Exception {
        replaceEditor(robot, "class UiDebug { main { int answer = 6 * 7; write(answer); } }");
        robot.clickOn("Compile");
        robot.clickOn("#breakpoint-instruction").write("8");
        robot.clickOn("Toggle Breakpoint");
        robot.clickOn("Debug");

        robot.clickOn("Step");
        assertTrue(output(robot, "memory-output").contains("#2 main"));
        robot.clickOn("Step");
        assertTrue(output(robot, "memory-output").contains("#3 new(answer"));

        robot.clickOn("Continue");
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS,
                () -> output(robot, "memory-output").contains("Paused at breakpoint 8"));
        assertTrue(output(robot, "memory-output").contains("#8 load(answer"));
        assertTrue(output(robot, "memory-output").contains("Paused at breakpoint 8"));

        robot.clickOn("Continue");
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS,
                () -> output(robot, "memory-output").contains("program complete"));
        assertTrue(output(robot, "console-output").lines().anyMatch("42"::equals));
        assertTrue(output(robot, "memory-output").contains("program complete"));

        robot.clickOn("Stop");
        robot.clickOn("Step");
        assertTrue(output(robot, "problems-output").contains("Start a debug session"));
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
    void editingRequiresRecompilationBeforeTheToolbarCanRun(FxRobot robot) {
        robot.clickOn("Compile");
        replaceEditor(robot, "class Edited { main { int answer = 84; write(answer); } }");
        robot.clickOn("Run Compiled Program");
        assertTrue(output(robot, "problems-output").contains("Compile this document"));
        assertFalse(output(robot, "console-output").contains("Hello World!"));

        robot.clickOn("Compile");
        robot.clickOn("Run Compiled Program");
        assertTrue(output(robot, "console-output").lines().anyMatch("84"::equals));
        assertTrue(output(robot, "problems-output").isEmpty());
    }

    @Test
    void switchingTabsRunsTheSelectedCompiledProgram(FxRobot robot) {
        robot.clickOn("Compile");
        robot.clickOn("New");
        assertEquals("", selectedEditor(robot).getText());
        replaceEditor(robot, "class Second { main { int answer = 84; write(answer); } }");
        robot.clickOn("Compile");
        robot.clickOn("Clear Console");
        robot.clickOn("Run Compiled Program");
        assertTrue(output(robot, "console-output").lines().anyMatch("84"::equals));

        robot.clickOn("Untitled-1.mjj");
        robot.clickOn("Clear Console");
        robot.clickOn("Run Compiled Program");
        assertTrue(output(robot, "console-output").lines().anyMatch("Hello World!"::equals));
        assertFalse(output(robot, "console-output").lines().anyMatch("84"::equals));
    }

    private static TabPane editorTabs(FxRobot robot) {
        return robot.lookup("#editor-tabs").queryAs(TabPane.class);
    }

    private static LineNumberedTextArea selectedEditor(FxRobot robot) {
        return (LineNumberedTextArea) editorTabs(robot).getSelectionModel().getSelectedItem().getContent();
    }

    private static String output(FxRobot robot, String id) {
        return robot.lookup("#" + id).queryAs(TextArea.class).getText();
    }

    private static void replaceEditor(FxRobot robot, String source) {
        robot.clickOn(".code-editor").press(KeyCode.CONTROL).type(KeyCode.A)
                .release(KeyCode.CONTROL).write(source);
    }
}
