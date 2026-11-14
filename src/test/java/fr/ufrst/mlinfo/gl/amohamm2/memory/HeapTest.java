package fr.ufrst.mlinfo.gl.amohamm2.memory;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

public class HeapTest {
    @Test
    void allocReturnsDistinctAddresses() {
        Heap h = new Heap();
        assertNotEquals(h.alloc(2), h.alloc(2));
    }

    @Test
    void setThenGetReturnsTheValue() {
        Heap h = new Heap();
        int a = h.alloc(3);
        h.set(a, 1, 42);
        assertEquals(42, h.get(a, 1));
        assertNull(h.get(a, 0));
        assertEquals(3, h.length(a));
    }

    @Test
    void outOfBoundsAndInvalidAddressAreRejected() {
        Heap h = new Heap();
        int a = h.alloc(2);
        assertThrows(IndexOutOfBoundsException.class, () -> h.get(a, 2));
        assertThrows(IndexOutOfBoundsException.class, () -> h.set(a, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> h.get(999, 0));
        assertThrows(IllegalArgumentException.class, () -> h.alloc(-1));
    }

    @Test
    void sweepFreesOnlyUnreachableBlocks() {
        Heap h = new Heap();
        int keep = h.alloc(1);
        int drop = h.alloc(1);
        assertEquals(1, h.sweep(Set.of(keep)));
        assertTrue(h.isAllocated(keep));
        assertFalse(h.isAllocated(drop));
        assertEquals(1, h.size());
    }

    @Test
    void dumpListsBlocks() {
        Heap h = new Heap();
        int a = h.alloc(1);
        h.set(a, 0, 7);
        assertTrue(h.dump().contains("@" + a + " = [7]"));
    }

    @Test
    void dumpListsBlocksInAddressOrder() {
        Heap h = new Heap();
        int first = h.alloc(1);
        int second = h.alloc(1);

        String dump = h.dump();

        assertTrue(dump.indexOf("@" + first) < dump.indexOf("@" + second));
    }
}
