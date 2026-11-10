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
    // Array declarations
    // =========================

    @Test
    void testIntArrayDeclaration() throws Exception {
        String program = "int arr[10]; arr[0] = 5; write(arr[0]);";
        assertEquals("5", evaluateProgram(program).trim());
    }

    @Test
    void testBooleanArrayDeclaration() throws Exception {
        String program = "boolean flags[5]; flags[0] = true; write(flags[0]);";
        assertEquals("true", evaluateProgram(program).trim());
    }

    @Test
    void testIntArrayMultipleElements() throws Exception {
        String program = "int arr[3]; arr[0] = 1; arr[1] = 2; arr[2] = 3; write(arr[0]); write(arr[1]); write(arr[2]);";
        String result = evaluateProgram(program);
        assertEquals("123", result.trim()); // All writes concatenated
    }

    @Test
    void testArrayWithVariableIndex() throws Exception {
        String program = "int arr[5]; int i = 2; arr[i] = 42; write(arr[i]);";
        assertEquals("42", evaluateProgram(program).trim());
    }

    // =========================
    // Array type checking
    // =========================

    @Test
    void testArrayTypeCheckOnAssignment() {
        String program = "int arr[3]; arr[0] = true;";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().contains("Type error"));
    }

    @Test
    void testBooleanArrayTypeCheckOnAssignment() {
        String program = "boolean flags[3]; flags[0] = 5;";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().contains("Type error"));
    }

    // =========================
    // Array bounds checking
    // =========================

    @Test
    void testArrayOutOfBoundsError() {
        String program = "int arr[3]; arr[3] = 5;";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().toLowerCase().contains("out of bounds") ||
                   exception.getMessage().toLowerCase().contains("index"));
    }

    @Test
    void testArrayNegativeIndexError() {
        String program = "int arr[3]; arr[-1] = 5;";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().toLowerCase().contains("out of bounds") ||
                   exception.getMessage().toLowerCase().contains("index"));
    }

    // =========================
    // Array length
    // =========================

    @Test
    void testArrayLength() throws Exception {
        String program = "int arr[10]; write(length(arr));";
        assertEquals("10", evaluateProgram(program).trim());
    }

    @Test
    void testArrayLengthInLoop() throws Exception {
        String program = "int arr[3]; int i = 0; while (i < length(arr)) { write(i); i = i + 1; };";
        String result = evaluateProgram(program);
        assertTrue(result.contains("0"));
        assertTrue(result.contains("1"));
        assertTrue(result.contains("2"));
    }

    @Test
    void testArrayLengthOnNonArrayError() {
        String program = "int x = 5; write(length(x));";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().toLowerCase().contains("not an array") ||
                   exception.getMessage().toLowerCase().contains("array"));
    }

    // =========================
    // Uninitialized array element
    // =========================

    @Test
    void testUninitializedArrayElementError() {
        String program = "int arr[3]; write(arr[0]);";
        RuntimeException exception = assertThrows(RuntimeException.class, () -> evaluateProgram(program));
        assertTrue(exception.getMessage().contains("not initialized"));
    }

    // =========================
    // Array assignment to variable
    // =========================

    @Test
    void testArrayElementToVariable() throws Exception {
        String program = "int arr[2]; arr[0] = 10; int x = arr[0]; write(x);";
        assertEquals("10", evaluateProgram(program).trim());
    }

    // =========================
    // Multi-dimensional not supported (single dim only)
    // =========================

    @Test
    void testArrayReadInExpression() throws Exception {
        String program = "int arr[2]; arr[0] = 5; arr[1] = 3; write(arr[0] + arr[1]);";
        assertEquals("8", evaluateProgram(program).trim());
    }
}