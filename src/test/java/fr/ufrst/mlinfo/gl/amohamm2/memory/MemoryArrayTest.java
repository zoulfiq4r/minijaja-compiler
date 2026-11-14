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
                () -> memory.declTab("negative", -1, Type.INT));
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

    @Test
    void scalarAssignmentCannotCorruptAnArrayAddress() {
        Memory memory = new Memory();
        memory.declTab("values", 1, Type.INT);

        assertThrows(MemoryException.class, () -> memory.affecterVal("values", 42));
        assertEquals(1, memory.arrayLength("values"));
    }

    @Test
    void clearReleasesHeapBlocksAndResetsTheRootScope() {
        Memory memory = new Memory();
        memory.declTab("values", 1, Type.INT);
        memory.pushScope();
        memory.declVar("local", 1);

        memory.clear();

        assertEquals(0, memory.getHeap().size());
        assertEquals(0, memory.getScopeDepth());
        assertEquals(0, memory.size());
    }
}
