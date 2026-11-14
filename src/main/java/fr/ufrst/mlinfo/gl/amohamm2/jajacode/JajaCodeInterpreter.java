package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import fr.ufrst.mlinfo.gl.amohamm2.memory.Memory;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Nature;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Quadruplet;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Type;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import static fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeInstruction.Opcode;

/** Executes JajaCode on the project's stack-and-heap memory model. */
public final class JajaCodeInterpreter {
    private static final String STACK_VALUE_PREFIX = "$jajacode$";

    /**
     * Executes a value-producing program and returns its single stack result.
     * This preserves the expression API used by the original implementation.
     */
    public Object execute(JajaCodeProgram program) {
        RunState state = run(program);
        List<Quadruplet> stack = state.memory.getStackSnapshot();
        if (stack.size() != 1 || !isStackValue(stack.getFirst())) {
            throw new IllegalStateException(
                    "JajaCode expression must leave exactly one result on the stack; found "
                            + stack.size());
        }
        return stack.getFirst().getVal();
    }

    /** Executes a complete program and returns the text produced by write/writeln. */
    public String executeProgram(JajaCodeProgram program) {
        return run(program).output.toString();
    }

    private static RunState run(JajaCodeProgram program) {
        if (program == null) throw new IllegalArgumentException("JajaCode program cannot be null");
        Memory memory = new Memory();
        StringBuilder output = new StringBuilder();
        Deque<CallFrame> calls = new ArrayDeque<>();
        List<JajaCodeInstruction> instructions = program.instructions();
        int nextStackValueId = 0;
        int pc = 0;
        boolean halted = false;

        while (pc < instructions.size() && !halted) {
            JajaCodeInstruction instruction = instructions.get(pc);
            Opcode opcode = instruction.opcode();
            int nextPc = pc + 1;
            switch (opcode) {
                case INIT -> {
                    memory.clear();
                    calls.clear();
                }
                case SWAP -> memory.echanger();
                case NEW -> declare(memory, (JajaCodeInstruction.Declaration) instruction.operand());
                case NEW_ARRAY -> {
                    JajaCodeInstruction.ArrayDeclaration declaration =
                            (JajaCodeInstruction.ArrayDeclaration) instruction.operand();
                    int length = integer(popValue(memory, opcode), opcode);
                    memory.declTab(declaration.name(), length, declaration.elementType());
                }
                case INVOKE -> {
                    String name = (String) instruction.operand();
                    Object address = memory.getVal(name);
                    if (!(address instanceof Integer methodAddress)) {
                        throw new IllegalStateException(
                                "Method '" + name + "' has no valid JajaCode address");
                    }
                    calls.push(new CallFrame(nextPc, memory.getType(name)));
                    memory.pushScope();
                    nextPc = instructionIndex(methodAddress, instructions.size());
                }
                case RETURN -> {
                    if (calls.isEmpty()) {
                        throw new IllegalStateException("return executed outside a method call");
                    }
                    CallFrame frame = calls.pop();
                    Object result = frame.returnType == Type.VOID
                            ? null
                            : popValue(memory, opcode);
                    memory.popScope();
                    if (frame.returnType != Type.VOID) {
                        nextStackValueId = pushValue(memory, result, nextStackValueId);
                    }
                    nextPc = frame.returnAddress;
                }
                case WRITE -> output.append(popValue(memory, opcode));
                case WRITELN -> output.append(popValue(memory, opcode))
                        .append(System.lineSeparator());
                case PUSH -> nextStackValueId = pushValue(
                        memory, instruction.operand(), nextStackValueId);
                case POP -> popAny(memory, opcode);
                case LOAD -> {
                    String name = (String) instruction.operand();
                    Nature nature = memory.getNature(name);
                    if (nature == Nature.METH || nature == Nature.TAB) {
                        throw new IllegalArgumentException(
                                "load requires a scalar variable; '" + name + "' is not scalar");
                    }
                    nextStackValueId = pushValue(memory, memory.getVal(name), nextStackValueId);
                }
                case ALOAD -> {
                    String name = (String) instruction.operand();
                    int index = integer(popValue(memory, opcode), opcode);
                    nextStackValueId = pushValue(memory, memory.getArrayElement(name, index), nextStackValueId);
                }
                case STORE -> {
                    Object value = popValue(memory, opcode);
                    memory.affecterVal((String) instruction.operand(), value);
                }
                case ASTORE -> {
                    Object value = popValue(memory, opcode);
                    int index = integer(popValue(memory, opcode), opcode);
                    memory.setArrayElement((String) instruction.operand(), index, value);
                }
                case GOTO -> nextPc = instructionIndex((Integer) instruction.operand(), instructions.size());
                case IF -> {
                    boolean condition = bool(popValue(memory, opcode), opcode);
                    if (condition) {
                        nextPc = instructionIndex((Integer) instruction.operand(), instructions.size());
                    }
                }
                case INC -> {
                    String name = (String) instruction.operand();
                    int value = integer(memory.getVal(name), opcode);
                    memory.affecterVal(name, value + 1);
                }
                case AINC -> {
                    String name = (String) instruction.operand();
                    int increment = integer(popValue(memory, opcode), opcode);
                    int index = integer(popValue(memory, opcode), opcode);
                    int value = integer(memory.getArrayElement(name, index), opcode);
                    memory.setArrayElement(name, index, value + increment);
                }
                case LENGTH -> nextStackValueId = pushValue(
                        memory, memory.arrayLength((String) instruction.operand()), nextStackValueId);
                case ADD -> nextStackValueId = binaryInteger(memory, opcode, nextStackValueId,
                        (left, right) -> left + right);
                case SUB -> nextStackValueId = binaryInteger(memory, opcode, nextStackValueId,
                        (left, right) -> left - right);
                case MUL -> nextStackValueId = binaryInteger(memory, opcode, nextStackValueId,
                        (left, right) -> left * right);
                case DIV -> {
                    int right = integer(popValue(memory, opcode), opcode);
                    int left = integer(popValue(memory, opcode), opcode);
                    if (right == 0) throw new ArithmeticException("Division by zero");
                    nextStackValueId = pushValue(memory, left / right, nextStackValueId);
                }
                case NEG -> nextStackValueId = pushValue(
                        memory, -integer(popValue(memory, opcode), opcode), nextStackValueId);
                case NOT -> nextStackValueId = pushValue(
                        memory, !bool(popValue(memory, opcode), opcode), nextStackValueId);
                case CMP -> {
                    Object right = popValue(memory, opcode);
                    Object left = popValue(memory, opcode);
                    if (!left.getClass().equals(right.getClass())
                            || !(left instanceof Integer || left instanceof Boolean)) {
                        throw typeError(opcode, "two values of the same scalar type");
                    }
                    nextStackValueId = pushValue(memory, left.equals(right), nextStackValueId);
                }
                case SUP -> nextStackValueId = binaryInteger(memory, opcode, nextStackValueId,
                        (left, right) -> left > right);
                case AND -> nextStackValueId = binaryBoolean(memory, opcode, nextStackValueId,
                        (left, right) -> left && right);
                case OR -> nextStackValueId = binaryBoolean(memory, opcode, nextStackValueId,
                        (left, right) -> left || right);
                case NOP -> { }
                case JCSTOP -> halted = true;
            }
            pc = nextPc;
        }
        return new RunState(memory, output);
    }

    private static void declare(Memory memory, JajaCodeInstruction.Declaration declaration) {
        Object value = declaration.initialized()
                ? popValue(memory, Opcode.NEW)
                : null;
        switch (declaration.nature()) {
            case VAR -> memory.declVar(declaration.name(), value, declaration.type());
            case CST -> memory.declCst(declaration.name(), value, declaration.type());
            case VCST -> memory.declCst(declaration.name(), null, declaration.type());
            case METH -> {
                if (!(value instanceof Integer)) {
                    throw new IllegalArgumentException("A method declaration needs an integer address");
                }
                memory.declMeth(declaration.name(), value, declaration.type());
            }
            case TAB -> throw new IllegalArgumentException("Arrays use newarray");
        }
    }

    private static int binaryInteger(
            Memory memory, Opcode opcode, int nextStackValueId, IntOperation operation) {
        int right = integer(popValue(memory, opcode), opcode);
        int left = integer(popValue(memory, opcode), opcode);
        return pushValue(memory, operation.apply(left, right), nextStackValueId);
    }

    private static int binaryBoolean(
            Memory memory, Opcode opcode, int nextStackValueId, BoolOperation operation) {
        boolean right = bool(popValue(memory, opcode), opcode);
        boolean left = bool(popValue(memory, opcode), opcode);
        return pushValue(memory, operation.apply(left, right), nextStackValueId);
    }

    private static int pushValue(Memory memory, Object value, int nextStackValueId) {
        Type type = value instanceof Integer ? Type.INT
                : value instanceof Boolean ? Type.BOOLEAN : Type.OMEGA;
        memory.empiler(new Quadruplet(
                STACK_VALUE_PREFIX + nextStackValueId, value, Nature.VAR, type));
        return nextStackValueId + 1;
    }

    private static Object popValue(Memory memory, Opcode opcode) {
        if (memory.isEmpty()) {
            throw new IllegalStateException("JajaCode stack underflow at '" + opcode.mnemonic() + "'");
        }
        Quadruplet value = memory.sommet();
        if (!isStackValue(value)) {
            throw new IllegalStateException(
                    "JajaCode '" + opcode.mnemonic() + "' expected a value at the top of memory");
        }
        return memory.depiler().getVal();
    }

    private static void popAny(Memory memory, Opcode opcode) {
        if (memory.isEmpty()) {
            throw new IllegalStateException("JajaCode stack underflow at '" + opcode.mnemonic() + "'");
        }
        memory.depiler();
    }

    private static boolean isStackValue(Quadruplet value) {
        return value.getId().startsWith(STACK_VALUE_PREFIX);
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
        return new IllegalArgumentException(
                "JajaCode '" + opcode.mnemonic() + "' requires " + expected);
    }

    private static int instructionIndex(int address, int instructionCount) {
        if (address < 1 || address > instructionCount + 1) {
            throw new IllegalArgumentException("Invalid JajaCode address: " + address);
        }
        return address - 1;
    }

    private record RunState(Memory memory, StringBuilder output) { }
    private record CallFrame(int returnAddress, Type returnType) { }

    @FunctionalInterface
    private interface IntOperation {
        Object apply(int left, int right);
    }

    @FunctionalInterface
    private interface BoolOperation {
        boolean apply(boolean left, boolean right);
    }
}
