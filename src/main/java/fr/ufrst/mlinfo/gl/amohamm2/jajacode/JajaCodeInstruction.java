package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import fr.ufrst.mlinfo.gl.amohamm2.memory.Nature;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Type;

import java.util.Objects;

/** One instruction in the JajaCode virtual machine. */
public record JajaCodeInstruction(Opcode opcode, Object operand) {

    public JajaCodeInstruction {
        Objects.requireNonNull(opcode, "opcode");
        if (!opcode.accepts(operand)) {
            throw new IllegalArgumentException("Invalid operand for JajaCode '" + opcode.mnemonic() + "'");
        }
    }

    public static JajaCodeInstruction push(Object value) {
        return new JajaCodeInstruction(Opcode.PUSH, value);
    }

    public static JajaCodeInstruction declare(
            String name, Type type, Nature nature, boolean initialized) {
        return new JajaCodeInstruction(
                Opcode.NEW, new Declaration(name, type, nature, initialized));
    }

    public static JajaCodeInstruction declareArray(String name, Type elementType) {
        return new JajaCodeInstruction(
                Opcode.NEW_ARRAY, new ArrayDeclaration(name, elementType));
    }

    public static JajaCodeInstruction named(Opcode opcode, String name) {
        return new JajaCodeInstruction(opcode, name);
    }

    public static JajaCodeInstruction address(Opcode opcode, int address) {
        return new JajaCodeInstruction(opcode, address);
    }

    public static JajaCodeInstruction of(Opcode opcode) {
        return new JajaCodeInstruction(opcode, null);
    }

    @Override
    public String toString() {
        return switch (opcode) {
            case PUSH -> "push(" + operand + ")";
            case NEW -> "new(" + operand + ")";
            case NEW_ARRAY -> "newarray(" + operand + ")";
            case LOAD, ALOAD, STORE, ASTORE, INC, AINC, LENGTH, INVOKE ->
                    opcode.mnemonic() + "(" + operand + ")";
            case GOTO, IF -> opcode.mnemonic() + "(" + operand + ")";
            default -> opcode.mnemonic();
        };
    }

    public record Declaration(String name, Type type, Nature nature, boolean initialized) {
        public Declaration {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("A declaration needs a name");
            }
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(nature, "nature");
            if (nature == Nature.TAB) {
                throw new IllegalArgumentException("Arrays use newarray");
            }
            if (nature == Nature.METH && type == Type.OMEGA) {
                throw new IllegalArgumentException("A method needs a declared return type");
            }
        }
    }

    public record ArrayDeclaration(String name, Type elementType) {
        public ArrayDeclaration {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("An array declaration needs a name");
            }
            Objects.requireNonNull(elementType, "elementType");
            if (elementType == Type.VOID || elementType == Type.OMEGA) {
                throw new IllegalArgumentException("An array needs a scalar element type");
            }
        }
    }

    public enum Opcode {
        INIT("init"),
        SWAP("swap"),
        NEW("new"),
        NEW_ARRAY("newarray"),
        INVOKE("invoke"),
        RETURN("return"),
        WRITE("write"),
        WRITELN("writeln"),
        PUSH("push"),
        POP("pop"),
        LOAD("load"),
        ALOAD("aload"),
        STORE("store"),
        ASTORE("astore"),
        GOTO("goto"),
        IF("if"),
        INC("inc"),
        AINC("ainc"),
        LENGTH("length"),
        ADD("add"),
        MUL("mul"),
        SUB("sub"),
        DIV("div"),
        OR("or"),
        NOP("nop"),
        AND("and"),
        NEG("neg"),
        CMP("cmp"),
        SUP("sup"),
        NOT("not"),
        JCSTOP("jcstop");

        private final String mnemonic;

        Opcode(String mnemonic) {
            this.mnemonic = mnemonic;
        }

        public String mnemonic() {
            return mnemonic;
        }

        private boolean accepts(Object operand) {
            return switch (this) {
                case PUSH -> operand instanceof Integer || operand instanceof Boolean || operand instanceof String;
                case NEW -> operand instanceof Declaration;
                case NEW_ARRAY -> operand instanceof ArrayDeclaration;
                case LOAD, ALOAD, STORE, ASTORE, INC, AINC, LENGTH, INVOKE ->
                        operand instanceof String name && !name.isBlank();
                case GOTO, IF -> operand instanceof Integer;
                default -> operand == null;
            };
        }
    }
}
