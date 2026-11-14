package fr.ufrst.mlinfo.gl.amohamm2;

import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import org.junit.jupiter.api.Test;

import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MiniJajaLanguageTest {

    private Object execute(String source) throws Exception {
        return new MiniJajaParser(new StringReader(source)).parseProgram().evaluate();
    }

    @Test
    void executesClassDeclarationsAndConditionalInstructions() throws Exception {
        String source = """
                class Variables {
                  int value = 1;
                  final int limit = 8;
                  boolean enabled = true;
                  main {
                    int temp = 2;
                    value += temp;
                    if (enabled && !false && value > limit) {
                      write("bad");
                    } else {
                      write("ok");
                    };
                  }
                }
                """;

        assertEquals("ok", execute(source));
    }

    @Test
    void executesArrayAssignmentIncrementAndLength() throws Exception {
        String source = """
                class Arrays {
                  int values[3];
                  main {
                    int size = length(values);
                    values[1] = 5;
                    values[1] += 1;
                    values[1]++;
                    write(values[1]);
                    writeln(size);
                  }
                }
                """;

        assertEquals("73" + System.lineSeparator(), execute(source));
    }

    @Test
    void executesMethodsReturnsAndPreservesGlobalsAcrossScopes() throws Exception {
        String source = """
                class Methods {
                  int counter = 1;
                  void add(int amount) {
                    int local = amount;
                    counter += local;
                  };
                  void ping() {
                    write("p");
                  };
                  int sum(int left, int right) {
                    return left + right;
                  };
                  main {
                    int result;
                    add(2);
                    ping();
                    result = sum(counter, 3);
                    writeln(result);
                  }
                }
                """;

        assertEquals("p6" + System.lineSeparator(), execute(source));
    }

    @Test
    void executesWhileAndUnaryMinus() throws Exception {
        String source = """
                class Loop {
                  int count = 3;
                  main {
                    while (count > 0) {
                      write(count);
                      count += -1;
                    };
                  }
                }
                """;

        assertEquals("321", execute(source));
    }
}
