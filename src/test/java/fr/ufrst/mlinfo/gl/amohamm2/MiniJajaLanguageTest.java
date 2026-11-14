package fr.ufrst.mlinfo.gl.amohamm2;

import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import org.junit.jupiter.api.Test;

import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MiniJajaLanguageTest {

    private Object execute(String source) throws Exception {
        return new MiniJajaParser(new StringReader(source))
                .parseProgram()
                .evaluate();
    }

    @Test
    void executesClassFieldsArraysMethodsAndOutput() throws Exception {
        String program = """
                class Demo {
                    int global = 2;
                    final int offset = 1;
                    int add(int left, int right) {
                        int sum = left + right;
                        return sum;
                    };
                    void show(int value) {
                        writeln(value);
                    };
                    main {
                        int values[3];
                        int index = 0;
                        values[index] = global;
                        values[1] = add(values[index], offset);
                        values[1] += 1;
                        values[1]++;
                        show(values[1]);
                        writeln(length(values));
                    }
                }
                """;

        assertEquals("5" + System.lineSeparator() + "3" + System.lineSeparator(),
                execute(program));
    }

    @Test
    void executesRecursiveMethodsAndControlFlow() throws Exception {
        String program = """
                class Factorial {
                    int fact(int n) {
                        if (n == 0) {
                            return 1;
                        } else {
                            return n * fact(n - 1);
                        };
                    };
                    main {
                        int i = 3;
                        int total = 0;
                        while (i > 0) {
                            total += i;
                            i = i - 1;
                        };
                        writeln(fact(total));
                    }
                }
                """;

        assertEquals("720" + System.lineSeparator(), execute(program));
    }
}
