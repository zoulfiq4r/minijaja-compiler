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
    // Typed variable declarations (French keywords)
    // =========================

    @Test
    void testEntierDeclarationWithInit() throws Exception {
        String program = "entier x = 5; ecrire(x);";
        assertEquals("5", evaluateProgram(program).trim());
    }

    @Test
    void testBooleenDeclarationWithInit() throws Exception {
        String program = "booleen flag = vrai; ecrire(flag);";
        assertEquals("true", evaluateProgram(program).trim());
    }

    @Test
    void testEntierDeclarationUninitialized() throws Exception {
        String program = "entier x; x = 10; ecrire(x);";
        assertEquals("10", evaluateProgram(program).trim());
    }

    @Test
    void testBooleenDeclarationUninitialized() throws Exception {
        String program = "booleen flag; flag = faux; ecrire(flag);";
        assertEquals("false", evaluateProgram(program).trim());
    }

    // =========================
    // Type checking on initialization
    // =========================

    @Test
    void testEntierInitWithBooleanError() {
        String program = "entier x = vrai;";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().contains("Type error"));
        assertTrue(exception.getMessage().contains("int"));
    }

    @Test
    void testBooleenInitWithIntError() {
        String program = "booleen flag = 5;";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().contains("Type error"));
        assertTrue(exception.getMessage().contains("boolean"));
    }

    // =========================
    // Type checking on assignment
    // =========================

    @Test
    void testAssignBooleanToEntierError() throws Exception {
        String program = "entier x; x = vrai;";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().contains("Type error"));
    }

    @Test
    void testAssignIntToBooleenError() throws Exception {
        String program = "booleen flag; flag = 5;";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().contains("Type error"));
    }

    // =========================
    // Typed constant declarations
    // =========================

    @Test
    void testConstEntierWithInit() throws Exception {
        String program = "const entier MAX = 100; ecrire(MAX);";
        assertEquals("100", evaluateProgram(program).trim());
    }

    @Test
    void testConstBooleenWithInit() throws Exception {
        String program = "const booleen ON = faux; ecrire(ON);";
        assertEquals("false", evaluateProgram(program).trim());
    }

    @Test
    void testConstEntierUninitialized() throws Exception {
        String program = "const entier MAX; MAX = 50; ecrire(MAX);";
        assertEquals("50", evaluateProgram(program).trim());
    }

    @Test
    void testConstBooleenUninitialized() throws Exception {
        String program = "const booleen FLAG; FLAG = vrai; ecrire(FLAG);";
        assertEquals("true", evaluateProgram(program).trim());
    }

    // =========================
    // Const type checking
    // =========================

    @Test
    void testConstEntierInitWithBooleanError() {
        String program = "const entier MAX = vrai;";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().contains("Type error"));
    }

    @Test
    void testConstBooleenInitWithIntError() {
        String program = "const booleen ON = 5;";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().contains("Type error"));
    }
}