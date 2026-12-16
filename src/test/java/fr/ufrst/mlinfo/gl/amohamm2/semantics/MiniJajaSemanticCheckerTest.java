package fr.ufrst.mlinfo.gl.amohamm2.semantics;

import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MiniJajaSemanticCheckerTest {
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            class C { int x; int x; main {} } | declared more than once
            class C { int f(int a, int a) { return a; }; main {} } | declared more than once
            class C { int x = 1; main { x(); } } | is not a method
            class C { void f() {}; main { int x = f(); } } | cannot be used as an expression
            class C { int f() { return 1; }; main { int x = f; } } | must be called
            class C { int f() { return 1; }; main { f = 2; } } | cannot be assigned
            class C { main { return 1; } } | can only appear inside a method
            class C { void f() { return 1; }; main {} } | Void methods cannot return a value
            class C { main { int x = 1; int n = length(x); } } | requires an array
            class C { main { int x = 1; x[0] = 2; } } | is not an array
            class C { main { int values[2]; values[true] = 2; } } | Type error in array index
            class C { main { final int x = 1; x++; } } | cannot be modified with this operator
            class C { main { final int x; while (true) { x = 1; }; } } | cannot be assigned inside a loop
            class C { main { boolean equal = true == 1; } } | requires two values of the same scalar type
            """)
    void rejectsWellFormedProgramsAtTheSemanticStage(String source, String diagnostic) throws Exception {
        var program = new MiniJajaParser(new StringReader(source)).parseProgram();
        var error = assertThrows(MiniJajaSemanticException.class, () -> MiniJajaSemanticChecker.check(program));
        assertTrue(error.getMessage().contains(diagnostic), error::getMessage);
    }
}
