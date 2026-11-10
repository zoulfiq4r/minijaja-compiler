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
        return (String) root.evaluate();
    }

    // =========================
    // Typed variable declarations
    // =========================

    @Test
    void testIntDeclarationWithInit() throws Exception {
        String program = "int x = 5; write(x);";
        assertEquals("5", evaluateProgram(program).trim());
    }

    @Test
    void testBooleanDeclarationWithInit() throws Exception {
        String program = "boolean flag = true; write(flag);";
        assertEquals("true", evaluateProgram(program).trim());
    }

    @Test
    void testIntDeclarationUninitialized() throws Exception {
        String program = "int x; x = 10; write(x);";
        assertEquals("10", evaluateProgram(program).trim());
    }

    @Test
    void testBooleanDeclarationUninitialized() throws Exception {
        String program = "boolean flag; flag = false; write(flag);";
        assertEquals("false", evaluateProgram(program).trim());
    }

    // =========================
    // Type checking on initialization
    // =========================

    @Test
    void testIntInitWithBooleanError() {
        String program = "int x = true;";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().contains("Type error"));
        assertTrue(exception.getMessage().contains("int"));
    }

    @Test
    void testBooleanInitWithIntError() {
        String program = "boolean flag = 5;";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().contains("Type error"));
        assertTrue(exception.getMessage().contains("boolean"));
    }

    // =========================
    // Type checking on assignment
    // =========================

    @Test
    void testAssignBooleanToIntError() throws Exception {
        String program = "int x; x = true;";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().contains("Type error"));
    }

    @Test
    void testAssignIntToBooleanError() throws Exception {
        String program = "boolean flag; flag = 5;";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().contains("Type error"));
    }

    // =========================
    // Typed constant declarations
    // =========================

    @Test
    void testConstIntWithInit() throws Exception {
        String program = "const int MAX = 100; write(MAX);";
        assertEquals("100", evaluateProgram(program).trim());
    }

    @Test
    void testConstBooleanWithInit() throws Exception {
        String program = "const boolean ON = false; write(ON);";
        assertEquals("false", evaluateProgram(program).trim());
    }

    @Test
    void testConstIntUninitialized() throws Exception {
        String program = "const int MAX; MAX = 50; write(MAX);";
        assertEquals("50", evaluateProgram(program).trim());
    }

    @Test
    void testConstBooleanUninitialized() throws Exception {
        String program = "const boolean FLAG; FLAG = true; write(FLAG);";
        assertEquals("true", evaluateProgram(program).trim());
    }

    // =========================
    // Const type checking
    // =========================

    @Test
    void testConstIntInitWithBooleanError() {
        String program = "const int MAX = true;";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().contains("Type error"));
    }

    @Test
    void testConstBooleanInitWithIntError() {
        String program = "const boolean ON = 5;";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().contains("Type error"));
    }
}