package fr.ufrst.mlinfo.gl.amohamm2.ast;

import fr.ufrst.mlinfo.gl.amohamm2.memory.Type;
import fr.ufrst.mlinfo.gl.amohamm2.parser.ASTClasse;
import fr.ufrst.mlinfo.gl.amohamm2.parser.ASTMain;
import fr.ufrst.mlinfo.gl.amohamm2.parser.MiniJajaParser;
import fr.ufrst.mlinfo.gl.amohamm2.parser.SimpleNode;
import fr.ufrst.mlinfo.gl.amohamm2.parser.TokenMgrError;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MiniJajaAstTest {
    @Test
    void classAstPreservesDeclarationOrderAndTypes() throws Exception {
        SimpleNode root = new MiniJajaParser(new StringReader("""
                class Example {
                    int count = 2;
                    boolean ready = true;
                    void log() { write(count); };
                    main {}
                }
                """)).parseProgram();

        root = assertInstanceOf(ASTClasse.class, AstSupport.child(root, 0));
        assertEquals("Example", AstSupport.identifier(AstSupport.child(root, 0)));
        List<SimpleNode> declarations = AstSupport.listItems(AstSupport.child(root, 1));
        assertEquals(List.of("count", "ready", "log"), declarations.stream()
                .map(declaration -> AstSupport.identifier(AstSupport.child(declaration, 1))).toList());
        assertEquals(List.of(Type.INT, Type.BOOLEAN, Type.VOID), declarations.stream()
                .map(declaration -> AstSupport.typeOf(AstSupport.child(declaration, 0))).toList());
        SimpleNode main = assertInstanceOf(ASTMain.class, AstSupport.child(root, 2));
        assertTrue(AstSupport.listItems(AstSupport.child(main, 0)).isEmpty());
        assertTrue(AstSupport.listItems(AstSupport.child(main, 1)).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> AstSupport.identifier(main));
        assertThrows(IllegalArgumentException.class, () -> AstSupport.typeOf(main));
    }

    @Test
    void commentsDoNotChangeDivisionOrStringContents() throws Exception {
        SimpleNode expression = new MiniJajaParser(new StringReader("8 /* divide */ / 2 // end")).parse();
        assertEquals(4, expression.evaluate());

        SimpleNode program = new MiniJajaParser(new StringReader("""
                /** Header */
                class Comments {
                    // The delimiters inside the string are literal.
                    main { write("/* text */ // text"); }
                }
                """)).parseProgram();
        assertEquals("/* text */ // text", program.evaluate());
    }

    @Test
    void unfinishedBlockCommentIsALexicalError() {
        assertThrows(TokenMgrError.class, () -> new MiniJajaParser(new StringReader("1 /* open")).parse());
    }
}
