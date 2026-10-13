package fr.ufrst.mlinfo.gl.amohamm2.parser;

import fr.ufrst.mlinfo.gl.amohamm2.memory.Memory;

/** Memory used by identifier nodes while a tree is evaluated. */
public final class EvalContext {
    private static final ThreadLocal<Memory> CURRENT = new ThreadLocal<>();
    private EvalContext() {}
    public static void set(Memory m) { CURRENT.set(m); }
    public static void clear() { CURRENT.remove(); }
    public static Memory get() {
        Memory m = CURRENT.get();
        return m != null ? m : new Memory();
    }
}
