package fr.ufrst.mlinfo.gl.amohamm2.memory;

import fr.ufrst.mlinfo.gl.amohamm2.memory.exception.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;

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
    private final Deque<Quadruplet> stack = new ArrayDeque<>();

    // Scope ownership is tracked independently of physical stack order.
    private final Deque<List<Quadruplet>> scopeDeclarations = new ArrayDeque<>();
    // Method calls have lexical class scope: they must not see the caller's locals.
    private final Deque<Boolean> methodScopeBoundaries = new ArrayDeque<>();
    private final List<Quadruplet> rootDeclarations = new ArrayList<>();
    private final Heap heap = new Heap();
    private final Map<String, Deque<Quadruplet>> index = new HashMap<>();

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

        pushQuadruplet(new Quadruplet(id, val, Nature.VAR, declaredType));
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
        pushQuadruplet(new Quadruplet(id, val, nature, declaredType));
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

    /**
     * Declares a typed array and stores its heap address in a TAB quadruplet.
     */
    public void declTab(String id, int length, Type type) {
        validateIdentifier(id, "Array");
        if (type == null || type == Type.VOID || type == Type.OMEGA) {
            throw new IllegalArgumentException("Array element type must be INT or BOOLEAN");
        }
        if (containsInCurrentScope(id)) {
            throw new AlreadyDeclaredException(id);
        }
        int address = heap.alloc(length);
        pushQuadruplet(new Quadruplet(id, address, Nature.TAB, type));
    }

    /**
     * Stores a method AST or its JajaCode entry address in a METH quadruplet.
     */
    public void declMeth(String id, Object methodNode, Type returnType) {
        validateIdentifier(id, "Method");
        if (returnType == null || returnType == Type.OMEGA) {
            throw new IllegalArgumentException("Method return type cannot be null or OMEGA");
        }
        if (containsInCurrentScope(id)) {
            throw new AlreadyDeclaredException(id);
        }
        pushQuadruplet(new Quadruplet(id, methodNode, Nature.METH, returnType));
    }

    public Object getMethod(String id) {
        Quadruplet method = findQuadruplet(id);
        if (method == null) {
            throw new UndeclaredVariableException(id);
        }
        if (method.getNature() != Nature.METH) {
            throw new MemoryException("Identifier '" + id + "' is not a method");
        }
        return method.getVal();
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

    /** Reads an initialized array element. */
    public Object getArrayElement(String id, int index) {
        Quadruplet array = findArray(id);
        Object value = heap.get(arrayAddress(array), index);
        if (value == null) {
            throw new UninitializedVariableException(id + "[" + index + "]");
        }
        return value;
    }

    public Object readArrayElement(String id, int index) {
        return getArrayElement(id, index);
    }

    /** Writes a type-checked array element. */
    public void setArrayElement(String id, int index, Object value) {
        Quadruplet array = findArray(id);
        if (value == null || !array.getType().isCompatible(value)) {
            String actualType = value == null ? "null" : value.getClass().getSimpleName();
            throw new TypeMismatchException(id, array.getType().name(), actualType);
        }
        heap.set(arrayAddress(array), index, value);
    }

    /** Rebinds an array identifier to the same heap block as another array. */
    public void assignArrayReference(String targetId, String sourceId) {
        storeArrayReference(targetId, loadArrayReference(sourceId));
    }

    /** A loaded array keeps its element type and keeps the block live until it is consumed. */
    public record ArrayReference(int address, Type type) {
        @Override public String toString() { return "@" + address; }
    }

    public ArrayReference loadArrayReference(String id) {
        Quadruplet array = findArray(id);
        return new ArrayReference(arrayAddress(array), array.getType());
    }

    public void storeArrayReference(String targetId, ArrayReference reference) {
        Quadruplet target = findArray(targetId);
        if (target.getType() != reference.type()) {
            throw new TypeMismatchException(targetId, target.getType().name(), reference.type().name());
        }
        assignArrayReferenceAddress(target, reference.address());
    }

    public void assignArrayReferenceAddress(String targetId, int address) {
        assignArrayReferenceAddress(findArray(targetId), address);
    }

    private void assignArrayReferenceAddress(Quadruplet target, int address) {
        if (!heap.isAllocated(address)) {
            throw new MemoryException("Cannot assign array '" + target.getId()
                    + "' to unknown heap address " + address);
        }
        target.setVal(address);
        collectGarbage();
    }

    /** Assigns one identifier to another, preserving array-reference semantics. */
    public void assignIdentifier(String targetId, String sourceId) {
        Quadruplet target = findQuadruplet(targetId);
        if (target == null) throw new UndeclaredVariableException(targetId);
        Quadruplet source = findQuadruplet(sourceId);
        if (source == null) throw new UndeclaredVariableException(sourceId);
        if (target.getNature() == Nature.METH || source.getNature() == Nature.METH) {
            throw new MemoryException("Methods cannot be assigned as values");
        }
        boolean targetIsArray = target.getNature() == Nature.TAB;
        boolean sourceIsArray = source.getNature() == Nature.TAB;
        if (targetIsArray || sourceIsArray) {
            if (!targetIsArray || !sourceIsArray) {
                throw new MemoryException("An array can only be assigned to another array");
            }
            assignArrayReference(targetId, sourceId);
            return;
        }
        affecterVal(targetId, val(sourceId));
    }

    public void writeArrayElement(String id, int index, Object value) {
        setArrayElement(id, index, value);
    }

    public int arrayLength(String id) {
        Quadruplet array = findArray(id);
        return heap.length(arrayAddress(array));
    }

    public Heap getHeap() {
        return heap;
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
        Iterator<Quadruplet> iterator = stack.iterator();
        while (iterator.hasNext()) {
            Quadruplet quadruplet = iterator.next();
            if (quadruplet.getId().equals(id)) {
                iterator.remove();
                removeFromIndex(quadruplet);
                removeFromScopeDeclarations(quadruplet);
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
        pushScope(false);
    }

    /** Enters a method scope that can see class declarations but not caller locals. */
    public void pushMethodScope() {
        pushScope(true);
    }

    private void pushScope(boolean methodBoundary) {
        scopeDeclarations.push(new ArrayList<>());
        methodScopeBoundaries.push(methodBoundary);
    }

    /**
     * Exits the current scope block, popping all local variables declared within it.
     */
    public void popScope() {
        if (scopeDeclarations.isEmpty()) {
            throw new MemoryException("Cannot pop scope: already at root scope");
        }
        List<Quadruplet> declarations = scopeDeclarations.pop();
        methodScopeBoundaries.pop();
        for (Quadruplet quadruplet : declarations) {
            removeFromStack(quadruplet);
            removeFromIndex(quadruplet);
        }
        collectGarbage();
    }

    public int getScopeDepth() {
        return scopeDeclarations.size();
    }

    public boolean inMethodScope() {
        return Boolean.TRUE.equals(methodScopeBoundaries.peek());
    }

    /** End name lookup for a frame. Only explicit JajaCode pops remove its cells. */
    public void leaveStackFrame() {
        if (scopeDeclarations.isEmpty()) throw new MemoryException("No active stack frame");
        methodScopeBoundaries.pop();
        for (Quadruplet declaration : scopeDeclarations.pop()) removeFromIndex(declaration);
    }

    /**
     * Verifies if an identifier was declared in the current local scope level.
     */
    public boolean containsInCurrentScope(String id) {
        List<Quadruplet> declarations = scopeDeclarations.isEmpty()
                ? rootDeclarations
                : scopeDeclarations.peek();
        for (Quadruplet quadruplet : declarations) {
            if (quadruplet.getId().equals(id)) {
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
        pushQuadruplet(q);
    }

    public void push(Quadruplet q) {
        empiler(q);
    }

    /** Push a temporary on the same physical stack as named declarations. */
    public void pushOperand(Object value) {
        stack.addFirst(Quadruplet.operand(value));
    }

    /** IdentVal: bind the value at depth s, preserving every cell above it. */
    public void bindVariable(String id, Type type, int depth) {
        if (depth < 0 || depth >= stack.size()) throw new MemoryException("Invalid variable depth " + depth);
        Iterator<Quadruplet> it = stack.iterator();
        for (int i = 0; i < depth; i++) it.next();
        Quadruplet slot = it.next();
        if (!slot.isOperand()) throw new MemoryException("Expected a value at stack depth " + depth);
        if (!type.isCompatible(slot.getVal())) {
            throw new TypeMismatchException(id, type.name(), slot.getVal().getClass().getSimpleName());
        }
        if (containsInCurrentScope(id)) throw new AlreadyDeclaredException(id);
        Quadruplet[] above = new Quadruplet[depth];
        for (int i = 0; i < depth; i++) above[i] = stack.removeFirst();
        stack.removeFirst();
        pushQuadruplet(new Quadruplet(id, slot.getVal(), Nature.VAR, type));
        for (int i = depth - 1; i >= 0; i--) stack.addFirst(above[i]);
    }

    /**
     * Pops the top quadruplet from the memory stack.
     */
    public Quadruplet depiler() {
        if (stack.isEmpty()) {
            throw new MemoryException("Cannot pop from an empty memory stack");
        }
        return removeQuadruplet();
    }

    public Quadruplet pop() {
        return depiler();
    }

    /**
     * Swaps the top two quadruplets on the memory stack (q1 : q2 : m -&gt; q2 : q1 : m).
     */
    public void echanger() {
        if (stack.size() < 2) {
            throw new MemoryException("Cannot swap: stack must contain at least 2 elements");
        }
        Quadruplet top = stack.removeFirst();
        Quadruplet next = stack.removeFirst();
        stack.addFirst(top);
        stack.addFirst(next);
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
        return stack.peekFirst();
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
        scopeDeclarations.clear();
        methodScopeBoundaries.clear();
        rootDeclarations.clear();
        index.clear();
        outputLog.clear();
        heap.clear();
    }

    public List<Quadruplet> getStackSnapshot() {
        return Collections.unmodifiableList(new ArrayList<>(stack));
    }

    /** Captures the active stack, declaration scopes, and heap without exposing mutable cells. */
    public Snapshot snapshot() {
        List<QuadrupletSnapshot> stackView = stack.stream()
                .map(Memory::snapshotQuadruplet)
                .toList();
        List<List<QuadrupletSnapshot>> declarations = new ArrayList<>();
        for (List<Quadruplet> scope : scopeDeclarations) {
            declarations.add(scope.stream().map(Memory::snapshotQuadruplet).toList());
        }
        declarations.add(rootDeclarations.stream().map(Memory::snapshotQuadruplet).toList());
        return new Snapshot(stackView, declarations, heap.snapshot());
    }

    private static QuadrupletSnapshot snapshotQuadruplet(Quadruplet quadruplet) {
        Object value = quadruplet.getVal();
        String displayValue = quadruplet.getNature() == Nature.METH && !(value instanceof Integer)
                ? "<method>" : String.valueOf(value);
        return new QuadrupletSnapshot(quadruplet.getId(), displayValue,
                quadruplet.getNature(), quadruplet.getType());
    }

    public record QuadrupletSnapshot(String id, String value, Nature nature, Type type) { }

    /** Declaration scopes are ordered from innermost to outermost, with root declarations last. */
    public record Snapshot(
            List<QuadrupletSnapshot> stack,
            List<List<QuadrupletSnapshot>> declarationStack,
            List<Heap.BlockSnapshot> heap) {
        public Snapshot {
            stack = List.copyOf(stack);
            declarationStack = declarationStack.stream().map(List::copyOf).toList();
            heap = List.copyOf(heap);
        }

        public String toDisplayString() {
            StringBuilder result = new StringBuilder("Memory stack (top first):\n");
            stack.forEach(value -> result.append("  ").append(value).append('\n'));
            result.append("Declaration stack (current scope first):\n");
            for (int index = 0; index < declarationStack.size(); index++) {
                result.append("  scope ").append(index + 1).append(": ")
                        .append(declarationStack.get(index)).append('\n');
            }
            result.append("Heap:\n");
            if (heap.isEmpty()) result.append("  <empty>\n");
            heap.forEach(block -> result.append("  @").append(block.address())
                    .append(" = ").append(block.values()).append('\n'));
            return result.toString();
        }
    }

    /**
     * Internal helper to find the most recent Quadruplet matching id.
     */
    private Quadruplet findQuadruplet(String id) {
        Deque<Quadruplet> declarations = index.get(id);
        if (declarations == null) return null;

        Iterator<List<Quadruplet>> scopeIterator = scopeDeclarations.iterator();
        Iterator<Boolean> boundaryIterator = methodScopeBoundaries.iterator();
        while (scopeIterator.hasNext()) {
            List<Quadruplet> scope = scopeIterator.next();
            boolean methodBoundary = boundaryIterator.next();
            for (int index = scope.size() - 1; index >= 0; index--) {
                Quadruplet quadruplet = scope.get(index);
                if (quadruplet.getId().equals(id)) return quadruplet;
            }
            if (methodBoundary) break;
        }

        for (int index = rootDeclarations.size() - 1; index >= 0; index--) {
            Quadruplet quadruplet = rootDeclarations.get(index);
            if (quadruplet.getId().equals(id)) return quadruplet;
        }
        return null;
    }

    private void pushQuadruplet(Quadruplet quadruplet) {
        stack.addFirst(quadruplet);
        if (quadruplet.isOperand()) return;
        index.computeIfAbsent(quadruplet.getId(), ignored -> new ArrayDeque<>()).addFirst(quadruplet);
        if (scopeDeclarations.isEmpty()) {
            rootDeclarations.add(quadruplet);
        } else {
            scopeDeclarations.peek().add(quadruplet);
        }
    }

    private Quadruplet removeQuadruplet() {
        Quadruplet quadruplet = stack.removeFirst();
        if (quadruplet.isOperand()) return quadruplet;
        removeFromIndex(quadruplet);
        removeFromScopeDeclarations(quadruplet);
        return quadruplet;
    }

    private void removeFromIndex(Quadruplet quadruplet) {
        Deque<Quadruplet> declarations = index.get(quadruplet.getId());
        if (declarations == null) {
            return;
        }
        Iterator<Quadruplet> iterator = declarations.iterator();
        while (iterator.hasNext()) {
            if (iterator.next() == quadruplet) {
                iterator.remove();
                break;
            }
        }
        if (declarations.isEmpty()) {
            index.remove(quadruplet.getId());
        }
    }

    private void removeFromStack(Quadruplet target) {
        Iterator<Quadruplet> iterator = stack.iterator();
        while (iterator.hasNext()) {
            if (iterator.next() == target) {
                iterator.remove();
                return;
            }
        }
    }

    private void removeFromScopeDeclarations(Quadruplet target) {
        if (removeByIdentity(rootDeclarations, target)) return;
        for (List<Quadruplet> declarations : scopeDeclarations) {
            if (removeByIdentity(declarations, target)) return;
        }
    }

    private static boolean removeByIdentity(List<Quadruplet> declarations, Quadruplet target) {
        Iterator<Quadruplet> iterator = declarations.iterator();
        while (iterator.hasNext()) {
            if (iterator.next() == target) {
                iterator.remove();
                return true;
            }
        }
        return false;
    }

    /** Frees heap blocks that are no longer referenced by active array quadruplets. */
    public int collectGarbage() {
        Set<Integer> liveAddresses = new HashSet<>();
        for (Quadruplet quadruplet : stack) {
            if (quadruplet.getNature() == Nature.TAB && quadruplet.getVal() instanceof Integer address) {
                liveAddresses.add(address);
            } else if (quadruplet.getVal() instanceof ArrayReference reference) {
                liveAddresses.add(reference.address());
            }
        }
        return heap.sweep(liveAddresses);
    }

    public String dump() {
        StringBuilder dump = new StringBuilder("MEMORY\n");
        for (Quadruplet quadruplet : stack) {
            dump.append("  ").append(quadruplet).append('\n');
        }
        dump.append(heap.dump());
        return dump.toString();
    }

    private Quadruplet findArray(String id) {
        Quadruplet quad = findQuadruplet(id);
        if (quad == null) {
            throw new UndeclaredVariableException(id);
        }
        if (quad.getNature() != Nature.TAB) {
            throw new MemoryException("Identifier '" + id + "' is not an array");
        }
        return quad;
    }

    private int arrayAddress(Quadruplet array) {
        if (!(array.getVal() instanceof Integer address)) {
            throw new MemoryException("Array '" + array.getId() + "' has an invalid heap address");
        }
        return address;
    }

    private void validateIdentifier(String id, String kind) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException(kind + " identifier cannot be null or empty");
        }
    }

    @Override
    public String toString() {
        return "Memory{" + "depth=" + scopeDeclarations.size() + ", stack=" + stack + '}';
    }
}
