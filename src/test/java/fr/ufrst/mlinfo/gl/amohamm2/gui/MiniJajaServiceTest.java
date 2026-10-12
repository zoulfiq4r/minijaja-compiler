package fr.ufrst.mlinfo.gl.amohamm2.gui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

public class MiniJajaServiceTest {
    @Test
    void loadShowsFileContent(@TempDir Path dir) throws Exception {
        Path f = dir.resolve("prog.mjj");
        Files.writeString(f, "5 + 2");
        assertEquals("5 + 2", new MiniJajaService().load(f));
    }

    @Test
    void compileThenExecuteShowsResult() throws Exception {
        MiniJajaService s = new MiniJajaService();
        s.compile("5 + 2");
        assertEquals("7", s.execute());
    }

    @Test
    void executeWithoutProgramGivesError() {
        assertThrows(MiniJajaException.class, () -> new MiniJajaService().execute());
    }

    @Test
    void invalidSyntaxGivesError() {
        assertThrows(MiniJajaException.class, () -> new MiniJajaService().compile("5 +"));
    }

    @Test
    void typeMismatchGivesClearError() {
        MiniJajaException ex = assertThrows(MiniJajaException.class, () -> new MiniJajaService().compile("int x = true;"));
        assertTrue(ex.getMessage().contains("Type mismatch for variable 'x'"));
    }

    @Test
    void undeclaredVariableAccessGivesClearError() {
        MiniJajaException ex = assertThrows(MiniJajaException.class, () -> new MiniJajaService().compile("y + 10"));
        assertTrue(ex.getMessage().contains("Variable 'y' is not declared"));
    }

    @Test
    void printStatementOutputsResult() throws Exception {
        MiniJajaService s = new MiniJajaService();
        s.compile("print(true || false);");
        assertEquals("true", s.execute());
    }

    @Test
    void programWithVariablesAndPrintOutputsResult() throws Exception {
        MiniJajaService s = new MiniJajaService();
        s.compile("int a = 10;\nint b = 20;\nprint(a + b);");
        assertEquals("30", s.execute());

    void unknownInstructionIsReported() {
        MiniJajaException e = assertThrows(MiniJajaException.class,
                () -> new MiniJajaService().compile("ABC;"));
        assertEquals(MiniJajaException.Kind.UNKNOWN_INSTRUCTION, e.getKind());
        assertEquals(1, e.getLine());
        assertEquals(1, e.getColumn());
    }

    @Test
    void malformedInstructionIsReportedAndNotExecuted() {
        MiniJajaService s = new MiniJajaService();
        MiniJajaException e = assertThrows(MiniJajaException.class, () -> s.compile("5 +"));
        assertEquals(MiniJajaException.Kind.MALFORMED_INSTRUCTION, e.getKind());
        assertThrows(MiniJajaException.class, s::execute);
    }

    @Test
    void validProgramReportsNoError() {
        assertDoesNotThrow(() -> new MiniJajaService().compile("5 + 2"));
    }
}
