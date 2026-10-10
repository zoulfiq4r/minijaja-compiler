package fr.amv.minijaja.parser;

import fr.amv.minijaja.MiniJaja;
import fr.amv.minijaja.ParseException;
import fr.amv.minijaja.TokenMgrError;
import java.io.StringReader;

// The compiler turns source text into a program that the VM can execute.
public class MiniJajaCompiler {
    public MiniJajaProgram compile(String source) throws ParseException {
        try {
            return new MiniJaja(new StringReader(source)).parseProgram();
        } catch (ParseException error) {
            throw new ParseException("Arithmetic syntax error: " + error.getMessage());
        } catch (TokenMgrError error) {
            throw new ParseException("Arithmetic syntax error: " + error.getMessage());
        }
    }
}
