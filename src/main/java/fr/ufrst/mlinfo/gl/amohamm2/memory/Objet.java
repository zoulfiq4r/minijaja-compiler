package fr.ufrst.mlinfo.gl.amohamm2.memory;

public enum Objet {
    VAR,
    CST,
    VCST,
    METH,
    TAB;

    public Nature toNature() {
        return Nature.valueOf(this.name());
    }

    public static Objet fromNature(Nature nature) {
        return Objet.valueOf(nature.name());
    }
}
