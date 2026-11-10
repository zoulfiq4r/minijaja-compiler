package fr.ufrst.mlinfo.gl.amohamm2;

import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import fr.ufrst.mlinfo.gl.amohamm2.parser.SimpleNode;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

public class QuickTest {
    public static void main(String[] args) throws Exception {
        test("int x = 5; write(x);", "5");
        test("boolean flag = true; write(flag);", "true");
        test("int x; x = 10; write(x);", "10");
        test("boolean flag; flag = false; write(flag);", "false");
        testError("int x = true;");
        testError("boolean flag = 5;");
        test("const int MAX = 100; write(MAX);", "100");
        test("const boolean ON = false; write(ON);", "false");
        test("const int MAX; MAX = 50; write(MAX);", "50");
        testError("const int MAX = true;");
        testError("const boolean ON = 5;");
        System.out.println("\nAll manual tests passed!");
    }
    
    static void test(String program, String expected) throws Exception {
        ByteArrayInputStream in = new ByteArrayInputStream(program.getBytes(StandardCharsets.UTF_8));
        MiniJajaParser parser = new MiniJajaParser(in);
        SimpleNode root = parser.parseProgram();
        String result = (String) root.evaluate();
        if (!result.trim().equals(expected.trim())) {
            throw new AssertionError("FAIL: '" + program + "' expected '" + expected + "' got '" + result + "'");
        }
        System.out.println("PASS: " + program + " -> " + result.trim());
    }
    
    static void testError(String program) throws Exception {
        try {
            ByteArrayInputStream in = new ByteArrayInputStream(program.getBytes(StandardCharsets.UTF_8));
            MiniJajaParser parser = new MiniJajaParser(in);
            SimpleNode root = parser.parseProgram();
            root.evaluate();
            throw new AssertionError("FAIL: Expected error for '" + program + "'");
        } catch (RuntimeException e) {
            System.out.println("PASS (error): " + program + " -> " + e.getMessage());
        }
    }
}
