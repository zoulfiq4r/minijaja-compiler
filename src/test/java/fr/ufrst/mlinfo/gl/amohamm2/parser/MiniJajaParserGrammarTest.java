package fr.ufrst.mlinfo.gl.amohamm2.parser;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class MiniJajaParserGrammarTest {

    @Test
    void acceptsTheCompleteProgramGrammarAndBothClassEntryPoints() {
        String program = """
                /* declarations, calls, arrays, and control flow */
                class GrammarPaths {
                  int scalar;
                  boolean flag = false;
                  int empty[2];
                  int initialized[2] = [1, 2];
                  final int limit = 3;
                  final boolean enabled = true;
                  void noArgs() { write("n"); };
                  int identity(int value) { return value; };
                  int add(int left, int right) { return left + right; };
                  main {
                    int local = 0;
                    boolean ready = true;
                    empty[0] = 1;
                    local += initialized[0] * 2 / 1;
                    local++;
                    noArgs();
                    local = add(identity(local), 1);
                    write("x");
                    writeln(local);
                    if (ready) { };
                    if (local == 2 || local > limit && !false) {
                      flag = true;
                    } else {
                      flag = false;
                    };
                    while (false) { local = -local; };
                    write(length(empty));
                    write(empty[0]);
                    write((1 + 2) * 3);
                  }
                }
                """;

        assertDoesNotThrow(() -> new MiniJajaParser(new StringReader(program)).parseProgram());
        assertDoesNotThrow(() -> new MiniJajaParser(new StringReader(program)).parseClasse());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "identity(1) + values[0] + length(values) == 1 && !false || true",
            "-(1 + 2) * 3 / 4 > 5 == false",
            "true || false && (10 - 2) * 3 > 1"
    })
    void acceptsExpressionEntryPointAlternatives(String expression) {
        assertDoesNotThrow(() -> new MiniJajaParser(new StringReader(expression)).parse());
    }

    @Test
    void acceptsLongCommentsAndMixedLineEndings() {
        String comment = "/* long comment\r\n" + "comment text\n".repeat(900) + "*/\r\n";
        String program = comment + "class BufferedInput {\r\n\tmain { }\r\n}";

        assertDoesNotThrow(() -> new MiniJajaParser(new StringReader(program)).parseProgram());
    }

    @ParameterizedTest(name = "rejects malformed program: {0}")
    @MethodSource("malformedPrograms")
    void reportsMalformedProgramsAsParseErrors(String source) {
        ParseException error = assertThrows(ParseException.class,
                () -> new MiniJajaParser(new StringReader(source)).parseProgram());

        assertNotNull(error.getMessage());
        assertTrue(error.getMessage().contains("Encountered"), error.getMessage());
    }

    static Stream<String> malformedPrograms() {
        return Stream.of(
                "",
                "class {",
                "class C main { }",
                "class C { int ; main { } }",
                "class C { int x = ; main { } }",
                "class C { int values[]; main { } }",
                "class C { int values[2] = [1,]; main { } }",
                "class C { int values[2] = [1,,2]; main { } }",
                "class C { int values[2] = [1, 2 main { } }",
                "class C { int f(int value,) { return value; }; main { } }",
                "class C { int f(int value { return value; }; main { } }",
                "class C { int f() { return; }; main { } }",
                "class C { int f() { int local = ; return 1; }; main { } }",
                "class C { main { x = ; } }",
                "class C { main { x += ; } }",
                "class C { main { x[0 = 1; } }",
                "class C { main { x[0] = 1; }",
                "class C { main { write(); } }",
                "class C { main { foo(1,); } }",
                "class C { main { foo(1 2); } }",
                "class C { main { return; } }",
                "class C { main { write(1 + ); } }",
                "class C { main { writeln(1 / ); } }",
                "class C { main { write(1 == ); } }",
                "class C { main { write(1 > ); } }",
                "class C { main { if (true && ) { }; } }",
                "class C { main { if (true || ) { }; } }",
                "class C { main { if true { }; } }",
                "class C { main { while () { }; } }",
                "class C { main { if (true) { write(1) }; } }",
                "class C { main { if (true) { } else }; }",
                "class C { main { while (true) { write(1); } ; }",
                "class C { main { write(length()); } }",
                "class C { main { write(values[]); } }",
                "class C { main { write((1 + 2); } }",
                "class C { main { int value; value = 1; }",
                "class C { final int limit = 1 main { } }",
                "class C { main { while (true) { }; }"
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "@",
            "class C { main { write($); } }",
            "class C { main { write(é); } }",
            "class C { main { write(@); } }",
            "class C { main { write(\"unterminated); } }",
            "class C { main { write(\"line\nbreak\"); } }",
            "class C { main { if (true & false) { }; } }",
            "class C { main { /* unterminated comment"
    })
    void reportsCharactersOutsideTheLanguageAsTokenErrors(String source) {
        assertThrows(TokenMgrError.class,
                () -> new MiniJajaParser(new StringReader(source)).parseProgram());
    }
}
