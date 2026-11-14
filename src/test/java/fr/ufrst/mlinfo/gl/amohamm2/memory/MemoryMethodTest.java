package fr.ufrst.mlinfo.gl.amohamm2.memory;

import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.AlreadyDeclaredException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MemoryMethodTest {
    @Test
    void storesAndFindsMethodQuadruplets() {
        Memory memory = new Memory();
        Object methodNode = new Object();

        memory.declMeth("compute", methodNode, Type.INT);

        assertEquals(Nature.METH, memory.getNature("compute"));
        assertEquals(Type.INT, memory.getType("compute"));
        assertEquals(methodNode, memory.getMethod("compute"));
    }

    @Test
    void rejectsMethodRedeclarationAndNonMethodLookup() {
        Memory memory = new Memory();
        memory.declMeth("compute", new Object(), Type.INT);
        memory.declVar("value", 1);

        assertThrows(AlreadyDeclaredException.class,
                () -> memory.declMeth("compute", new Object(), Type.INT));
        assertThrows(RuntimeException.class, () -> memory.getMethod("value"));
    }

    @Test
    void returnExceptionCarriesValueWithoutStackTrace() {
        ReturnException exception = new ReturnException(42);

        assertEquals(42, exception.getValue());
        assertFalse(exception.getStackTrace().length > 0);
    }

    @Test
    void physicalStackTopIsTheNewestDeclaration() {
        Memory memory = new Memory();
        memory.declVar("bottom", 1, Type.INT);
        memory.declVar("middle", 2, Type.INT);
        memory.declVar("top", 3, Type.INT);

        assertEquals("top", memory.sommet().getId());
        assertEquals("top", memory.getStackSnapshot().get(0).getId());
        assertEquals("top", memory.depiler().getId());
        assertEquals("middle", memory.sommet().getId());
    }

    @Test
    void assignmentPopsAndRepushesTheQuadrupletAtTheTop() {
        Memory memory = new Memory();
        memory.declVar("x", 10, Type.INT);
        memory.declVar("y", 20, Type.INT);
        memory.declVar("z", 30, Type.INT);

        memory.affecterVal("x", 1);

        assertEquals("x", memory.sommet().getId());
        assertEquals(1, memory.getIntValue("x"));
        assertEquals("x", memory.getStackSnapshot().get(0).getId());
        assertEquals("z", memory.getStackSnapshot().get(1).getId());
        assertEquals("y", memory.getStackSnapshot().get(2).getId());
    }

    @Test
    void scopeCleanupUsesDeclarationOwnershipAfterAssignmentsReorderTheStack() {
        Memory memory = new Memory();
        memory.declVar("global", 10, Type.INT);
        memory.pushScope();
        memory.declVar("local", 20, Type.INT);

        memory.affecterVal("global", 11);
        memory.popScope();

        assertEquals(11, memory.getIntValue("global"));
        assertFalse(memory.contains("local"));
        assertEquals(1, memory.size());
    }

    @Test
    void innerScopeMayShadowOuterDeclarationAndRestoreItAfterPop() {
        Memory memory = new Memory();
        memory.declVar("value", 1, Type.INT);
        memory.pushScope();
        memory.declVar("value", 2, Type.INT);

        assertEquals(2, memory.getIntValue("value"));
        memory.popScope();
        assertEquals(1, memory.getIntValue("value"));
    }
}
