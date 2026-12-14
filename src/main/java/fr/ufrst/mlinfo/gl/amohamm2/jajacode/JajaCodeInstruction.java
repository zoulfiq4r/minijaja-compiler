package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import fr.ufrst.mlinfo.gl.amohamm2.memory.Nature;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Type;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/** Immutable JajaCode instruction, including its validated operands. */
public record JajaCodeInstruction(Opcode opcode, Object operand) {

    public JajaCodeInstruction {
        Objects.requireNonNull(opcode, "opcode");
        validate(opcode, operandsOf(operand));
    }

    public static JajaCodeInstruction push(Object value) {
        return new JajaCodeInstruction(Opcode.PUSH, value);
    }

    public static JajaCodeInstruction of(Opcode opcode) {
        return new JajaCodeInstruction(opcode, null);
    }

    /** Creates an instruction with zero or more operands. */
    public static JajaCodeInstruction withOperands(Opcode opcode, Object... operands) {
        Objects.requireNonNull(operands, "operands");
        if (operands.length == 0) return of(opcode);
        if (operands.length == 1) return new JajaCodeInstruction(opcode, operands[0]);
        return new JajaCodeInstruction(opcode, new Arguments(Arrays.asList(operands)));
    }

    /** Exposes every operand; {@link #operand()} remains for expression-VM compatibility. */
    public List<Object> operands() {
        return operandsOf(operand);
    }

    @Override
    public String toString() {
        List<Object> operands = operands();
        if (operands.isEmpty()) return opcode.mnemonic();
        return opcode.mnemonic() + "(" + operands.stream()
                .map(JajaCodeInstruction::formatOperand)
                .collect(Collectors.joining(", ")) + ")";
    }

    private static List<Object> operandsOf(Object operand) {
        if (operand == null) return List.of();
        if (operand instanceof Arguments arguments) return arguments.values();
        return List.of(operand);
    }

    private static String formatOperand(Object operand) {
        if (operand == null || operand == Type.OMEGA) return "omega";
        if (operand instanceof Type type) return type.name().toLowerCase();
        if (operand instanceof Nature nature) return nature.name().toLowerCase();
        return String.valueOf(operand);
    }

    private static void validate(Opcode opcode, List<Object> operands) {
        switch (opcode) {
            case PUSH -> {
                requireCount(opcode, operands, 1);
                Object value = operands.getFirst();
                if (!(value instanceof Integer || value instanceof Boolean || value instanceof String)) {
                    throw new IllegalArgumentException("push accepts only integer, boolean, or string values");
                }
            }
            case NEW -> {
                requireCount(opcode, operands, 4);
                require(operands.get(0) instanceof String, opcode, "an identifier as its first operand");
                require(operands.get(1) instanceof Type, opcode, "a type as its second operand");
                require(operands.get(2) instanceof Nature, opcode, "a nature as its third operand");
            }
            case NEWARRAY -> {
                requireCount(opcode, operands, 2);
                require(operands.get(0) instanceof String, opcode, "an identifier as its first operand");
                require(operands.get(1) instanceof Type, opcode, "a type as its second operand");
            }
            case INVOKE, LOAD, ALOAD, STORE, ASTORE, INC, AINC, LENGTH -> {
                requireCount(opcode, operands, 1);
                require(operands.getFirst() instanceof String, opcode, "an identifier operand");
            }
            case MOVE -> {
                requireCount(opcode, operands, 2);
                require(operands.get(0) instanceof String && operands.get(1) instanceof String,
                        opcode, "two identifier operands");
            }
            case GOTO, IF -> {
                requireCount(opcode, operands, 1);
                require(operands.getFirst() instanceof Integer, opcode, "an instruction address");
            }
            default -> requireCount(opcode, operands, 0);
        }
    }

    private static void requireCount(Opcode opcode, List<Object> operands, int expected) {
        if (operands.size() != expected) {
            throw new IllegalArgumentException(opcode + " requires " + expected + " operand(s)");
        }
    }

    private static void require(boolean condition, Opcode opcode, String expectation) {
        if (!condition) throw new IllegalArgumentException(opcode + " requires " + expectation);
    }

    private record Arguments(List<Object> values) {
        private Arguments {
            values = Collections.unmodifiableList(new ArrayList<>(values));
        }
    }

    public enum Opcode {
       INIT("init"), MAIN("main"), SWAP("swap"), NEW("new"), NEWARRAY("newarray"),
        INVOKE("invoke"), RETURN("return"), WRITE("write"), WRITELN("writeln"),
        PUSH("push"), POP("pop"), LOAD("load"), ALOAD("aload"), STORE("store"), MOVE("move"),
        ASTORE("astore"), GOTO("goto"), IF("if"), INC("inc"), AINC("ainc"),
        LENGTH("length"), NOP("nop"), ADD("add"), SUB("sub"), MUL("mul"),
        DIV("div"), NEG("neg"), NOT("not"), CMP("cmp"), SUP("sup"), AND("and"),
        OR("or"), JCSTOP("jcstop");

        private final String mnemonic;

        Opcode(String mnemonic) { this.mnemonic = mnemonic; }
        public String mnemonic() { return mnemonic; }
    }
}
