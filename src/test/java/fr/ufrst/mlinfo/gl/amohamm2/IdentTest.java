package fr.ufrst.mlinfo.gl.amohamm2;

import fr.ufrst.mlinfo.gl.amohamm2.memory.Memory;
import fr.ufrst.mlinfo.gl.amohamm2.parser.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.*;

public class IdentTest {
    private SimpleNode parse(String s) throws Exception {
        return new MiniJajaParser(new StringReader(s)).parse();
    }

    @AfterEach
    void cleanup() { EvalContext.clear(); }

    @Test
    void identifierIsRecognized() throws Exception {
        assertDoesNotThrow(() -> parse("x"));
        assertDoesNotThrow(() -> parse("my_var2 + 1"));
    }

    @Test
    void identifierValueComesFromMemory() throws Exception {
        Memory m = new Memory();
        m.declVar("x", 10);
        EvalContext.set(m);
        assertEquals(13, parse("x + 3").evaluate());
    }

    @Test
    void keywordsStillWin() throws Exception {
        assertEquals(1, parse("true").evaluate());
        assertEquals(0, parse("false").evaluate());
    }

    @Test
    void identifierCannotStartWithDigit() {
        assertThrows(ParseException.class, () -> parse("1abc"));
    }

    @Test
    void undeclaredIdentifierFailsAtEvaluation() throws Exception {
        assertThrows(RuntimeException.class, () -> parse("y + 10").evaluate());
    }
}
