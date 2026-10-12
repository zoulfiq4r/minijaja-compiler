package fr.ufrst.mlinfo.gl.amohamm2.memory;

import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * Manages runtime memory for MiniJaja execution.
 *
 * It uses a stack of quadruplets (&lt;id, val, nature, type&gt;) adhering to the
 * axiomatic memory specification from the university course. It supports declaring,
 * accessing, and updating integer and boolean variables, while handling scopes,
 * shadowing, and type safety.
 */
public class Memory {

    // Main execution stack storing active memory cells
    private final List<Quadruplet> stack = new ArrayList<>();

    // Tracks index boundaries for nested scopes (e.g., function blocks or local blocks)
    private final Deque<Integer> scopeMarkers = new ArrayDeque<>();

    public Memory() {
    }

    // ---------------------------------------------------------
    // Variable & Constant Declarations
    // ---------------------------------------------------------

    /**
     * Declares a variable in the current scope with an initial value and type.
     */
    public void declVar(String id, Object val, Type type) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("Variable identifier cannot be null or empty");
        }

        Type declaredType = (type != null) ? type : Type.OMEGA;

        // Check if a value is provided and whether it matches the expected type
        if (val != null && !declaredType.isCompatible(val)) {
            throw new TypeMismatchException(id, declaredType.name(), val.getClass().getSimpleName());
        }

        // Prevent duplicate declarations within the exact same scope level
        if (containsInCurrentScope(id)) {
            throw new AlreadyDeclaredException(id);
        }

        stack.add(new Quadruplet(id, val, Nature.VAR, declaredType));
    }

    /**
     * Declares an integer variable with an initial value.
     */
    public void declVar(String id, int initialValue) {
        declVar(id, initialValue, Type.INT);
    }

    /**
     * Declares a boolean variable with an initial value.
     */
    public void declVar(String id, boolean initialValue) {
        declVar(id, initialValue, Type.BOOLEAN);
    }

    /**
     * Declares a variable with a type but no initial value (uninitialized).
     */
    public void declVar(String id, Type type) {
        declVar(id, null, type);
    }

    /**
     * Declares a constant in memory.
     * If initialized immediately, its nature is CST. If null, it is VCST until first assignment.
     */
    public void declCst(String id, Object val, Type type) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("Constant identifier cannot be null or empty");
        }

        Type declaredType = (type != null) ? type : Type.OMEGA;

        if (val != null && !declaredType.isCompatible(val)) {
            throw new TypeMismatchException(id, declaredType.name(), val.getClass().getSimpleName());
        }

        if (containsInCurrentScope(id)) {
            throw new AlreadyDeclaredException(id);
        }

        Nature nature = (val == null) ? Nature.VCST : Nature.CST;
        stack.add(new Quadruplet(id, val, nature, declaredType));
    }

    /**
     * Declares an integer constant.
     */
    public void declCst(String id, int val) {
        declCst(id, val, Type.INT);
    }

    /**
     * Declares a boolean constant.
     */
    public void declCst(String id, boolean val) {
        declCst(id, val, Type.BOOLEAN);
    }

    // ---------------------------------------------------------
    // Value & Type Assignment (Modification)
    // ---------------------------------------------------------

    /**
     * Assigns a new value to an existing variable.
     * Searches from the top of the stack downwards to respect shadowing.
     */
    public void affecterVal(String id, Object val) {
        Quadruplet quad = findQuadruplet(id);
        if (quad == null) {
            throw new UndeclaredVariableException(id);
        }

        // Constants cannot be reassigned once set
        if (quad.getNature() == Nature.CST) {
            throw new ConstantReassignmentException(id);
        }

        // Verify that the new value matches the variable's declared type
        if (val != null && !quad.getType().isCompatible(val)) {
            throw new TypeMismatchException(id, quad.getType().name(), val.getClass().getSimpleName());
        }

        // If it was a VCST (waiting for initial value), it becomes fully immutable CST now
        if (quad.getNature() == Nature.VCST) {
            quad.setNature(Nature.CST);
        }

        quad.setVal(val);
    }

    // English alias for affecterVal
    public void assignVal(String id, Object val) {
        affecterVal(id, val);
    }

    /**
     * Updates the type of a declared symbol in memory.
     */
    public void affecterType(String id, Type type) {
        Quadruplet quad = findQuadruplet(id);
        if (quad == null) {
            throw new UndeclaredVariableException(id);
        }
        quad.setType(type);
    }

    // ---------------------------------------------------------
    // Memory Lookup & Inspection
    // ---------------------------------------------------------

    /**
     * Retrieves the current value of the given identifier.
     * Searches top-down for the most recent declaration in active scopes.
     */
    public Object val(String id) {
        Quadruplet quad = findQuadruplet(id);
        if (quad == null) {
            throw new UndeclaredVariableException(id);
        }
        if (quad.getVal() == null) {
            throw new UninitializedVariableException(id);
        }
        return quad.getVal();
    }

    // English alias for val
    public Object getVal(String id) {
        return val(id);
    }

    /**
     * Type-safe convenience getter for integer variables.
     */
    public int getIntValue(String id) {
        Object value = val(id);
        if (!(value instanceof Integer)) {
            throw new TypeMismatchException(id, "INT", value.getClass().getSimpleName());
        }
        return (Integer) value;
    }

    /**
     * Type-safe convenience getter for boolean variables.
     */
    public boolean getBooleanValue(String id) {
        Object value = val(id);
        if (!(value instanceof Boolean)) {
            throw new TypeMismatchException(id, "BOOLEAN", value.getClass().getSimpleName());
        }
        return (Boolean) value;
    }

    /**
     * Retrieves the type (sorte) of a declared identifier.
     */
    public Type sorte(String id) {
        Quadruplet quad = findQuadruplet(id);
        if (quad == null) {
            throw new UndeclaredVariableException(id);
        }
        return quad.getType();
    }

    // English alias for sorte
    public Type getType(String id) {
        return sorte(id);
    }

    /**
     * Retrieves the nature/kind of a declared identifier.
     */
    public Nature objet(String id) {
        Quadruplet quad = findQuadruplet(id);
        if (quad == null) {
            throw new UndeclaredVariableException(id);
        }
        return quad.getNature();
    }

    // English alias for objet
    public Nature getNature(String id) {
        return objet(id);
    }

    /**
     * Checks if the variable exists anywhere in visible memory.
     */
    public boolean contient(String id) {
        return findQuadruplet(id) != null;
    }

    // English alias for contient
    public boolean contains(String id) {
        return contient(id);
    }

    /**
     * Removes the topmost declaration of an identifier from the stack.
     */
    public void retirerDecl(String id) {
        for (int i = stack.size() - 1; i >= 0; i--) {
            if (stack.get(i).getId().equals(id)) {
                stack.remove(i);
                return;
            }
        }
    }

    // English alias for retirerDecl
    public void removeDecl(String id) {
        retirerDecl(id);
    }

    // ---------------------------------------------------------
    // Scope Management
    // ---------------------------------------------------------

    /**
     * Enters a new scope block, marking the current stack height.
     */
    public void pushScope() {
        scopeMarkers.push(stack.size());
    }

    /**
     * Exits the current scope block, popping all local variables declared within it.
     */
    public void popScope() {
        if (scopeMarkers.isEmpty()) {
            throw new MemoryException("Cannot pop scope: already at root scope");
        }
        int targetSize = scopeMarkers.pop();
        while (stack.size() > targetSize) {
            stack.remove(stack.size() - 1);
        }
    }

    public int getScopeDepth() {
        return scopeMarkers.size();
    }

    /**
     * Verifies if an identifier was declared in the current local scope level.
     */
    public boolean containsInCurrentScope(String id) {
        int boundary = scopeMarkers.isEmpty() ? 0 : scopeMarkers.peek();
        for (int i = stack.size() - 1; i >= boundary; i--) {
            if (stack.get(i).getId().equals(id)) {
                return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------
    // Axiomatic Stack Operations (Course Specifications)
    // ---------------------------------------------------------

    /**
     * Pushes a raw quadruplet directly onto the memory stack.
     */
    public void empiler(Quadruplet q) {
        if (q == null) {
            throw new IllegalArgumentException("Cannot push null quadruplet onto stack");
        }
        stack.add(q);
    }

    public void push(Quadruplet q) {
        empiler(q);
    }

    /**
     * Pops the top quadruplet from the memory stack.
     */
    public Quadruplet depiler() {
        if (stack.isEmpty()) {
            throw new MemoryException("Cannot pop from an empty memory stack");
        }
        return stack.remove(stack.size() - 1);
    }

    public Quadruplet pop() {
        return depiler();
    }

    /**
     * Swaps the top two quadruplets on the memory stack (q1 : q2 : m -&gt; q2 : q1 : m).
     */
    public void echanger() {
        int n = stack.size();
        if (n < 2) {
            throw new MemoryException("Cannot swap: stack must contain at least 2 elements");
        }
        Quadruplet top1 = stack.get(n - 1);
        Quadruplet top2 = stack.get(n - 2);
        stack.set(n - 1, top2);
        stack.set(n - 2, top1);
    }

    public void swap() {
        echanger();
    }

    /**
     * Inspects the top quadruplet without removing it.
     */
    public Quadruplet sommet() {
        if (stack.isEmpty()) {
            throw new MemoryException("Memory stack is empty");
        }
        return stack.get(stack.size() - 1);
    }

    public Quadruplet peek() {
        return sommet();
    }

    // ---------------------------------------------------------
    // Arithmetic & Logical Helpers on Variables
    // ---------------------------------------------------------

    public int add(String id1, String id2) {
        return getIntValue(id1) + getIntValue(id2);
    }

    public int add(String id, int value) {
        return getIntValue(id) + value;
    }

    public int subtract(String id1, String id2) {
        return getIntValue(id1) - getIntValue(id2);
    }

    public int multiply(String id1, String id2) {
        return getIntValue(id1) * getIntValue(id2);
    }

    public int divide(String id1, String id2) {
        int divisor = getIntValue(id2);
        if (divisor == 0) {
            throw new ArithmeticException("Division by zero error");
        }
        return getIntValue(id1) / divisor;
    }

    public boolean and(String id1, String id2) {
        return getBooleanValue(id1) && getBooleanValue(id2);
    }

    public boolean or(String id1, String id2) {
        return getBooleanValue(id1) || getBooleanValue(id2);
    }

    public boolean not(String id) {
        return !getBooleanValue(id);
    }

   
    /**
     * Executes the logical AND instruction on the top two elements of the stack:
     * pops v2, pops v1, pushes (v1 && v2).
     */
    public void and() {
        if (stack.size() < 2) {
            throw new MemoryException("Cannot perform 'and': VM stack needs at least 2 values");
        }
        Quadruplet q2 = depiler();
        Quadruplet q1 = depiler();
        boolean b1 = toBoolean(q1.getVal());
        boolean b2 = toBoolean(q2.getVal());
        empiler(new Quadruplet("temp", b1 && b2, Nature.VAR, Type.BOOLEAN));
    }

    /**
     * Executes the logical OR instruction on the top two elements of the VM stack:
     * pops v2, pops v1, pushes (v1 || v2).
     */
    public void or() {
        if (stack.size() < 2) {
            throw new MemoryException("Cannot perform 'or': VM stack needs at least 2 values");
        }
        Quadruplet q2 = depiler();
        Quadruplet q1 = depiler();
        boolean b1 = toBoolean(q1.getVal());
        boolean b2 = toBoolean(q2.getVal());
        empiler(new Quadruplet("temp", b1 || b2, Nature.VAR, Type.BOOLEAN));
    }

    /**
     * Executes the logical NOT instruction on the top element of the VM stack:
     * pops v, pushes (!v).
     */
    public void not() {
        if (stack.isEmpty()) {
            throw new MemoryException("Cannot perform 'not': VM stack is empty");
        }
        Quadruplet q = depiler();
        boolean b = toBoolean(q.getVal());
        empiler(new Quadruplet("temp", !b, Nature.VAR, Type.BOOLEAN));
    }

    private boolean toBoolean(Object val) {
        if (val instanceof Boolean b) {
            return b;
        } else if (val instanceof Integer i) {
            return i != 0;
        }
        throw new TypeMismatchException("Cannot interpret value as boolean: " + val);
    }

    // ---------------------------------------------------------
    // Program Output (Print / Write operations)
    // ---------------------------------------------------------

    private final List<String> outputLog = new ArrayList<>();

    public void print(Object value) {
        outputLog.add(String.valueOf(value));
    }

    public List<String> getOutputLog() {
        return Collections.unmodifiableList(outputLog);
    }

    public String getPrintedOutput() {
        return String.join("\n", outputLog);
    }

    public void clearOutputLog() {
        outputLog.clear();
    }

    // ---------------------------------------------------------
    // General Utilities
    // ---------------------------------------------------------

    public int size() {
        return stack.size();
    }

    public boolean isEmpty() {
        return stack.isEmpty();
    }

    public void clear() {
        stack.clear();
        scopeMarkers.clear();
        outputLog.clear();
    }

    public List<Quadruplet> getStackSnapshot() {
        return Collections.unmodifiableList(new ArrayList<>(stack));
    }

    /**
     * Internal helper to find the most recent Quadruplet matching id.
     */
    private Quadruplet findQuadruplet(String id) {
        for (int i = stack.size() - 1; i >= 0; i--) {
            Quadruplet q = stack.get(i);
            if (q.getId().equals(id)) {
                return q;
            }
        }
        return null;
    }

    @Override
    public String toString() {
        return "Memory{" + "depth=" + scopeMarkers.size() + ", stack=" + stack + '}';
    }
}
