package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import org.junit.jupiter.api.Test;

import java.util.List;

class LanguageParityTest {

    private final ResultComparisonHelper helper = new ResultComparisonHelper();

    @Test
    void sameNamedFieldsStayWithTheirDeclaringClassAcrossMethodCalls() {
        String source = """
                class Entry {
                  int i = 1;
                  int values[1] = [i];
                  main { write(i); update(); write(read()); write(i); write(values[0]); }
                }
                class Helper {
                  int i = 2;
                  int values[1] = [i];
                  void update() { i++; values[0] += i; };
                  int read() { return values[0]; };
                  main { writeln(i); }
                }
                """;
        helper.assertProgramParity(source, "1511");
    }

    @Test
    void sameNamedFieldsDoNotCollideWithUserDefinedIdentifiers() {
        helper.assertProgramParity("""
                class A {
                  int i = 1;
                  int A_i = 4;
                  main { int B_i = 7; write(i); write(A_i); write(read()); write(B_i); }
                }
                class B { int i = 2; int read() { return i; }; main {} }
                """, "1427");
    }

    @Test
    void parametersAndLocalsStillShadowSameNamedClassFields() {
        helper.assertProgramParity("""
                class Entry {
                  int i = 1;
                  main { int i = i + 1; write(i); write(add(5)); write(read()); }
                }
                class Helper {
                  final int i = 3;
                  int add(int i) { return i + 1; };
                  int read() { return i; };
                  main {}
                }
                """, "263");
    }

    @Test
    void variablesConstantsAndLocalShadowingMatch() {
        String source = """
                class ScopeAndConstants {
                  int x = 10;
                  final int factor = 3;
                  boolean flag = true;

                  int shadow(int x) {
                    int bonus = 2;
                    return x * factor + bonus;
                  };

                  main {
                    int x = 5;
                    final int offset;
                    int total;
                    offset = 4;
                    if (flag && !(x > 10)) {
                      total = shadow(x) + offset;
                      writeln(total);
                    };
                  }
                }
                """;

        helper.assertProgramParity(source, "21" + System.lineSeparator());
    }

    @Test
    void mainLocalShadowsClassFieldInBothExecutionModes() {
        String source = """
                class MainScopeRegression {
                  int value = 10;
                  main {
                    int value = 3;
                    write(value);
                  }
                }
                """;

        helper.assertProgramParity(source, "3");
    }

    @Test
    void calledMethodsUseClassScopeInsteadOfTheCallersLocalScope() {
        String source = """
                class LexicalMethodScope {
                  int value = 10;

                  int readValue() {
                    return value;
                  };

                  void setValue() {
                    value = 20;
                  };

                  int readFromNestedCall(int value) {
                    return readValue();
                  };

                  main {
                    int value = 3;
                    write(readValue());
                    setValue();
                    write(value);
                    write(readFromNestedCall(4));
                  }
                }
                """;

        helper.assertProgramParity(source, "10320");
    }

    @Test
    void arrayReferenceRemainsValidWhenItsSourceLocalScopeEnds() {
        String source = """
                class ArrayAliasAcrossMethodScope {
                  int shared[1];

                  void replaceShared() {
                    int local[2] = [4, 5];
                    shared = local;
                  };

                  main {
                    replaceShared();
                    write(length(shared));
                    write(shared[1]);
                  }
                }
                """;

        helper.assertProgramParity(source, "25");
    }

    @Test
    void methodCanPrintAndReturnAClassFieldValue() {
        String source = """
                class MethodOutput {
                  int value = 1;

                  int printAndRead() {
                    write("value=");
                    return value;
                  };

                  main {
                    value = 7;
                    writeln(printAndRead());
                  }
                }
                """;

        helper.assertProgramParity(source, "value=7" + System.lineSeparator());
    }

    @Test
    void arithmeticBooleanAndRelationalExpressionsMatch() {
        helper.assertAllExpressionsMatch(List.of(
                "0",
                "-42",
                "1 + 2 * 3 - 4 / 2",
                "(1 + 2) * (3 - 4) / -3",
                "10 > 5 == true",
                "5 > 10 == false",
                "!(true && false) && (false || true)",
                "3 + 4 > 2 * 3 && !(1 == 2)"
        ));

        String program = """
                class ExpressionsInProgram {
                  main {
                    int a = -6;
                    int b = 4;
                    boolean ok = ((-2 * a) > (b * 2)) && (12 / b == 3);
                    int expr = a + b * 3;
                    writeln(ok);
                    writeln(expr);
                  }
                }
                """;

        helper.assertProgramParity(program,
                "true" + System.lineSeparator() + "6" + System.lineSeparator());
    }

    @Test
    void conditionalsNestedBranchesAndWhileLoopsMatch() {
        String source = """
                class ControlFlow {
                  main {
                    int i = 1;
                    int evenSum = 0;
                    int oddSum = 0;

                    while (i > 0 && !(i > 6)) {
                      if ((i / 2) * 2 == i) {
                        evenSum += i;
                      } else {
                        oddSum += i;
                      };
                      i++;
                    };

                    writeln(evenSum);
                    writeln(oddSum);
                  }
                }
                """;

        helper.assertProgramParity(source,
                "12" + System.lineSeparator() + "9" + System.lineSeparator());
    }

    @Test
    void methodsForwardCallsAndRecursionMatch() {
        String source = """
                class MethodsAndRecursion {
                  int factorial(int n) {
                    if (n == 0 || n == 1) {
                      return 1;
                    } else {
                      return n * factorial(n - 1);
                    };
                  };

                  void logDoubleFact(int n) {
                    int res = computeDoubleFact(n);
                    writeln(res);
                  };

                  int computeDoubleFact(int n) {
                    return factorial(n) * 2;
                  };

                  main {
                    logDoubleFact(5);
                  }
                }
                """;

        helper.assertProgramParity(source, "240" + System.lineSeparator());
    }

    @Test
    void arraysLengthReadsWritesAndCompoundUpdatesMatch() {
        String source = """
                class ArraysParity {
                  int numbers[4];
                  boolean flags[2];

                  int sumArray() {
                    int idx = 0;
                    int total = 0;
                    while (!(idx == length(numbers))) {
                      total += numbers[idx];
                      idx++;
                    };
                    return total;
                  };

                 main {
                    int total;
                    int err = -1;
                    numbers[0] = 3;
                    numbers[1] = 7;
                    numbers[2] = numbers[0] + numbers[1];
                    numbers[3] = 2;

                    numbers[1] += 3;
                    numbers[3]++;

                    flags[0] = length(numbers) == 4;
                    flags[1] = numbers[2] > numbers[1];

                    if (flags[0] && !flags[1]) {
                      total = sumArray();
                      writeln(total);
                    } else {
                      writeln(err);
                    };
                  }
                }
                """;

        helper.assertProgramParity(source, "26" + System.lineSeparator());
    }

    @Test
    void callsInIndicesAndOperandsRunOnceInSourceOrder() {
        helper.assertProgramParity("""
                class Order {
                  int calls = 0;
                  int a[3] = [1,2,3];
                  int next() { calls++; return calls - 1; };
                  int value() { return calls * 10; };
                  main {
                    a[next()] = value();
                    a[next()] += value();
                    a[next()]++;
                    write(a[0]); write(" "); write(a[1]); write(" "); write(a[2]);
                    write(" "); write(next() / next());
                  }
                }
                """, "10 22 4 0");
    }

    @Test
    void classFieldInitializationOrderAndMethodSideEffectsMatch() {
        String source = """
                class FieldOrder {
                  int base = 4;
                  int derived = base * 3;

                  void bumpBase(int delta) {
                    base += delta;
                  };

                  main {
                    bumpBase(derived);
                    writeln(base);
                  }
                }
                """;

        helper.assertProgramParity(source, "16" + System.lineSeparator());
    }
}
