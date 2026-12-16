package fr.ufrst.mlinfo.gl.amohamm2.memory;

import java.util.Objects;

/**
 * Represents a memory cell quadruplet &lt;id, val, nature, type&gt;
 * as defined in the MiniJaja formal memory specification.
 */
public class Quadruplet {

    private final String id;
    private Object val;
    private Nature nature;
    private Type type;

    // Anonymous constants are stack values, never names in a lexical scope.
    static Quadruplet operand(Object value) {
        return new Quadruplet("ω", value, Nature.CST, Type.OMEGA);
    }

    public boolean isOperand() {
        return id.equals("ω") && nature == Nature.CST && type == Type.OMEGA;
    }

    public Quadruplet(String id, Object val, Nature nature, Type type) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("Variable identifier cannot be null or empty");
        }
        this.id = id;
        this.val = val;
        this.nature = (nature != null) ? nature : Nature.VAR;
        this.type = (type != null) ? type : Type.OMEGA;
    }

    public String getId() {
        return id;
    }

    public Object getVal() {
        return val;
    }

    public void setVal(Object val) {
        this.val = val;
    }

    public Nature getNature() {
        return nature;
    }

    public void setNature(Nature nature) {
        this.nature = nature;
    }

    public Objet getObjet() {
        return Objet.fromNature(this.nature);
    }

    public void setObjet(Objet objet) {
        this.nature = objet != null ? objet.toNature() : Nature.VAR;
    }

    public Type getType() {
        return type;
    }

    public void setType(Type type) {
        this.type = type;
    }

    // French alias matching the "sorte" accessor from the course specification
    public Type getSorte() {
        return getType();
    }

    public void setSorte(Type sorte) {
        setType(sorte);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Quadruplet that = (Quadruplet) o;
        return Objects.equals(id, that.id) &&
               Objects.equals(val, that.val) &&
               nature == that.nature &&
               type == that.type;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, val, nature, type);
    }

    @Override
    public String toString() {
        return "<" + id + ", " + val + ", " + nature + ", " + type + ">";
    }
}
