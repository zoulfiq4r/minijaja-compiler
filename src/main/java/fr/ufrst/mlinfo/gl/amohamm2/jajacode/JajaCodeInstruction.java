package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import fr.ufrst.mlinfo.gl.amohamm2.memory.Nature;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Type;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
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
        if (opcode == Opcode.PUSH) {
            if (operand == null) return "push()";
            if (operand instanceof String text) return "push(\"" + text + "\")";
        }
        List<Object> operands = operands();
        if (operands.isEmpty()) return opcode.mnemonic();
        return opcode.mnemonic() + "(" + operands.stream()
                .map(JajaCodeInstruction::formatOperand)
                .collect(Collectors.joining(",")) + ")";
    }

    private static List<Object> operandsOf(Object operand) {
        if (operand == null) return List.of();
        if (operand instanceof Arguments arguments) return arguments.values();
        return List.of(operand);
    }

    private static String formatOperand(Object operand) {
        if (operand instanceof Type type) return switch (type) {
            case INT -> "entier";
            case BOOLEAN -> "booléen";
            case VOID -> "rien";
            case OMEGA -> "omega";
        };
        if (operand instanceof Nature nature) return nature.name().toLowerCase(Locale.ROOT);
        return String.valueOf(operand);
    }

    private static void validate(Opcode opcode, List<Object> operands) {
        switch (opcode) {
            case PUSH -> {
                if (operands.isEmpty()) break; // The empty value (omega) in push().
                requireCount(opcode, operands, 1);
                Object value = operands.getFirst();
                if (!(value instanceof Integer || value instanceof Boolean || value instanceof String)) {
                    throw new IllegalArgumentException("push accepts only integer, boolean, or string values");
                }
            }
            case NEW -> {
                requireCount(opcode, operands, 4);
                requireIdentifier(operands.getFirst(), opcode);
                Object nature = operands.get(2);
                require(nature == Nature.VAR || nature == Nature.CST || nature == Nature.METH,
                        opcode, "a var, cst or meth declaration");
                require(operands.get(1) == Type.INT || operands.get(1) == Type.BOOLEAN
                        || (nature == Nature.METH && operands.get(1) == Type.VOID), opcode, "a valid type");
                require(operands.get(3) instanceof Integer depth && depth >= 0
                        && (depth == 0 || nature == Nature.VAR), opcode, "a valid stack depth");
            }
            case NEWARRAY -> {
                requireCount(opcode, operands, 2);
                requireIdentifier(operands.getFirst(), opcode);
                require(operands.get(1) == Type.INT || operands.get(1) == Type.BOOLEAN,
                        opcode, "an array element type");
            }
            case INVOKE, LOAD, ALOAD, STORE, ASTORE, INC, AINC, LENGTH -> {
                requireCount(opcode, operands, 1);
                requireIdentifier(operands.getFirst(), opcode);
            }
            case GOTO, IF -> {
                requireCount(opcode, operands, 1);
                require(operands.getFirst() instanceof Integer, opcode, "an instruction address");
            }
            default -> requireCount(opcode, operands, 0);
        }
    }

    private static void requireIdentifier(Object value, Opcode opcode) {
        require(value instanceof String id && id.matches("[a-zA-Z_][a-zA-Z_0-9]*"),
                opcode, "an identifier operand");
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
            values = List.copyOf(values);
        }
    }

    public enum Opcode {
        INIT("init"), SWAP("swap"), NEW("new"), NEWARRAY("newarray"),
        INVOKE("invoke"), RETURN("return"), WRITE("write"), WRITELN("writeln"),
        PUSH("push"), POP("pop"), LOAD("load"), ALOAD("aload"), STORE("store"),
        ASTORE("astore"), GOTO("goto"), IF("if"), INC("inc"), AINC("ainc"),
        LENGTH("length"), NOP("nop"), ADD("add"), SUB("sub"), MUL("mul"),
        DIV("div"), NEG("neg"), NOT("not"), CMP("cmp"), SUP("sup"), AND("and"),
        OR("or"), JCSTOP("jcstop");

        private final String mnemonic;

        Opcode(String mnemonic) { this.mnemonic = mnemonic; }
        public String mnemonic() { return mnemonic; }
    }
}
