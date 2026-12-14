package fr.ufrst.mlinfo.gl.amohamm2.memory;

import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.AlreadyDeclaredException;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.ConstantReassignmentException;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.MemoryException;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.TypeMismatchException;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.UndeclaredVariableException;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.UninitializedVariableException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MemoryContractTest {
    private final Memory memory = new Memory();

    @Test
    void stackOperationsKeepTheLookupIndexConsistent() {
        Quadruplet first = new Quadruplet("first", 1, Nature.VAR, Type.INT);
        Quadruplet second = new Quadruplet("second", 2, Nature.VAR, Type.INT);

        assertThrows(MemoryException.class, memory::peek);
        assertThrows(MemoryException.class, memory::pop);
        assertThrows(MemoryException.class, memory::swap);
        assertThrows(IllegalArgumentException.class, () -> memory.push(null));

        memory.push(first);
        assertThrows(MemoryException.class, memory::swap);
        assertSame(first, memory.peek());
        memory.push(second);
        memory.swap();

        assertEquals(List.of(first, second), memory.getStackSnapshot());
        assertSame(first, memory.pop());
        assertFalse(memory.contains("first"));
        assertEquals(2, memory.getIntValue("second"));
        assertSame(second, memory.pop());
        assertTrue(memory.isEmpty());
    }

    @Test
    void removingAShadowRevealsTheOuterValueAndScopeExitDiscardsLocals() {
        memory.declVar("value", 7);
        memory.pushScope();
        assertTrue(memory.contains("value"));
        assertFalse(memory.containsInCurrentScope("value"));

        memory.declVar("value", false);
        memory.declVar("local", 9);
        assertEquals(1, memory.getScopeDepth());
        assertFalse(memory.getBooleanValue("value"));
        memory.removeDecl("value");
        memory.removeDecl("absent");
        assertEquals(7, memory.getIntValue("value"));

        memory.popScope();
        assertEquals(0, memory.getScopeDepth());
        assertFalse(memory.contains("local"));
        assertTrue(memory.containsInCurrentScope("value"));
        assertThrows(MemoryException.class, memory::popScope);
        assertEquals(1, memory.size());
    }

    @Test
    void methodScopeHidesCallerLocalsButCanReadAndUpdateClassFields() {
        memory.declVar("value", 10);
        memory.pushScope();
        memory.declVar("value", 3);
        memory.declVar("callerOnly", 4);

        memory.pushMethodScope();
        assertEquals(10, memory.getIntValue("value"));
        assertThrows(UndeclaredVariableException.class, () -> memory.getVal("callerOnly"));
        memory.assignVal("value", 20);
        memory.popScope();

        assertEquals(3, memory.getIntValue("value"));
        memory.popScope();
        assertEquals(20, memory.getIntValue("value"));
    }

    @Test
    void declarationsRejectInvalidNamesAndMethodTypes() {
        assertThrows(IllegalArgumentException.class, () -> memory.declVar(null, 1, Type.INT));
        assertThrows(IllegalArgumentException.class, () -> memory.declVar(" ", 1, Type.INT));
        assertThrows(IllegalArgumentException.class, () -> memory.declCst(null, 1, Type.INT));
        assertThrows(IllegalArgumentException.class, () -> memory.declCst(" ", 1, Type.INT));
        assertThrows(IllegalArgumentException.class, () -> memory.declMeth("invalid", new Object(), null));
        assertThrows(IllegalArgumentException.class,
                () -> memory.declMeth("invalid", new Object(), Type.OMEGA));
    }

    @Test
    void nullableScalarTypesUseOmegaAndRejectDuplicateDeclarations() {
        memory.declVar("unknown", null, null);
        memory.declCst("constant", null, null);
        assertEquals(Type.OMEGA, memory.getType("unknown"));
        assertEquals(Type.OMEGA, memory.getType("constant"));

        assertThrows(AlreadyDeclaredException.class,
                () -> memory.declVar("unknown", 1, Type.INT));
        assertThrows(AlreadyDeclaredException.class,
                () -> memory.declCst("constant", 1, Type.INT));
        assertThrows(UndeclaredVariableException.class,
                () -> memory.affecterVal("missing", 1));
    }

    @Test
    void typedReadsAndAssignmentsEnforceDeclarationContracts() {
        memory.declVar("number", Type.INT);
        memory.declCst("enabled", true);
        memory.declCst("limit", 5);

        assertThrows(UninitializedVariableException.class, () -> memory.getVal("number"));
        assertThrows(TypeMismatchException.class, () -> memory.assignVal("number", true));
        assertThrows(UninitializedVariableException.class, () -> memory.getVal("number"));
        memory.assignVal("number", 3);
        assertThrows(TypeMismatchException.class, () -> memory.getBooleanValue("number"));
        assertThrows(TypeMismatchException.class, () -> memory.getIntValue("enabled"));
        assertThrows(ConstantReassignmentException.class, () -> memory.assignVal("limit", 10));
        assertEquals(5, memory.getIntValue("limit"));
        assertTrue(memory.getBooleanValue("enabled"));

        memory.affecterType("number", Type.BOOLEAN);
        assertEquals(Type.BOOLEAN, memory.getType("number"));
        memory.assignVal("number", false);
        assertFalse(memory.getBooleanValue("number"));
        assertThrows(UndeclaredVariableException.class, () -> memory.affecterType("absent", Type.INT));
        assertThrows(UndeclaredVariableException.class, () -> memory.getType("absent"));
        assertThrows(UndeclaredVariableException.class, () -> memory.getNature("absent"));
        assertThrows(UndeclaredVariableException.class, () -> memory.getMethod("absent"));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 2})
    void invalidArrayIndicesLeaveBoundaryElementsIntact(int index) {
        memory.declTab("values", 2, Type.INT);
        memory.writeArrayElement("values", 0, 4);
        memory.writeArrayElement("values", 1, 9);
        assertThrows(IndexOutOfBoundsException.class, () -> memory.readArrayElement("values", index));
        assertThrows(IndexOutOfBoundsException.class, () -> memory.writeArrayElement("values", index, 2));
        assertEquals(4, memory.readArrayElement("values", 0));
        assertEquals(9, memory.readArrayElement("values", 1));
    }

    @ParameterizedTest
    @CsvSource({"false,false,false,false", "false,true,false,true", "true,false,false,true", "true,true,true,true"})
    void logicalOperationsFollowTheTruthTable(boolean left, boolean right, boolean and, boolean or) {
        memory.declVar("left", left);
        memory.declVar("right", right);
        assertEquals(and, memory.and("left", "right"));
        assertEquals(or, memory.or("left", "right"));
        assertEquals(!right, memory.not("right"));

        memory.and();
        assertEquals(and, memory.pop().getVal());
        memory.declVar("leftAgain", left);
        memory.declVar("rightAgain", right);
        memory.or();
        assertEquals(or, memory.peek().getVal());
        memory.not();
        assertEquals(!or, memory.pop().getVal());
        assertTrue(memory.isEmpty());
    }

    @Test
    void stackLogicRejectsUnderflowAndAcceptsIntegerTruthValues() {
        assertThrows(MemoryException.class, memory::and);
        assertThrows(MemoryException.class, memory::or);
        assertThrows(MemoryException.class, memory::not);
        memory.declVar("integer", 0);
        memory.not();
        assertEquals(true, memory.pop().getVal());
        memory.push(new Quadruplet("nonzero", 7, Nature.VAR, Type.INT));
        memory.not();
        assertEquals(false, memory.pop().getVal());
        memory.push(new Quadruplet("invalid", "text", Nature.VAR, Type.OMEGA));
        assertThrows(TypeMismatchException.class, memory::not);
    }

    @Test
    void arithmeticPreservesOperandOrderAndRejectsADivisionByZero() {
        memory.declVar("left", 9);
        memory.declVar("right", 2);
        memory.declVar("zero", 0);
        assertEquals(11, memory.add("left", "right"));
        assertEquals(12, memory.add("left", 3));
        assertEquals(7, memory.subtract("left", "right"));
        assertEquals(18, memory.multiply("left", "right"));
        assertEquals(4, memory.divide("left", "right"));
        assertThrows(ArithmeticException.class, () -> memory.divide("left", "zero"));
        assertEquals(9, memory.getIntValue("left"));
    }

    @Test
    void diagnosticsShowTheStackAndHeap() {
        memory.declVar("count", 1);
        memory.declTab("values", 1, Type.INT);
        assertTrue(memory.dump().contains("<count, 1, VAR, INT>"));
        assertTrue(memory.dump().contains(memory.getHeap().dump()));
        assertTrue(memory.toString().startsWith("Memory{depth=0"));
    }

    @Test
    void outputAndScopeStateCanBeClearedIndependently() {
        memory.declVar("global", 3);
        memory.pushScope();
        memory.declVar("local", true);
        memory.print(3);
        memory.print(true);
        assertEquals(List.of("3", "true"), memory.getOutputLog());
        assertEquals("3\ntrue", memory.getPrintedOutput());

        memory.clearOutputLog();
        assertEquals("", memory.getPrintedOutput());
        assertTrue(memory.contains("global"));

        memory.print("again");
        memory.clear();
        assertTrue(memory.isEmpty());
        assertFalse(memory.contains("global"));
        assertFalse(memory.contains("local"));
        assertEquals(0, memory.getScopeDepth());
        assertTrue(memory.getOutputLog().isEmpty());
    }
}
