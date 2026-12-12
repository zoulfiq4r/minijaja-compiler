package fr.ufrst.mlinfo.gl.amohamm2.gui;

import javafx.scene.control.TextArea;
import javafx.scene.input.KeyCode;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(ApplicationExtension.class)
class MiniJajaAppTestFX {

    @Start
    void start(Stage stage) {
        new MiniJajaApp().start(stage);
    }

    @Test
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
    void debuggerStepsAndPausesAtInstructionBreakpoint(FxRobot robot) {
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
        robot.sleep(500);
        assertTrue(output(robot, "memory-output").contains("#8 load(answer"));
        assertTrue(output(robot, "memory-output").contains("Paused at breakpoint 8"));

        robot.clickOn("Continue");
        robot.sleep(500);
        assertTrue(output(robot, "console-output").contains("42"));
        assertTrue(output(robot, "memory-output").contains("program complete"));
    }

    private static String output(FxRobot robot, String id) {
        return robot.lookup("#" + id).queryAs(TextArea.class).getText();
    }

    private static void replaceEditor(FxRobot robot, String source) {
        robot.clickOn(".code-editor").press(KeyCode.CONTROL).type(KeyCode.A)
                .release(KeyCode.CONTROL).write(source);
    }
}
