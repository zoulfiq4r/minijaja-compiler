package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import static fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeInstruction.Opcode;

/** Executes JajaCode programs that produce one arithmetic or logical result. */
public final class JajaCodeInterpreter {

    public Object execute(JajaCodeProgram program) {
        Deque<Object> stack = new ArrayDeque<>();
        List<JajaCodeInstruction> instructions = program.instructions();

        for (int pc = 0; pc < instructions.size(); pc++) {
            JajaCodeInstruction instruction = instructions.get(pc);
            Opcode opcode = instruction.opcode();
            switch (opcode) {
                case PUSH -> stack.push(instruction.operand());
                case ADD -> binaryInteger(stack, opcode, (left, right) -> left + right);
                case SUB -> binaryInteger(stack, opcode, (left, right) -> left - right);
                case MUL -> binaryInteger(stack, opcode, (left, right) -> left * right);
                case DIV -> divide(stack);
                case NEG -> stack.push(-integer(pop(stack, opcode), opcode));
                case NOT -> stack.push(!bool(pop(stack, opcode), opcode));
                case CMP -> compare(stack, opcode);
                case SUP -> binaryInteger(stack, opcode, (left, right) -> left > right);
                case AND -> binaryBoolean(stack, opcode, (left, right) -> left && right);
                case OR -> binaryBoolean(stack, opcode, (left, right) -> left || right);
                case JCSTOP -> pc = instructions.size();
            }
        }

        if (stack.size() != 1) {
            throw new IllegalStateException("JajaCode must leave exactly one result on the stack; found "
                    + stack.size());
        }
        return stack.pop();
    }

    private static void divide(Deque<Object> stack) {
        Opcode opcode = Opcode.DIV;
        int right = integer(pop(stack, opcode), opcode);
        int left = integer(pop(stack, opcode), opcode);
        if (right == 0) throw new ArithmeticException("Division by zero");
        stack.push(left / right);
    }

    private static void compare(Deque<Object> stack, Opcode opcode) {
        Object right = pop(stack, opcode);
        Object left = pop(stack, opcode);
        if (left instanceof Integer leftInteger && right instanceof Integer rightInteger) {
            stack.push(leftInteger.equals(rightInteger));
        } else if (left instanceof Boolean leftBoolean && right instanceof Boolean rightBoolean) {
            stack.push(leftBoolean.equals(rightBoolean));
        } else {
            throw typeError(opcode, "two values of the same scalar type");
        }
    }

    private static void binaryInteger(Deque<Object> stack, Opcode opcode, IntOperation operation) {
        int right = integer(pop(stack, opcode), opcode);
        int left = integer(pop(stack, opcode), opcode);
        Object result = operation.apply(left, right);
        stack.push(result);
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
        return new IllegalArgumentException("JajaCode '" + opcode.mnemonic()
                + "' requires " + expected);
    }

    @FunctionalInterface
    private interface IntOperation {
        Object apply(int left, int right);
    }

    @FunctionalInterface
    private interface BoolOperation {
        boolean apply(boolean left, boolean right);
    }
}
