package fr.ufrst.mlinfo.gl.amohamm2;

import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import fr.ufrst.mlinfo.gl.amohamm2.parser.SimpleNode;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

public class TypedDeclTest {

    private SimpleNode parseProgram(String program) throws Exception {
        ByteArrayInputStream in = new ByteArrayInputStream(
            program.getBytes(StandardCharsets.UTF_8)
        );
        MiniJajaParser parser = new MiniJajaParser(in);
        return parser.parseProgram();
    }

    private String evaluateProgram(String program) throws Exception {
        SimpleNode root = parseProgram(program);
        return String.valueOf(root.evaluate());
    }

    private String wrapMain(String body) {
        return "class TypedDeclSuite {\n"
             + "  main {\n"
             + "    " + body + "\n"
             + "  }\n"
             + "}";
    }

    // =========================
    // Typed variable declarations
    // =========================

    @Test
    void testIntDeclarationWithInit() throws Exception {
        String program = wrapMain("int x = 5; write(x);");
        assertEquals("5", evaluateProgram(program).trim());
    }

    @Test
    void testBooleanDeclarationWithInit() throws Exception {
        String program = wrapMain("boolean flag = true; write(flag);");
        assertEquals("true", evaluateProgram(program).trim());
    }

    @Test
    void testIntDeclarationUninitialized() throws Exception {
        String program = wrapMain("int x; x = 10; write(x);");
        assertEquals("10", evaluateProgram(program).trim());
    }

    @Test
    void testBooleanDeclarationUninitialized() throws Exception {
        String program = wrapMain("boolean flag; flag = false; write(flag);");
        assertEquals("false", evaluateProgram(program).trim());
    }

    // =========================
    // Type checking on initialization
    // =========================

    @Test
    void testIntInitWithBooleanError() {
        String program = wrapMain("int x = true;");
        assertThrows(Exception.class, () -> evaluateProgram(program));
    }

    @Test
    void testBooleanInitWithIntError() {
        String program = wrapMain("boolean flag = 5;");
        assertThrows(Exception.class, () -> evaluateProgram(program));
    }

    // =========================
    // Type checking on assignment
    // =========================

    @Test
    void testAssignBooleanToIntError() {
        String program = wrapMain("int x; x = true;");
        assertThrows(Exception.class, () -> evaluateProgram(program));
    }

    @Test
    void testAssignIntToBooleanError() {
        String program = wrapMain("boolean flag; flag = 5;");
        assertThrows(Exception.class, () -> evaluateProgram(program));
    }

    // =========================
    // Typed constant declarations (final)
    // =========================

    @Test
    void testFinalIntWithInit() throws Exception {
        String program = wrapMain("final int MAX = 100; write(MAX);");
        assertEquals("100", evaluateProgram(program).trim());
    }

    @Test
    void testFinalBooleanWithInit() throws Exception {
        String program = wrapMain("final boolean ON = false; write(ON);");
        assertEquals("false", evaluateProgram(program).trim());
    }

    @Test
    void testFinalIntUninitializedAssignedOnce() throws Exception {
        String program = wrapMain("final int MAX; MAX = 50; write(MAX);");
        assertEquals("50", evaluateProgram(program).trim());
    }

    @Test
    void testFinalBooleanUninitializedAssignedOnce() throws Exception {
        String program = wrapMain("final boolean FLAG; FLAG = true; write(FLAG);");
        assertEquals("true", evaluateProgram(program).trim());
    }

    // =========================
    // Final type & reassignment checks
    // =========================

    @Test
    void testFinalIntInitWithBooleanError() {
        String program = wrapMain("final int MAX = true;");
        assertThrows(Exception.class, () -> evaluateProgram(program));
    }

    @Test
    void testFinalBooleanInitWithIntError() {
        String program = wrapMain("final boolean ON = 5;");
        assertThrows(Exception.class, () -> evaluateProgram(program));
    }
}