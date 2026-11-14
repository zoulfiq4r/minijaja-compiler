package fr.ufrst.mlinfo.gl.amohamm2.memory;

/**
 * Enumeration representing the supported data types in MiniJaja.
 */
public enum Type {
    INT,
    BOOLEAN,
    VOID,
    OMEGA; // Represents undefined/unassigned type

    /**
     * Checks if a runtime value is compatible with this MiniJaja type.
     * null is permitted when a variable is declared without an immediate initial value.
     */
    public boolean isCompatible(Object value) {
        if (value == null) {
            return true;
        }
        return switch (this) {
            case INT -> value instanceof Integer;
            case BOOLEAN -> value instanceof Boolean;
            case VOID -> false;
            case OMEGA -> true;
        };
    }

    /**
     * Infers the MiniJaja Type from a given Java object value.
     */
    public static Type fromValue(Object value) {
        if (value instanceof Integer) {
            return INT;
        } else if (value instanceof Boolean) {
            return BOOLEAN;
        } else if (value == null) {
            return OMEGA;
        }
        throw new IllegalArgumentException("Unsupported value type: " + value.getClass().getName());
    }
}
