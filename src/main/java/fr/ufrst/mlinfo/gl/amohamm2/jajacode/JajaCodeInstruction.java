package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import java.util.Objects;

/** One instruction in the arithmetic and logical JajaCode subset. */
public record JajaCodeInstruction(Opcode opcode, Object operand) {

    public JajaCodeInstruction {
        Objects.requireNonNull(opcode, "opcode");
        if (opcode == Opcode.PUSH) {
            if (!(operand instanceof Integer || operand instanceof Boolean || operand instanceof String)) {
                throw new IllegalArgumentException("push accepts only integer, boolean, or string values");
            }
        } else if (operand != null) {
            throw new IllegalArgumentException(opcode + " does not accept an operand");
        }
    }

    public static JajaCodeInstruction push(Object value) {
        return new JajaCodeInstruction(Opcode.PUSH, value);
    }

    public static JajaCodeInstruction of(Opcode opcode) {
        return new JajaCodeInstruction(opcode, null);
    }

    @Override
    public String toString() {
        return opcode == Opcode.PUSH ? "push(" + operand + ")" : opcode.mnemonic();
    }

    public enum Opcode {
        PUSH("push"),
        ADD("add"),
        SUB("sub"),
        MUL("mul"),
        DIV("div"),
        NEG("neg"),
        NOT("not"),
        CMP("cmp"),
        SUP("sup"),
        AND("and"),
        OR("or"),
        JCSTOP("jcstop");

        private final String mnemonic;

        Opcode(String mnemonic) {
            this.mnemonic = mnemonic;
        }

        public String mnemonic() {
            return mnemonic;
        }
    }
}
