package fr.ufrst.mlinfo.gl.amohamm2.memory;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MemorySnapshotTest {

    @Test
    void snapshotCapturesStackDeclarationsAndHeapAsImmutableValues() {
        Memory memory = new Memory();
        memory.declVar("rootValue", 4, Type.INT);
        memory.declTab("items", 2, Type.INT);
        memory.setArrayElement("items", 1, 9);
        memory.pushScope();
        memory.declVar("localValue", 7, Type.INT);

        Memory.Snapshot snapshot = memory.snapshot();

        assertEquals("localValue", snapshot.stack().getFirst().id());
        assertEquals("localValue", snapshot.declarationStack().getFirst().getFirst().id());
        assertEquals("rootValue", snapshot.declarationStack().getLast().getFirst().id());
        assertEquals(List.of("null", "9"), snapshot.heap().getFirst().values());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.stack().clear());
        assertThrows(UnsupportedOperationException.class,
                () -> snapshot.heap().getFirst().values().add("changed"));
        assertTrue(snapshot.toDisplayString().contains("Memory stack"));
        assertTrue(snapshot.toDisplayString().contains("Heap:"));
    }
}
