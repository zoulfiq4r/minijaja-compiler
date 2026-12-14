package fr.ufrst.mlinfo.gl.amohamm2.memory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class QuadrupletTest {
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void rejectsBlankIdentifiers(String identifier) {
        assertThrows(IllegalArgumentException.class, () -> new Quadruplet(identifier, null, null, null));
    }

    @ParameterizedTest
    @EnumSource(Nature.class)
    void objectAliasesRoundTripEachNature(Nature nature) {
        Quadruplet cell = new Quadruplet("value", null, null, null);
        assertEquals(Nature.VAR, cell.getNature());
        assertEquals(Type.OMEGA, cell.getSorte());
        cell.setObjet(Objet.fromNature(nature));
        assertEquals(nature, cell.getNature());
        assertEquals(nature, cell.getObjet().toNature());
        cell.setObjet(null);
        assertEquals(Nature.VAR, cell.getNature());
    }

    @Test
    void valueTypeAndNatureDetermineEqualityAndDiagnostics() {
        Quadruplet cell = new Quadruplet("value", 7, Nature.VAR, Type.INT);
        Quadruplet copy = new Quadruplet("value", 7, Nature.VAR, Type.INT);
        assertEquals(cell, copy);
        assertEquals(cell.hashCode(), copy.hashCode());

        copy.setVal(8);
        assertNotEquals(cell, copy);
        copy.setVal(7);
        copy.setNature(Nature.CST);
        assertNotEquals(cell, copy);
        copy.setNature(Nature.VAR);
        copy.setSorte(Type.OMEGA);
        assertEquals(Type.OMEGA, copy.getSorte());
        assertNotEquals(cell, copy);
        assertEquals("<value, 7, VAR, INT>", cell.toString());
    }

    @Test
    void infersOnlySupportedRuntimeTypes() {
        assertEquals(Type.INT, Type.fromValue(7));
        assertEquals(Type.BOOLEAN, Type.fromValue(true));
        assertEquals(Type.OMEGA, Type.fromValue(null));
        assertThrows(IllegalArgumentException.class, () -> Type.fromValue("value"));
    }
}
