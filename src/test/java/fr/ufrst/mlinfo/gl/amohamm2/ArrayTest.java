package fr.ufrst.mlinfo.gl.amohamm2;

import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import fr.ufrst.mlinfo.gl.amohamm2.parser.SimpleNode;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

public class ArrayTest {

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
    // Array declarations (French keywords)
    // =========================

    @Test
    void testEntierArrayDeclaration() throws Exception {
        String program = "entier tab[10]; tab[0] = 5; ecrire(tab[0]);";
        assertEquals("5", evaluateProgram(program).trim());
    }

    @Test
    void testBooleenArrayDeclaration() throws Exception {
        String program = "booleen flags[5]; flags[0] = vrai; ecrire(flags[0]);";
        assertEquals("true", evaluateProgram(program).trim());
    }

    @Test
    void testEntierArrayMultipleElements() throws Exception {
        String program = "entier tab[3]; tab[0] = 1; tab[1] = 2; tab[2] = 3; ecrire(tab[0]); ecrire(tab[1]); ecrire(tab[2]);";
        String result = evaluateProgram(program);
        assertEquals("123", result.trim()); // All writes concatenated
    }

    @Test
    void testArrayWithVariableIndex() throws Exception {
        String program = "entier tab[5]; entier i = 2; tab[i] = 42; ecrire(tab[i]);";
        assertEquals("42", evaluateProgram(program).trim());
    }

    // =========================
    // Array type checking
    // =========================

    @Test
    void testArrayTypeCheckOnAssignment() {
        String program = "entier tab[3]; tab[0] = vrai;";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().contains("Type error"));
    }

    @Test
    void testBooleenArrayTypeCheckOnAssignment() {
        String program = "booleen flags[3]; flags[0] = 5;";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().contains("Type error"));
    }

    // =========================
    // Array bounds checking
    // =========================

    @Test
    void testArrayOutOfBoundsError() {
        String program = "entier tab[3]; tab[3] = 5;";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().toLowerCase().contains("out of bounds") ||
                   exception.getMessage().toLowerCase().contains("index"));
    }

    @Test
    void testArrayNegativeIndexError() {
        String program = "entier tab[3]; tab[-1] = 5;";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().toLowerCase().contains("out of bounds") ||
                   exception.getMessage().toLowerCase().contains("index"));
    }

    // =========================
    // Array length (longueur)
    // =========================

    @Test
    void testArrayLength() throws Exception {
        String program = "entier tab[10]; ecrire(longueur(tab));";
        assertEquals("10", evaluateProgram(program).trim());
    }

    @Test
    void testArrayLengthInLoop() throws Exception {
        String program = "entier tab[3]; entier i = 0; tantque (i < longueur(tab)) { ecrire(i); i = i + 1; };";
        String result = evaluateProgram(program);
        assertTrue(result.contains("0"));
        assertTrue(result.contains("1"));
        assertTrue(result.contains("2"));
    }

    @Test
    void testArrayLengthOnNonArrayError() {
        String program = "entier x = 5; ecrire(longueur(x));";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().toLowerCase().contains("not an array") ||
                   exception.getMessage().toLowerCase().contains("array"));
    }

    // =========================
    // Uninitialized array element
    // =========================

    @Test
    void testUninitializedArrayElementError() {
        String program = "entier tab[3]; ecrire(tab[0]);";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().contains("not initialized"));
    }

    // =========================
    // Array assignment to variable
    // =========================

    @Test
    void testArrayElementToVariable() throws Exception {
        String program = "entier tab[2]; tab[0] = 10; entier x = tab[0]; ecrire(x);";
        assertEquals("10", evaluateProgram(program).trim());
    }

    // =========================
    // Multi-dimensional not supported (single dim only)
    // =========================

    @Test
    void testArrayReadInExpression() throws Exception {
        String program = "entier tab[2]; tab[0] = 5; tab[1] = 3; ecrire(tab[0] + tab[1]);";
        assertEquals("8", evaluateProgram(program).trim());
    }
}