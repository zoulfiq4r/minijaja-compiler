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
    void executesAssignmentsCallsConditionalsLoopsAndOutput() throws Exception {
        MiniJajaService service = new MiniJajaService();
        service.compile("""
                int sum(int limit) {
                    int index = 0;
                    int total = 0;
                    while (limit > index) {
                        total = total + index;
                        index = index + 1;
                    }
                    return total;
                }

                boolean isTen(int value) {
                    return value == 10;
                }

                void announce(int value) {
                    write(value);
                }

                void main() {
                    int result = sum(5);
                    if (isTen(result)) {
                        announce(result);
                    } else {
                        writeln(false);
                    }
                    if (result > 10) {
                        writeln(false);
                    } else {
                        writeln(true);
                    }
                }
                """);

        assertEquals("10true" + System.lineSeparator(), service.execute());
    }

    @Test
    void rejectsReturningWrongType() throws Exception {
        MiniJajaService service = new MiniJajaService();
        service.compile("""
                boolean value() {
                    return 1;
                }
                void main() {
                    write(value());
                }
                """);

        MiniJajaException exception = assertThrows(
                MiniJajaException.class,
                service::execute
        );
        assertTrue(exception.getMessage().contains("return value of value requires boolean"));
    }

    @Test
    void executeWithoutProgramGivesError() {
        assertThrows(MiniJajaException.class, () -> new MiniJajaService().execute());
    }

    @Test
    void invalidSyntaxGivesError() {
        assertThrows(MiniJajaException.class, () -> new MiniJajaService().compile("5 +"));
    }
}
