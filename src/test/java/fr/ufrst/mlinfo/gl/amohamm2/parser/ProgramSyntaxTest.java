package fr.ufrst.mlinfo.gl.amohamm2.parser;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.stream.Stream;

import static fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParserConstants.EOF;
import static org.junit.jupiter.api.Assertions.*;

class ProgramSyntaxTest {
    private static final String COMPLETE_PROGRAM = """
            class Syntax {
                final int seed = 2;
                boolean ready = true;
                int cells[4];

                int choose(int first, int second, boolean enabled) {
                    int result;
                    if (enabled && !(first == second) || false) {
                        result = first + second * 3 / 2 - 1;
                    } else {
                        result = length(cells);
                    };
                    return result;
                };

                void reset() { cells[0] = 0; };

                main {
                    int value = choose(seed, -1, ready);
                    while (value > 0) {
                        cells[value] += 1;
                        value = value - 1;
                    };
                    cells[0]++;
                    reset();
                    write(cells[0]);
                    writeln("done");
                }
            }
            """;

    @Test
    void acceptsTheCompleteProgramThroughBothClassEntryPoints() throws ParseException {
        assertInstanceOf(ASTClasse.class, parser(COMPLETE_PROGRAM).parseProgram().jjtGetChild(0));
        assertInstanceOf(ASTClasse.class, parser(COMPLETE_PROGRAM).parseClasse().jjtGetChild(0));
    }

    @ParameterizedTest(name = "EOF before token {0} ({1})")
    @MethodSource("incompletePrograms")
    void incompleteEditorInputProducesASyntaxDiagnostic(int tokenNumber, String nextToken, String source) {
        ParseException error = assertThrows(ParseException.class, () -> parser(source).parseProgram(),
                () -> "Expected a syntax error when input ends before token " + tokenNumber + ": " + nextToken);
        assertTrue(error.getMessage().contains("Encountered"), error::getMessage);
        assertTrue(error.getMessage().contains("line"), error::getMessage);
    }

    private static Stream<Arguments> incompletePrograms() {
        MiniJajaParser lexer = parser(COMPLETE_PROGRAM);
        var cases = new ArrayList<Arguments>();
        var prefix = new StringBuilder();
        for (Token token = lexer.getNextToken(); token.kind != EOF; token = lexer.getNextToken()) {
            cases.add(Arguments.of(cases.size() + 1, token.image, prefix.toString()));
            prefix.append(token.image).append(' ');
        }
        return cases.stream();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "class Broken { main { write(value + 1); } }",
            "class Broken { main { write(\"a\", \"b\"); } }",
            "class Broken { int f(int a, true) { return a; }; main {} }",
            "class Broken { main { int value = f(1, ;); } }",
            "class Broken { main { cells[] = 1; } }",
            "class Broken { main { if (true) {} else; } }",
            "class Broken { main { while (true) {} } }",
            "class Broken { main {} } class Extra { main {} }"
    })
    void rejectsMalformedConstructsAndTrailingSource(String source) {
        ParseException error = assertThrows(ParseException.class, () -> parser(source).parseProgram());
        assertTrue(error.getMessage().contains("Encountered"), error::getMessage);
    }

    @ParameterizedTest
    @ValueSource(strings = {"true & false", "true | false", "1 $ 2", "1 \u00e9 2", "1 /* unclosed"})
    void rejectsPartialOperatorsAndOtherInvalidTokens(String source) {
        TokenMgrError error = assertThrows(TokenMgrError.class, () -> parser(source).parse());
        assertTrue(error.getMessage().contains("Lexical error"), error::getMessage);
    }

    private static MiniJajaParser parser(String source) {
        return new MiniJajaParser(new StringReader(source));
    }
}
