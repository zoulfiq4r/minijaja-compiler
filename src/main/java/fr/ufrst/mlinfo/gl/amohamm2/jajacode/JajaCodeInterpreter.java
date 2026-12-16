package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeInstruction.Opcode;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Memory;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Nature;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Quadruplet;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Type;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.function.Consumer;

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
        private Memory.Snapshot endOfMain;
        private final Map<String, JajaCodeProgram.ClassDefinition> loadedClasses = new HashMap<>();
        private final List<JajaCodeInstruction> instructions;
        private int pc;
        private boolean completed;
        private boolean mainScopeActive;

        private DebugSession(JajaCodeProgram program, Consumer<String> outputListener) {
            this.program = Objects.requireNonNull(program, "program");
            this.outputListener = outputListener;
            instructions = program.instructions();
            // Check even the branches that the current input will never take.
            for (JajaCodeInstruction instruction : instructions) {
                if (instruction.opcode() == Opcode.GOTO || instruction.opcode() == Opcode.IF) {
                    address(instruction.operand(), instructions.size(), instruction.opcode());
                }
            }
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
            List<String> values = memory.getStackSnapshot().stream().filter(Quadruplet::isOperand)
                    .map(q -> String.valueOf(q.getVal())).toList();
            return new DebugSnapshot(pc + 1, next, completed, values, output.toString(), memory.snapshot());
        }

        /** Final user-visible values before the program removes its declarations. */
        public Memory.Snapshot programMemory() {
            return endOfMain != null ? endOfMain : memory.snapshot();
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

            if (!mainScopeActive && pc + 1 == program.mainEntryAddress()) {
                memory.pushScope();
                mainScopeActive = true;
            }
            if (pc + 1 == program.mainCleanupAddress()) {
                // Capture source-level state before push(0) and the explicit removals.
                endOfMain = memory.snapshot();
            }

            JajaCodeInstruction instruction = instructions.get(pc);
            Opcode opcode = instruction.opcode();
            List<Object> operands = instruction.operands();
            int next = pc + 1;
            switch (opcode) {
                case INIT -> {
                    memory.clear();
                    mainScopeActive = false;
                    endOfMain = null;
                }
                case NOP -> { }
                case PUSH -> memory.pushOperand(instruction.operand());
                case POP -> {
                    requireDepth(memory, 1, opcode);
                    Quadruplet removed = memory.pop();
                    if (removed.getNature() == Nature.TAB || removed.getVal() instanceof Memory.ArrayReference) {
                        memory.collectGarbage();
                    }
                }
                case SWAP -> {
                    requireDepth(memory, 2, opcode);
                    memory.swap();
                }
                case NEW -> declare(operands);
                case NEWARRAY -> {
                    int length = integer(pop(memory, opcode), opcode);
                    memory.declTab((String) operands.getFirst(), length, (Type) operands.get(1));
                }
                case LOAD -> {
                    String name = (String) operands.getFirst();
                    memory.pushOperand(switch (memory.getNature(name)) {
                        case METH -> throw typeError(opcode, "a variable or constant");
                        case TAB -> memory.loadArrayReference(name);
                        default -> memory.getVal(name);
                    });
                }
                case ALOAD -> {
                    int index = integer(pop(memory, opcode), opcode);
                    memory.pushOperand(memory.getArrayElement((String) operands.getFirst(), index));
                }
                case STORE -> {
                    String target = (String) operands.getFirst();
                    Object value = pop(memory, opcode);
                    switch (memory.getNature(target)) {
                        case TAB -> {
                            if (!(value instanceof Memory.ArrayReference ref)) {
                                throw typeError(opcode, "an array reference");
                            }
                            memory.storeArrayReference(target, ref);
                        }
                        case METH -> throw typeError(opcode, "a writable identifier");
                        default -> memory.affecterVal(target, value);
                    }
                }
                case ASTORE -> {
                    Object value = pop(memory, opcode);
                    int index = integer(pop(memory, opcode), opcode);
                    memory.setArrayElement((String) operands.getFirst(), index, value);
                }
                case INC -> {
                    String name = (String) operands.getFirst();
                    int delta = integer(pop(memory, opcode), opcode);
                    if (memory.getNature(name) != Nature.VAR) throw typeError(opcode, "an integer variable");
                    memory.affecterVal(name, integer(memory.getVal(name), opcode) + delta);
                }
                case AINC -> {
                    String name = (String) operands.getFirst();
                    int delta = integer(pop(memory, opcode), opcode);
                    int index = integer(pop(memory, opcode), opcode);
                    memory.setArrayElement(name, index,
                            integer(memory.getArrayElement(name, index), opcode) + delta);
                }
                case LENGTH -> memory.pushOperand(memory.arrayLength((String) operands.getFirst()));
                case INVOKE -> {
                    String name = (String) operands.getFirst();
                    next = address(memory.getMethod(name), instructions.size(), opcode) - 1;
                    // Addresses in JajaCode are one-based, pc is zero-based.
                    memory.pushOperand(pc + 2);
                    memory.pushMethodScope();
                }
                case RETURN -> {
                    if (!memory.inMethodScope()) throw new IllegalStateException("JajaCode return outside a method");
                    next = address(pop(memory, opcode), instructions.size(), opcode) - 1;
                    memory.leaveStackFrame();
                }
                case WRITE -> appendOutput(String.valueOf(pop(memory, opcode)));
                case WRITELN -> appendOutput(String.valueOf(pop(memory, opcode)) + System.lineSeparator());
                case GOTO -> next = address(operands.getFirst(), instructions.size(), opcode) - 1;
                case IF -> {
                    if (bool(pop(memory, opcode), opcode)) {
                        next = address(operands.getFirst(), instructions.size(), opcode) - 1;
                    }
                }
                case ADD -> binaryInteger(memory, opcode, (left, right) -> left + right);
                case SUB -> binaryInteger(memory, opcode, (left, right) -> left - right);
                case MUL -> binaryInteger(memory, opcode, (left, right) -> left * right);
                case DIV -> divide(memory);
                case NEG -> memory.pushOperand(-integer(pop(memory, opcode), opcode));
                case NOT -> memory.pushOperand(!bool(pop(memory, opcode), opcode));
                case CMP -> compare(memory, opcode);
                case SUP -> binaryInteger(memory, opcode, (left, right) -> left > right);
                case AND -> binaryBoolean(memory, opcode, (left, right) -> left && right);
                case OR -> binaryBoolean(memory, opcode, (left, right) -> left || right);
                case JCSTOP -> {
                    if (memory.inMethodScope()) throw new IllegalStateException("JajaCode stopped while a method was active");
                    if (mainScopeActive && memory.isEmpty()) memory.leaveStackFrame();
                    completed = true;
                    return;
                }
            }
            pc = next;
            if (pc >= instructions.size()) completed = true;
        }

        private void declare(List<Object> operands) {
            String name = (String) operands.getFirst();
            Type type = (Type) operands.get(1);
            int depth = (Integer) operands.get(3);
            switch ((Nature) operands.get(2)) {
                case VAR -> memory.bindVariable(name, type, depth);
                case CST -> memory.declCst(name, pop(memory, Opcode.NEW), type);
                case METH -> memory.declMeth(name, address(pop(memory, Opcode.NEW), instructions.size(), Opcode.NEW), type);
                default -> throw typeError(Opcode.NEW, "var, cst or meth");
            }
        }

        private void appendOutput(String chunk) {
            output.append(chunk);
            // Only a streaming client has already received the earlier output.
            if (outputListener != null) {
                if (output.length() > MAX_CAPTURED_OUTPUT_CHARS) {
                    output.delete(0, output.length() - MAX_CAPTURED_OUTPUT_CHARS);
                }
                outputListener.accept(chunk);
            }
        }

        String outputSoFar() {
            return output.toString();
        }

        public Object result() {
            if (!completed) throw new IllegalStateException("JajaCode execution has not completed");
            if (program.kind() == JajaCodeProgram.Kind.PROGRAM) {
                if (!memory.isEmpty()) {
                    throw new IllegalStateException("A complete JajaCode program left values on the operand stack: "
                            + memory.getStackSnapshot());
                }
                return output.toString();
            }
            if (memory.size() != 1 || !memory.peek().isOperand()) {
                throw new IllegalStateException("JajaCode must leave exactly one result on the stack; found "
                        + memory.size());
            }
            return memory.peek().getVal();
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

    private static int address(Object value, int instructionCount, Opcode opcode) {
        int address = integer(value, opcode);
        if (address < 1 || address > instructionCount) {
            throw new IllegalArgumentException("JajaCode '" + opcode.mnemonic() + "' has invalid address " + address);
        }
        return address;
    }

    private static void divide(Memory memory) {
        int right = integer(pop(memory, Opcode.DIV), Opcode.DIV);
        int left = integer(pop(memory, Opcode.DIV), Opcode.DIV);
        if (right == 0) throw new ArithmeticException("Division by zero error");
        memory.pushOperand(left / right);
    }

    private static void compare(Memory memory, Opcode opcode) {
        Object right = pop(memory, opcode);
        Object left = pop(memory, opcode);
        if (left instanceof Integer leftInteger && right instanceof Integer rightInteger) memory.pushOperand(leftInteger.equals(rightInteger));
        else if (left instanceof Boolean leftBoolean && right instanceof Boolean rightBoolean) memory.pushOperand(leftBoolean.equals(rightBoolean));
        else throw typeError(opcode, "two values of the same scalar type");
    }

    private static void binaryInteger(Memory memory, Opcode opcode, IntOperation operation) {
        int right = integer(pop(memory, opcode), opcode);
        int left = integer(pop(memory, opcode), opcode);
        memory.pushOperand(operation.apply(left, right));
    }

    private static void binaryBoolean(Memory memory, Opcode opcode, BoolOperation operation) {
        boolean right = bool(pop(memory, opcode), opcode);
        boolean left = bool(pop(memory, opcode), opcode);
        memory.pushOperand(operation.apply(left, right));
    }

    private static void requireDepth(Memory memory, int count, Opcode opcode) {
        if (memory.size() < count) {
            throw new IllegalStateException("JajaCode stack underflow at '" + opcode.mnemonic() + "'");
        }
    }

    private static Object pop(Memory memory, Opcode opcode) {
        requireDepth(memory, 1, opcode);
        if (!memory.peek().isOperand()) throw typeError(opcode, "a value on top of the stack");
        return memory.pop().getVal();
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

    @FunctionalInterface private interface IntOperation { Object apply(int left, int right); }
    @FunctionalInterface private interface BoolOperation { boolean apply(boolean left, boolean right); }
}
