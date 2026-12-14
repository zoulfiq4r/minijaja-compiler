package fr.ufrst.mlinfo.gl.amohamm2.memory;

import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.AlreadyDeclaredException;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.MemoryException;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.TypeMismatchException;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.UndeclaredVariableException;
import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.UninitializedVariableException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MemoryArrayTest {
    @Test
    void declaresAndAccessesTypedArrayElements() {
        Memory memory = new Memory();

        memory.declTab("values", 2, Type.INT);
        memory.setArrayElement("values", 1, 42);

        assertEquals(Nature.TAB, memory.getNature("values"));
        assertEquals(Type.INT, memory.getType("values"));
        assertEquals(2, memory.arrayLength("values"));
        assertEquals(42, memory.getArrayElement("values", 1));
    }

    @Test
    void rejectsInvalidArrayAccessAndValues() {
        Memory memory = new Memory();
        memory.declTab("values", 2, Type.INT);

        assertThrows(UninitializedVariableException.class,
                () -> memory.getArrayElement("values", 0));
        assertThrows(IndexOutOfBoundsException.class,
                () -> memory.setArrayElement("values", 2, 1));
        assertThrows(TypeMismatchException.class,
                () -> memory.setArrayElement("values", 0, true));
        assertThrows(UndeclaredVariableException.class,
                () -> memory.setArrayElement("missing", 0, 1));
    }

    @Test
    void rejectsInvalidArrayDeclarations() {
        Memory memory = new Memory();
        memory.declTab("values", 1, Type.INT);

        assertThrows(AlreadyDeclaredException.class,
                () -> memory.declTab("values", 1, Type.INT));
        assertThrows(IllegalArgumentException.class,
                () -> memory.declTab("invalid", 1, Type.VOID));
        assertThrows(IllegalArgumentException.class,
                () -> memory.declTab("invalidType", 1, null));
        assertThrows(IllegalArgumentException.class,
                () -> memory.declTab("omega", 1, Type.OMEGA));
        assertThrows(IllegalArgumentException.class,
                () -> memory.declTab(null, 1, Type.INT));
        assertThrows(IllegalArgumentException.class,
                () -> memory.declTab(" ", 1, Type.INT));
        assertThrows(IllegalArgumentException.class,
                () -> memory.declTab("negative", -1, Type.INT));
    }

    @Test
    void arrayReferenceAssignmentSharesStorageAndRejectsIncompatibleTargets() {
        Memory memory = new Memory();
        memory.declVar("scalar", 3);
        memory.declTab("target", 1, Type.INT);
        memory.declTab("source", 2, Type.INT);
        memory.declTab("flags", 2, Type.BOOLEAN);
        memory.declMeth("method", new Object(), Type.VOID);
        memory.setArrayElement("source", 0, 7);

        memory.assignIdentifier("target", "source");
        assertEquals(2, memory.arrayLength("target"));
        memory.setArrayElement("target", 1, 9);
        assertEquals(9, memory.getArrayElement("source", 1));

        assertThrows(TypeMismatchException.class,
                () -> memory.assignIdentifier("target", "flags"));
        assertThrows(MemoryException.class,
                () -> memory.assignIdentifier("target", "scalar"));
        assertThrows(MemoryException.class,
                () -> memory.assignIdentifier("scalar", "target"));
        assertThrows(MemoryException.class,
                () -> memory.assignIdentifier("target", "method"));
        assertThrows(MemoryException.class,
                () -> memory.assignIdentifier("method", "scalar"));
        assertThrows(UndeclaredVariableException.class,
                () -> memory.assignIdentifier("missing", "source"));
        assertThrows(UndeclaredVariableException.class,
                () -> memory.assignIdentifier("target", "missing"));
    }

    @Test
    void rejectsNullElementsAndNonArrayReads() {
        Memory memory = new Memory();
        memory.declVar("scalar", 1);
        memory.declTab("values", 1, Type.INT);

        assertThrows(TypeMismatchException.class, () -> memory.setArrayElement("values", 0, null));
        assertThrows(MemoryException.class, () -> memory.arrayLength("scalar"));
        assertThrows(UndeclaredVariableException.class, () -> memory.arrayLength("missing"));
    }

    @Test
    void reportsCorruptArrayAddressesInsteadOfUsingThem() {
        Memory memory = new Memory();
        memory.push(new Quadruplet("corrupt", "not-an-address", Nature.TAB, Type.INT));

        assertThrows(MemoryException.class, () -> memory.arrayLength("corrupt"));
    }

    @Test
    void garbageCollectionFreesArraysWhenTheirScopeEnds() {
        Memory memory = new Memory();
        memory.pushScope();
        memory.declTab("local", 1, Type.INT);
        memory.popScope();

        assertEquals(0, memory.getHeap().size());
        assertEquals(0, memory.collectGarbage());
    }

    @Test
    void garbageCollectionKeepsArraysInActiveScopes() {
        Memory memory = new Memory();
        memory.declTab("global", 1, Type.INT);

        assertEquals(0, memory.collectGarbage());
        assertEquals(1, memory.getHeap().size());
    }
}
