package fr.ufrst.mlinfo.gl.amohamm2.jajacode;

import fr.ufrst.mlinfo.gl.amohamm2.interpreter.MiniJajaInterpreter;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Memory;
import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.List;

import static fr.ufrst.mlinfo.gl.amohamm2.jajacode.JajaCodeInstruction.Opcode.*;
import static org.junit.jupiter.api.Assertions.*;

class JajaCodeConformanceTest {
    private final MiniJajaCompiler compiler = new MiniJajaCompiler();
    private final JajaCodeInterpreter vm = new JajaCodeInterpreter();

    @Test
    void courseExampleMatchesSlides62And63InstructionByInstruction() throws Exception {
        var program = compiler.compile("""
                class C {
                    int x = 0;
                    int f(int p) { return p; };
                    main { x = 3; x += f(x); }
                }
                """);
        String listing = """
                1 init;
                2 push(0);
                3 new(x,entier,var,0);
                4 push(7);
                5 new(f,entier,meth,0);
                6 goto(11);
                7 new(p,entier,var,1);
                8 load(p);
                9 swap;
                10 return;
                11 push(3);
                12 store(x);
                13 load(x);
                14 invoke(f);
                15 swap;
                16 pop;
                17 inc(x);
                18 push(0);
                19 swap;
                20 pop;
                21 swap;
                22 pop;
                23 pop;
                24 jcstop;
                """;
        assertEquals(listing.lines().toList(), program.toString().lines().toList());

        var session = vm.startDebug(program);
        for (int address : List.of(1, 2, 3, 4, 5, 6, 11, 12, 13, 14)) {
            assertEquals(address, session.nextInstructionNumber());
            session.step();
        }
        assertEquals(7, session.nextInstructionNumber());
        assertEquals(List.of("15", "3"), session.snapshot().operandStack());
        assertEquals("7", session.snapshot().memory().stack().get(2).value());
        assertEquals("p", session.step().memory().stack().get(1).id());
        assertEquals(List.of("3", "15"), session.step().operandStack());
        assertEquals(List.of("15", "3"), session.step().operandStack());
        var returned = session.step();
        assertEquals(15, returned.instructionNumber());
        assertEquals(List.of("3"), returned.operandStack());
        assertEquals("p", returned.memory().stack().get(1).id());
        assertEquals("p", session.step().memory().stack().getFirst().id());
        assertEquals("f", session.step().memory().stack().get(1).id());
        assertEquals("6", session.step().memory().stack().get(1).value());
        session.runToCompletion();
        assertEquals("6", session.programMemory().stack().get(1).value());
        assertTrue(session.snapshot().memory().stack().isEmpty());
        assertEquals("", session.result());
    }

    @Test
    void twoArgumentsAndTwoLocalsAreRemovedWithoutLosingTheReturnValue() throws Exception {
        var program = compiler.compile("""
                class Example {
                    int combine(int a, int b) { int m = a * 2; int k = m - b; return k; };
                    main { write(combine(9, 5)); }
                }
                """);
        List<String> code = program.instructions().stream().map(Object::toString).toList();
        assertEquals(List.of("new(b,entier,var,1)", "new(a,entier,var,2)"), code.subList(4, 6));
        int load = code.indexOf("load(k)");
        assertEquals(List.of("load(k)", "swap", "pop", "swap", "pop", "swap", "return"),
                code.subList(load, load + 7));
        int call = code.indexOf("invoke(combine)");
        assertEquals(List.of("invoke(combine)", "swap", "pop", "swap", "pop", "write"),
                code.subList(call, call + 6));
        assertEquals("13", vm.execute(program));
    }

    @Test
    void arrayAliasesAndMainLocalsAreVisibleBeforeCleanupAndReleasedAtStop() throws Exception {
        var program = compiler.compile("""
                class Arrays {
                    int t[2];
                    int t2[2] = [1,2];
                    main { int i = 1; t = t2; t[i] += 5; write(t2[i]); }
                }
                """);
        var session = vm.startDebug(program);
        session.runToCompletion();
        assertEquals("7", session.result());
        var before = session.programMemory();
        assertEquals(List.of("i", "t2", "t"), before.stack().stream().map(Memory.QuadrupletSnapshot::id).toList());
        assertEquals(before.stack().get(1).value(), before.stack().get(2).value());
        assertEquals(1, before.heap().size());
        var after = session.snapshot().memory();
        assertTrue(after.stack().isEmpty());
        assertTrue(after.heap().isEmpty());
        assertTrue(after.declarationStack().stream().allMatch(List::isEmpty));
    }

    @Test
    void missingInitializersUseOmegaAndAFirstAssignmentSuppliesTheValue() throws Exception {
        var program = compiler.compile("""
                class Fields {
                    int x;
                    final boolean ready;
                    void initX() { x = 10; };
                    main { int y; initX(); y = x; ready = true; if (ready) { write(y); }; }
                }
                """);
        List<String> code = program.instructions().stream().map(Object::toString).toList();
        assertEquals(3, code.stream().filter("push()"::equals).count());
        assertEquals("new(x,entier,var,0)", code.get(2));
        assertEquals("new(ready,booléen,cst,0)", code.get(4));
        assertTrue(code.contains("new(initX,rien,meth,0)"));
        int call = code.indexOf("invoke(initX)");
        assertEquals("pop", code.get(call + 1));
        int exit = code.indexOf("return");
        assertEquals(List.of("push(0)", "swap", "return"), code.subList(exit - 2, exit + 1));
        assertEquals("10", vm.execute(program));

        var bad = new ExecutionComparisonService().compareProgram("class C { int x; main { write(x); } }");
        assertTrue(bad.miniJajaError().contains("'x' has not been initialized"));
        assertEquals(bad.miniJajaError(), bad.jajaCodeError());
    }

    @Test
    void earlyReturnFromLoopUsesTheSameCleanupAsTheLastReturn() throws Exception {
        var program = compiler.compile("""
                class Early {
                    int pick(int n) {
                        int tmp[1];
                        while (n > 0) { tmp[0] = n; return tmp[0]; };
                        return 0;
                    };
                    main { write(pick(4)); write(pick(0)); }
                }
                """);
        assertEquals(1, program.instructions().stream().filter(i -> i.opcode() == RETURN).count());
        var session = vm.startDebug(program);
        session.runToCompletion();
        assertEquals("40", session.result());
        assertTrue(session.programMemory().heap().isEmpty());
    }

    @Test
    void nestedCallsFromAFieldInitializerCanReferToLaterMethods() {
        new ResultComparisonHelper().assertProgramParity("""
                class Forward {
                    int base = 3;
                    int x = first(base);
                    int first(int n) { return second(n) + 1; };
                    int second(int n) { return n * 2; };
                    main { write(x); }
                }
                """, "7");
    }

    @Test
    void restartingTheInterpreterAfterAFailureClearsOldOutputAndDeclarations() throws Exception {
        var interpreter = new MiniJajaInterpreter();
        var first = new MiniJajaParser(new StringReader(
                "class C { int x = 1; main { write(x); write(1/0); } }")).parseProgram();
        var second = new MiniJajaParser(new StringReader(
                "class C { int x = 2; main { write(x); } }")).parseProgram();
        assertThrows(ArithmeticException.class, () -> interpreter.execute(first));
        assertEquals("1", interpreter.output());
        assertEquals("2", interpreter.execute(second));
        assertTrue(interpreter.snapshot().stack().isEmpty());
    }

    @Test
    void rejectsUnreachableInvalidJumpBeforeRunningAndChecksSwapDepthAtRuntime() {
        var badJump = JajaCodeProgram.program(List.of(JajaCodeInstruction.push(false),
                JajaCodeInstruction.withOperands(IF, 4), JajaCodeInstruction.of(JCSTOP)));
        assertThrows(IllegalArgumentException.class, () -> vm.startDebug(badJump));
        var swap = vm.startDebug(new JajaCodeProgram(List.of(JajaCodeInstruction.push(1),
                JajaCodeInstruction.of(SWAP))));
        swap.step();
        assertThrows(IllegalStateException.class, swap::step);
        assertEquals(List.of("1"), swap.snapshot().operandStack());
    }
}
