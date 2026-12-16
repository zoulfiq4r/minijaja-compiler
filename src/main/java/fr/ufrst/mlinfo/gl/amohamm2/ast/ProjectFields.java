package fr.ufrst.mlinfo.gl.amohamm2.ast;

import fr.ufrst.mlinfo.gl.amohamm2.parser.*;

import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static fr.ufrst.mlinfo.gl.amohamm2.ast.AstSupport.*;

/** Resolves fields that share a spelling across classes in the common runtime stack. */
public final class ProjectFields {
    private final Map<SimpleNode, String> bindings = new IdentityHashMap<>();

    public String name(SimpleNode id) {
        return bindings.getOrDefault(id, identifier(id));
    }

    public ProjectFields(List<SimpleNode> classes) {
        if (classes.size() < 2) return;
        Map<String, SimpleNode> owners = new HashMap<>();
        Set<String> shared = new HashSet<>();
        for (SimpleNode owner : classes) {
            for (SimpleNode declaration : listItems(child(owner, 1))) {
                if (declaration instanceof ASTMethode) continue;
                String field = identifier(child(declaration, 1));
                SimpleNode previous = owners.putIfAbsent(field, owner);
                if (previous != null && previous != owner) shared.add(field);
            }
        }
        if (shared.isEmpty()) return;

        Set<String> reserved = new HashSet<>();
        for (SimpleNode owner : classes) collectNames(owner, reserved);
        for (SimpleNode owner : classes) {
            Map<String, String> names = new HashMap<>();
            for (SimpleNode declaration : listItems(child(owner, 1))) {
                if (declaration instanceof ASTMethode) continue;
                String field = identifier(child(declaration, 1));
                if (!shared.contains(field) || names.containsKey(field)) continue;
                String key = identifier(child(owner, 0)) + "_" + field;
                while (!reserved.add(key)) key += "_";
                names.put(field, key);
            }
            if (!names.isEmpty()) {
                bind(child(owner, 1), names);
                bind(child(owner, 2), names);
            }
        }
    }

    private static void collectNames(SimpleNode node, Set<String> reserved) {
        if (node instanceof ASTIdent) reserved.add(identifier(node));
        for (int i = 0; i < node.jjtGetNumChildren(); i++) collectNames(child(node, i), reserved);
    }

    private void bind(SimpleNode node, Map<String, String> names) {
        if (node instanceof ASTIdent) {
            String key = names.get(identifier(node));
            if (key != null) bindings.put(node, key);
        } else if (node instanceof ASTMethode || node instanceof ASTMain) {
            Map<String, String> visible = new HashMap<>(names);
            if (node instanceof ASTMethode) {
                for (SimpleNode parameter : listItems(child(node, 2))) {
                    visible.remove(identifier(child(parameter, 1)));
                }
            }
            int locals = node instanceof ASTMethode ? 3 : 0;
            for (SimpleNode local : listItems(child(node, locals))) {
                // Initializers can still reference the field that the local will shadow.
                for (int i = 2; i < local.jjtGetNumChildren(); i++) bind(child(local, i), visible);
                visible.remove(identifier(child(local, 1)));
            }
            bind(child(node, locals + 1), visible);
        } else {
            for (int i = 0; i < node.jjtGetNumChildren(); i++) bind(child(node, i), names);
        }
    }
}
