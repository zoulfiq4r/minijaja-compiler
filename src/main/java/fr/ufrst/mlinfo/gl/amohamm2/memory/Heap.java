package fr.ufrst.mlinfo.gl.amohamm2.memory;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.List;

/** Heap (TAS): blocks of cells addressed by an integer, used to store arrays. */
public class Heap {
    private final Map<Integer, Object[]> blocks = new TreeMap<>();
    private int nextAddress = 1;

    /** Allocates a block of {@code size} empty cells and returns its address. */
    public int alloc(int size) {
        if (size < 0) throw new IllegalArgumentException("Array size cannot be negative: " + size);
        int address = nextAddress++;
        blocks.put(address, new Object[size]);
        return address;
    }

    public Object get(int address, int index) {
        return block(address, index)[index];
    }

    public void set(int address, int index, Object value) {
        block(address, index)[index] = value;
    }

    public int length(int address) {
        return block(address).length;
    }

    public boolean isAllocated(int address) {
        return blocks.containsKey(address);
    }

    public int size() {
        return blocks.size();
    }

    /** Returns an immutable, value-only view of every allocated heap block. */
    public List<BlockSnapshot> snapshot() {
        return blocks.entrySet().stream()
                .map(entry -> new BlockSnapshot(entry.getKey(),
                        java.util.Arrays.stream(entry.getValue())
                                .map(String::valueOf)
                                .toList()))
                .toList();
    }

    /** Frees every block whose address is not in {@code live}; returns how many were freed. */
    public int sweep(Set<Integer> live) {
        int before = blocks.size();
        blocks.keySet().removeIf(address -> !live.contains(address));
        return before - blocks.size();
    }

    public String dump() {
        StringBuilder sb = new StringBuilder("HEAP\n");
        blocks.forEach((address, cells) ->
                sb.append("  @").append(address).append(" = ")
                  .append(java.util.Arrays.toString(cells)).append('\n'));
        return sb.toString();
    }

    private Object[] block(int address) {
        Object[] cells = blocks.get(address);
        if (cells == null) throw new IllegalArgumentException("Invalid heap address: " + address);
        return cells;
    }

    private Object[] block(int address, int index) {
        Object[] cells = block(address);
        if (index < 0 || index >= cells.length) {
            throw new IndexOutOfBoundsException("Index " + index + " out of bounds for length " + cells.length);
        }
        return cells;
    }

    public record BlockSnapshot(int address, List<String> values) {
        public BlockSnapshot {
            values = List.copyOf(values);
        }
    }
}
