package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeInstruction.Opcode;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Memory;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Nature;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Type;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.function.Consumer;

import static fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeInstruction.Opcode;

/** Executes expression and complete-program JajaCode using the MiniJaja memory model. */
public final class JajaCodeInterpreter {
    private static final int MAX_CAPTURED_OUTPUT_CHARS = 1_000_000;

    public Object execute(JajaCodeProgram program) {
        DebugSession session = startDebug(program);
        session.runToCompletion();
        return session.result();
    }

    public DebugSession startDebug(JajaCodeProgram program) {
        return startDebug(program, null);
    }

    public DebugSession startDebug(JajaCodeProgram program, Consumer<String> outputListener) {
        return new DebugSession(program, outputListener);
    }

    /** Mutable execution state that can be advanced one JajaCode instruction at a time. */
    public final class DebugSession {
        private final JajaCodeProgram program;
        private final Memory memory = new Memory();
        private final StringBuilder output = new StringBuilder();
        private final Consumer<String> outputListener;
        private final Deque<Object> stack = new ArrayDeque<>();
        private final Deque<CallFrame> calls = new ArrayDeque<>();
        private final Map<String, MethodEntry> methods = new HashMap<>();
        private final Map<String, JajaCodeProgram.ClassDefinition> loadedClasses = new HashMap<>();
        private final List<JajaCodeInstruction> instructions;
        private int pc;
        private boolean completed;
        private boolean mainScopeActive;
        private boolean memoryCleanupPending;

        private DebugSession(JajaCodeProgram program, Consumer<String> outputListener) {
            this.program = Objects.requireNonNull(program, "program");
            this.outputListener = outputListener == null ? ignored -> { } : outputListener;
            instructions = program.instructions();
            for (JajaCodeProgram.ClassDefinition definition : program.classes()) {
                if (loadedClasses.putIfAbsent(definition.name(), definition) != null) {
                    throw new IllegalArgumentException("Duplicate JajaCode class: " + definition.name());
                }
            }
            completed = instructions.isEmpty();
        }

        public List<JajaCodeProgram.ClassDefinition> loadedClasses() {
            return List.copyOf(loadedClasses.values());
        }

        public boolean isCompleted() {
            return completed;
        }

        /** Returns the next instruction address, one-based, or the end position. */
        public int nextInstructionNumber() {
            return pc + 1;
        }

        public DebugSnapshot snapshot() {
            JajaCodeInstruction next = pc < instructions.size() ? instructions.get(pc) : null;
            return new DebugSnapshot(pc + 1, next, completed,
                    stack.stream().map(String::valueOf).toList(), output.toString(), memory.snapshot());
        }

        public DebugSnapshot step() {
            executeInstruction();
            return snapshot();
        }

        /** Runs without allocating a debug snapshot for every instruction. */
        public void runToCompletion() {
            while (!completed) executeInstruction();
        }

        private void executeInstruction() {
            if (completed) return;
            if (Thread.currentThread().isInterrupted()) {
                throw new CancellationException("JajaCode execution interrupted.");
            }

            if (!mainScopeActive && program.mainEntryAddress() > 0
                    && pc == program.mainEntryAddress() - 1) {
                memory.pushScope();
                mainScopeActive = true;
            }

            JajaCodeInstruction instruction = instructions.get(pc);
            Opcode opcode = instruction.opcode();
            List<Object> operands = instruction.operands();
            switch (opcode) {
                case INIT -> {
                    memory.clear();
                    stack.clear();
                    calls.clear();
                    methods.clear();
                    mainScopeActive = false;
                    memoryCleanupPending = false;
                    pc++;
                }
                case NOP -> pc++;
                case PUSH -> {
                    stack.push(instruction.operand());
                    pc++;
                }
                case POP -> {
                    System.err.println("TRACE pop pc=" + (pc + 1) + " pending=" + memoryCleanupPending + " values=" + stack);
                    if (memoryCleanupPending) {
                        if (memory.getStackSnapshot().isEmpty()) {
                            throw new IllegalStateException("JajaCode cleanup pop found no declaration");
                        }
                        memory.pop();
                        memory.collectGarbage();
                        memoryCleanupPending = false;
                    } else {
                        pop(stack, opcode);
                    }
                    pc++;
                }
                case SWAP -> {
                    boolean returnSwap = pc + 1 < instructions.size()
                            && instructions.get(pc + 1).opcode() == Opcode.RETURN
                            && !calls.isEmpty();
                    // The PDF's swap exchanges the top value with the declaration
                    // being removed. Values are held in a separate operand stack here,
                    // so retain that value and let the following pop remove the declaration.
                    memoryCleanupPending = !returnSwap;
                    pc++;
                }
                case NEW -> {
                    declare(memory, methods, operands);
                    pc++;
                }
                case NEWARRAY -> {
                    int length = integer(pop(stack, opcode), opcode);
                    memory.declTab((String) operands.get(0), length, (Type) operands.get(1));
                    pc++;
                }
                case LOAD -> {
                    String name = (String) operands.getFirst();
                    Nature nature = memory.getNature(name);
                    if (nature == Nature.TAB || nature == Nature.METH) {
                        throw new IllegalArgumentException("JajaCode load requires a scalar identifier: " + name);
                    }
                    stack.push(memory.getVal(name));
                    pc++;
                }
                case ALOAD -> {
                    int index = integer(pop(stack, opcode), opcode);
                    stack.push(memory.getArrayElement((String) operands.getFirst(), index));
                    pc++;
                }
                case STORE -> {
                    String target = (String) operands.getFirst();
                    Object value = pop(stack, opcode);
                    if (memory.getNature(target) == Nature.TAB) {
                        memory.assignArrayReferenceAddress(target, integer(value, opcode));
                    } else {
                        memory.affecterVal(target, value);
                    }
                    pc++;
                }
                case ASTORE -> {
                    Object value = pop(stack, opcode);
                    int index = integer(pop(stack, opcode), opcode);
                    memory.setArrayElement((String) operands.getFirst(), index, value);
                    pc++;
                }
                case INC -> {
                    String name = (String) operands.getFirst();
                    int delta = integer(pop(stack, opcode), opcode);
                    memory.affecterVal(name, integer(memory.getVal(name), opcode) + delta);
                    pc++;
                }
                case AINC -> {
                    String name = (String) operands.getFirst();
                    int delta = integer(pop(stack, opcode), opcode);
                    int index = integer(pop(stack, opcode), opcode);
                    memory.setArrayElement(name, index,
                            integer(memory.getArrayElement(name, index), opcode) + delta);
                    pc++;
                }
                case LENGTH -> {
                    stack.push(memory.arrayLength((String) operands.getFirst()));
                    pc++;
                }
                case INVOKE -> {
                    String name = (String) operands.getFirst();
                    MethodEntry entry = methods.get(name);
                    if (entry == null) throw new IllegalArgumentException("Unknown JajaCode method: " + name);
                    calls.push(new CallFrame(pc + 1, entry.returnType));
                    memory.pushMethodScope();
                    pc = entry.address - 1;
                }
                case RETURN -> {
                    System.err.println("TRACE return pc=" + (pc + 1) + " type=" + (calls.peek() == null ? null : calls.peek().returnType) + " values=" + stack);
                    if (calls.isEmpty()) throw new IllegalStateException("JajaCode return outside a method");
                    CallFrame frame = calls.pop();
                    Object result = frame.returnType == Type.VOID
                            ? (stack.peek() instanceof Integer value && value == 0 ? pop(stack, opcode) : null)
                            : pop(stack, opcode);
                    memory.popScope();
                    if (result != null) stack.push(result);
                    pc = frame.returnPc;
                }
                case WRITE -> {
                    appendOutput(String.valueOf(pop(stack, opcode)));
                    pc++;
                }
                case WRITELN -> {
                    appendOutput(String.valueOf(pop(stack, opcode)) + System.lineSeparator());
                    pc++;
                }
                case GOTO -> pc = address(operands.getFirst(), instructions.size(), opcode) - 1;
                case IF -> {
                    boolean condition = bool(pop(stack, opcode), opcode);
                    pc = condition ? address(operands.getFirst(), instructions.size(), opcode) - 1 : pc + 1;
                }
                case ADD -> { binaryInteger(stack, opcode, (left, right) -> left + right); pc++; }
                case SUB -> { binaryInteger(stack, opcode, (left, right) -> left - right); pc++; }
                case MUL -> { binaryInteger(stack, opcode, (left, right) -> left * right); pc++; }
                case DIV -> { divide(stack); pc++; }
                case NEG -> { stack.push(-integer(pop(stack, opcode), opcode)); pc++; }
                case NOT -> { stack.push(!bool(pop(stack, opcode), opcode)); pc++; }
                case CMP -> { compare(stack, opcode); pc++; }
                case SUP -> { binaryInteger(stack, opcode, (left, right) -> left > right); pc++; }
                case AND -> { binaryBoolean(stack, opcode, (left, right) -> left && right); pc++; }
                case OR -> { binaryBoolean(stack, opcode, (left, right) -> left || right); pc++; }
                case JCSTOP -> {
                    System.err.println("TRACE stop values=" + stack + " pending=" + memoryCleanupPending);
                    if (!calls.isEmpty()) throw new IllegalStateException("JajaCode stopped while a method was active");
                    if (mainScopeActive) {
                        memory.popScope();
                        mainScopeActive = false;
                    }
                    memory.collectGarbage();
                    completed = true;
                }
            }
            if (pc >= instructions.size()) completed = true;
        }

        private void appendOutput(String chunk) {
            output.append(chunk);
            if (output.length() > MAX_CAPTURED_OUTPUT_CHARS) {
                output.delete(0, output.length() - MAX_CAPTURED_OUTPUT_CHARS);
            }
            outputListener.accept(chunk);
        }

        public Object result() {
            if (!completed) throw new IllegalStateException("JajaCode execution has not completed");
            if (program.kind() == JajaCodeProgram.Kind.PROGRAM) {
                if (!stack.isEmpty()) {
                    throw new IllegalStateException("A complete JajaCode program left values on the operand stack: "
                            + stack);
                }
                return output.toString();
            }
            if (stack.size() != 1) {
                throw new IllegalStateException("JajaCode must leave exactly one result on the stack; found "
                        + stack.size());
            }
            return stack.peek();
        }
    }

    public record DebugSnapshot(
            int instructionNumber,
            JajaCodeInstruction instruction,
            boolean completed,
            List<String> operandStack,
            String output,
            Memory.Snapshot memory) {
        public DebugSnapshot {
            operandStack = List.copyOf(operandStack);
        }
    }

    private static void declare(Memory memory, Map<String, MethodEntry> methods, List<Object> operands) {
        String name = (String) operands.get(0);
        Type type = (Type) operands.get(1);
        Nature nature = (Nature) operands.get(2);
        Object value = operands.get(3);
        switch (nature) {
            case VAR -> memory.declVar(name, value, type);
            case CST -> memory.declCst(name, value, type);
            case VCST -> memory.declCst(name, null, type);
            case METH -> {
                int address = (Integer) value;
                MethodEntry entry = new MethodEntry(address, type);
                methods.put(name, entry);
                memory.declMeth(name, entry, type);
            }
            case TAB -> throw new IllegalArgumentException("Use newarray to declare an array");
        }
    }

    private static int address(Object value, int instructionCount, Opcode opcode) {
        int address = (Integer) value;
        if (address < 1 || address > instructionCount) {
            throw new IllegalArgumentException("JajaCode '" + opcode.mnemonic() + "' has invalid address " + address);
        }
        return address;
    }

    private static void divide(Deque<Object> stack) {
        int right = integer(pop(stack, Opcode.DIV), Opcode.DIV);
        int left = integer(pop(stack, Opcode.DIV), Opcode.DIV);
        if (right == 0) throw new ArithmeticException("Division by zero");
        stack.push(left / right);
    }

    private static void compare(Deque<Object> stack, Opcode opcode) {
        Object right = pop(stack, opcode);
        Object left = pop(stack, opcode);
        if (left instanceof Integer leftInteger && right instanceof Integer rightInteger) stack.push(leftInteger.equals(rightInteger));
        else if (left instanceof Boolean leftBoolean && right instanceof Boolean rightBoolean) stack.push(leftBoolean.equals(rightBoolean));
        else throw typeError(opcode, "two values of the same scalar type");
    }

    private static void binaryInteger(Deque<Object> stack, Opcode opcode, IntOperation operation) {
        int right = integer(pop(stack, opcode), opcode);
        int left = integer(pop(stack, opcode), opcode);
        stack.push(operation.apply(left, right));
    }

    private static void binaryBoolean(Deque<Object> stack, Opcode opcode, BoolOperation operation) {
        boolean right = bool(pop(stack, opcode), opcode);
        boolean left = bool(pop(stack, opcode), opcode);
        stack.push(operation.apply(left, right));
    }

    private static Object pop(Deque<Object> stack, Opcode opcode) {
        if (stack.isEmpty()) throw new IllegalStateException("JajaCode stack underflow at '" + opcode.mnemonic() + "'");
        return stack.pop();
    }

    private static int integer(Object value, Opcode opcode) {
        if (value instanceof Integer integer) return integer;
        throw typeError(opcode, "integer operands");
    }

    private static boolean bool(Object value, Opcode opcode) {
        if (value instanceof Boolean booleanValue) return booleanValue;
        throw typeError(opcode, "boolean operands");
    }

    private static IllegalArgumentException typeError(Opcode opcode, String expected) {
        return new IllegalArgumentException("JajaCode '" + opcode.mnemonic() + "' requires " + expected);
    }

    private record MethodEntry(int address, Type returnType) { }
    private record CallFrame(int returnPc, Type returnType) { }
    @FunctionalInterface private interface IntOperation { Object apply(int left, int right); }
    @FunctionalInterface private interface BoolOperation { boolean apply(boolean left, boolean right); }
}
