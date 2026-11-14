package fr.ufrst.mlinfo.gl.amohamm2.parser;

import fr.ufrst.mlinfo.gl.amohamm2.memory.Type;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Checks names, types, method use, and return statements before interpretation. */
public final class MiniJajaSemanticChecker {

    private MiniJajaSemanticChecker() { }

    public static void check(SimpleNode root) throws MiniJajaSemanticException {
        SimpleNode clazz = root;
        if (root instanceof ASTparseProgram || root instanceof ASTparseClasse) {
            clazz = child(root, 0);
        }
        if (!(clazz instanceof ASTClasse)) {
            throw new MiniJajaSemanticException("Expected a complete class program.");
        }
        new Checker().checkClass(clazz);
    }

    private static SimpleNode child(SimpleNode node, int index) {
        return (SimpleNode) node.jjtGetChild(index);
    }

    private enum Kind { VARIABLE, CONSTANT, ARRAY, METHOD }

    private static final class Symbol {
        private final String name;
        private final Kind kind;
        private final Type type;
        private final List<Type> parameterTypes;

        private Symbol(String name, Kind kind, Type type, List<Type> parameterTypes) {
            this.name = name;
            this.kind = kind;
            this.type = type;
            this.parameterTypes = parameterTypes;
        }
    }

    private static final class Scope {
        private final Scope parent;
        private final Map<String, Symbol> symbols = new HashMap<>();

        private Scope(Scope parent) {
            this.parent = parent;
        }

        private void declare(Symbol symbol) throws MiniJajaSemanticException {
            if (symbols.containsKey(symbol.name)) {
                throw new MiniJajaSemanticException("'" + symbol.name
                        + "' is declared more than once in the same scope.");
            }
            symbols.put(symbol.name, symbol);
        }

        private Symbol lookup(String name) {
            Symbol symbol = symbols.get(name);
            return symbol != null ? symbol : parent == null ? null : parent.lookup(name);
        }
    }

    private static final class Context {
        private final Scope scope;
        private final Type returnType;
        private final Set<Symbol> assignedConstants;
        private final int loopDepth;

        private Context(Scope scope, Type returnType, Set<Symbol> assignedConstants, int loopDepth) {
            this.scope = scope;
            this.returnType = returnType;
            this.assignedConstants = assignedConstants;
            this.loopDepth = loopDepth;
        }

        private Context branch(Set<Symbol> assigned, int depth) {
            return new Context(scope, returnType, assigned, depth);
        }
    }

    private static final class Checker {
        private final Scope classScope = new Scope(null);
        private final List<SimpleNode> declarations = new ArrayList<>();
        private final Set<Symbol> initializedClassConstants = new HashSet<>();

        private void checkClass(SimpleNode clazz) throws MiniJajaSemanticException {
            declarations.addAll(listItems(child(clazz, 1)));

            // Register all class members first so methods can call later declarations.
            for (SimpleNode declaration : declarations) {
                declareClassMember(declaration);
            }

            Context classContext = new Context(classScope, null,
                    new HashSet<>(initializedClassConstants), 0);
            for (SimpleNode declaration : declarations) {
                checkClassDeclaration(declaration, classContext);
            }
            for (SimpleNode declaration : declarations) {
                if (declaration instanceof ASTMethode) checkMethod(declaration);
            }

            SimpleNode main = child(clazz, 2);
            Scope mainScope = new Scope(classScope);
            Context mainContext = new Context(mainScope, null,
                    new HashSet<>(initializedClassConstants), 0);
            checkLocalDeclarations(child(main, 0), mainContext);
            checkInstructions(child(main, 1), mainContext);
        }

        private void declareClassMember(SimpleNode declaration)
                throws MiniJajaSemanticException {
            if (declaration instanceof ASTMethode) {
                Type returnType = typeOf(child(declaration, 0));
                String name = identifier(child(declaration, 1));
                List<Type> parameters = new ArrayList<>();
                for (SimpleNode parameter : listItems(child(declaration, 2))) {
                    parameters.add(typeOf(child(parameter, 0)));
                }
                classScope.declare(new Symbol(name, Kind.METHOD, returnType,
                        List.copyOf(parameters)));
                return;
            }

            if (declaration instanceof ASTVar) {
                Type type = valueType(child(declaration, 0), "variable");
                classScope.declare(new Symbol(identifier(child(declaration, 1)),
                        Kind.VARIABLE, type, List.of()));
            } else if (declaration instanceof ASTCst) {
                Type type = valueType(child(declaration, 0), "constant");
                boolean initialized = !(child(declaration, 2) instanceof ASTOmega);
                Symbol symbol = new Symbol(identifier(child(declaration, 1)), Kind.CONSTANT,
                        type, List.of());
                classScope.declare(symbol);
                if (initialized) initializedClassConstants.add(symbol);
            } else if (declaration instanceof ASTTableau) {
                Type type = valueType(child(declaration, 0), "array element");
                classScope.declare(new Symbol(identifier(child(declaration, 1)),
                        Kind.ARRAY, type, List.of()));
            } else {
                throw error("Unsupported class declaration.");
            }
        }

        private void checkClassDeclaration(SimpleNode declaration, Context context)
                throws MiniJajaSemanticException {
            if (declaration instanceof ASTVar || declaration instanceof ASTCst) {
                SimpleNode initializer = child(declaration, 2);
                if (!(initializer instanceof ASTOmega)) {
                    Type expected = typeOf(child(declaration, 0));
                    requireSame(expected, expressionType(initializer, context), "initializer");
                }
            } else if (declaration instanceof ASTTableau) {
                requireSame(Type.INT, expressionType(child(declaration, 2), context),
                        "array length");
            }
        }

        private void checkMethod(SimpleNode method) throws MiniJajaSemanticException {
            Type returnType = typeOf(child(method, 0));
            Scope methodScope = new Scope(classScope);
            Context context = new Context(methodScope, returnType,
                    new HashSet<>(initializedClassConstants), 0);

            for (SimpleNode parameter : listItems(child(method, 2))) {
                Type type = valueType(child(parameter, 0), "parameter");
                String name = identifier(child(parameter, 1));
                methodScope.declare(new Symbol(name, Kind.VARIABLE, type, List.of()));
            }

            checkLocalDeclarations(child(method, 3), context);
            boolean alwaysReturns = checkInstructions(child(method, 4), context);
            if (returnType != Type.VOID && !alwaysReturns) {
                throw error("Method '" + identifier(child(method, 1))
                        + "' must return a value on every path.");
            }
        }

        private void checkLocalDeclarations(SimpleNode variables, Context context)
                throws MiniJajaSemanticException {
            for (SimpleNode declaration : listItems(variables)) {
                if (declaration instanceof ASTVar) {
                    Type type = valueType(child(declaration, 0), "variable");
                    SimpleNode initializer = child(declaration, 2);
                    if (!(initializer instanceof ASTOmega)) {
                        requireSame(type, expressionType(initializer, context), "initializer");
                    }
                    context.scope.declare(new Symbol(identifier(child(declaration, 1)),
                            Kind.VARIABLE, type, List.of()));
                } else if (declaration instanceof ASTCst) {
                    Type type = valueType(child(declaration, 0), "constant");
                    SimpleNode initializer = child(declaration, 2);
                    boolean initialized = !(initializer instanceof ASTOmega);
                    if (initialized) {
                        requireSame(type, expressionType(initializer, context), "initializer");
                    }
                    Symbol symbol = new Symbol(identifier(child(declaration, 1)),
                            Kind.CONSTANT, type, List.of());
                    context.scope.declare(symbol);
                    if (initialized) context.assignedConstants.add(symbol);
                } else if (declaration instanceof ASTTableau) {
                    Type type = valueType(child(declaration, 0), "array element");
                    requireSame(Type.INT, expressionType(child(declaration, 2), context),
                            "array length");
                    context.scope.declare(new Symbol(identifier(child(declaration, 1)),
                            Kind.ARRAY, type, List.of()));
                } else {
                    throw error("Unsupported local declaration.");
                }
            }
        }

        private boolean checkInstructions(SimpleNode instructions, Context context)
                throws MiniJajaSemanticException {
            boolean alwaysReturns = false;
            for (SimpleNode instruction : listItems(instructions)) {
                boolean returns = checkInstruction(instruction, context);
                if (!alwaysReturns) alwaysReturns = returns;
            }
            return alwaysReturns;
        }

        private boolean checkInstruction(SimpleNode instruction, Context context)
                throws MiniJajaSemanticException {
            if (instruction instanceof ASTAffectation) {
                SimpleNode target = child(instruction, 0);
                Type valueType = expressionType(child(instruction, 1), context);
                Type targetType = checkTarget(target, context, false);
                requireSame(targetType, valueType, "assignment");
                return false;
            }
            if (instruction instanceof ASTSomme) {
                Type targetType = checkTarget(child(instruction, 0), context, true);
                requireSame(Type.INT, targetType, "'+='");
                requireSame(Type.INT, expressionType(child(instruction, 1), context), "'+='");
                return false;
            }
            if (instruction instanceof ASTIncrement) {
                requireSame(Type.INT, checkTarget(child(instruction, 0), context, true), "'++'");
                return false;
            }
            if (instruction instanceof ASTAppelI) {
                checkCall(instruction, context, false);
                return false;
            }
            if (instruction instanceof ASTRetour) {
                if (context.returnType == null) {
                    throw error("'return' can only appear inside a method.");
                }
                if (context.returnType == Type.VOID) {
                    throw error("Void methods cannot return a value.");
                }
                requireSame(context.returnType, expressionType(child(instruction, 0), context),
                        "return value");
                return true;
            }
            if (instruction instanceof ASTEcrire || instruction instanceof ASTEcrireln) {
                SimpleNode value = child(instruction, 0);
                if (!(value instanceof ASTChaine)) expressionType(value, context);
                return false;
            }
            if (instruction instanceof ASTSi) {
                requireSame(Type.BOOLEAN, expressionType(child(instruction, 0), context),
                        "if condition");
                Set<Symbol> before = new HashSet<>(context.assignedConstants);
                Context thenContext = context.branch(new HashSet<>(before), context.loopDepth);
                boolean thenReturns = checkInstructions(child(instruction, 1), thenContext);
                if (instruction.jjtGetNumChildren() == 2) {
                    context.assignedConstants.retainAll(thenContext.assignedConstants);
                    return false;
                }
                Context elseContext = context.branch(new HashSet<>(before), context.loopDepth);
                boolean elseReturns = checkInstructions(child(instruction, 2), elseContext);
                context.assignedConstants.clear();
                if (thenReturns && !elseReturns) {
                    context.assignedConstants.addAll(elseContext.assignedConstants);
                } else if (!thenReturns && elseReturns) {
                    context.assignedConstants.addAll(thenContext.assignedConstants);
                } else {
                    context.assignedConstants.addAll(thenContext.assignedConstants);
                    context.assignedConstants.retainAll(elseContext.assignedConstants);
                }
                return thenReturns && elseReturns;
            }
            if (instruction instanceof ASTTantque) {
                requireSame(Type.BOOLEAN, expressionType(child(instruction, 0), context),
                        "while condition");
                Context loopContext = context.branch(new HashSet<>(context.assignedConstants),
                        context.loopDepth + 1);
                checkInstructions(child(instruction, 1), loopContext);
                return false;
            }
            throw error("Unsupported instruction '" + instruction.getClass().getSimpleName() + "'.");
        }

        private Type checkTarget(SimpleNode target, Context context, boolean compound)
                throws MiniJajaSemanticException {
            if (target instanceof ASTTab) {
                return expressionType(target, context);
            }
            if (!(target instanceof ASTIdent)) {
                throw error("Invalid assignment target.");
            }
            Symbol symbol = requireSymbol(identifier(target), context.scope);
            if (symbol.kind == Kind.ARRAY) {
                throw error("Array '" + symbol.name + "' must be indexed when assigned.");
            }
            if (symbol.kind == Kind.METHOD) {
                throw error("Method '" + symbol.name + "' cannot be assigned.");
            }
            if (symbol.kind == Kind.CONSTANT) {
                if (compound) throw error("Constant '" + symbol.name + "' cannot be modified with this operator.");
                if (context.assignedConstants.contains(symbol)) {
                    throw error("Constant '" + symbol.name + "' cannot be reassigned.");
                }
                if (context.loopDepth > 0) {
                    throw error("An uninitialized constant cannot be assigned inside a loop.");
                }
                context.assignedConstants.add(symbol);
            }
            return symbol.type;
        }

        private Type expressionType(SimpleNode expression, Context context)
                throws MiniJajaSemanticException {
            if (expression instanceof ASTNbre) return Type.INT;
            if (expression instanceof ASTVrai || expression instanceof ASTFaux) return Type.BOOLEAN;
            if (expression instanceof ASTIdent) {
                Symbol symbol = requireSymbol(identifier(expression), context.scope);
                if (symbol.kind == Kind.ARRAY) {
                    throw error("Array '" + symbol.name + "' must be indexed to read an element.");
                }
                if (symbol.kind == Kind.METHOD) {
                    throw error("Method '" + symbol.name + "' must be called.");
                }
                return symbol.type;
            }
            if (expression instanceof ASTTab) {
                String name = identifier(child(expression, 0));
                Symbol symbol = requireSymbol(name, context.scope);
                if (symbol.kind != Kind.ARRAY) {
                    throw error("'" + name + "' is not an array.");
                }
                requireSame(Type.INT, expressionType(child(expression, 1), context), "array index");
                return symbol.type;
            }
            if (expression instanceof ASTLongueur) {
                String name = identifier(child(expression, 0));
                Symbol symbol = requireSymbol(name, context.scope);
                if (symbol.kind != Kind.ARRAY) {
                    throw error("length(...) requires an array; '" + name + "' is not an array.");
                }
                return Type.INT;
            }
            if (expression instanceof ASTAppelE) return checkCall(expression, context, true);
            if (expression instanceof ASTPlus || expression instanceof ASTMoins
                    || expression instanceof ASTMult || expression instanceof ASTDiv) {
                requireSame(Type.INT, expressionType(child(expression, 0), context), "arithmetic operator");
                requireSame(Type.INT, expressionType(child(expression, 1), context), "arithmetic operator");
                return Type.INT;
            }
            if (expression instanceof ASTGreaterThan) {
                requireSame(Type.INT, expressionType(child(expression, 0), context), "'>'");
                requireSame(Type.INT, expressionType(child(expression, 1), context), "'>'");
                return Type.BOOLEAN;
            }
            if (expression instanceof ASTEqual) {
                Type left = expressionType(child(expression, 0), context);
                Type right = expressionType(child(expression, 1), context);
                if (left != right || (left != Type.INT && left != Type.BOOLEAN)) {
                    throw error("'==' requires two values of the same scalar type.");
                }
                return Type.BOOLEAN;
            }
            if (expression instanceof ASTEt || expression instanceof ASTOu) {
                requireSame(Type.BOOLEAN, expressionType(child(expression, 0), context), "logical operator");
                requireSame(Type.BOOLEAN, expressionType(child(expression, 1), context), "logical operator");
                return Type.BOOLEAN;
            }
            if (expression instanceof ASTNon) {
                requireSame(Type.BOOLEAN, expressionType(child(expression, 0), context), "'!'");
                return Type.BOOLEAN;
            }
            if (expression instanceof ASTMoinsUnaire) {
                requireSame(Type.INT, expressionType(child(expression, 0), context), "unary '-'");
                return Type.INT;
            }
            throw error("Unsupported expression '" + expression.getClass().getSimpleName() + "'.");
        }

        private Type checkCall(SimpleNode call, Context context, boolean expression)
                throws MiniJajaSemanticException {
            String name = identifier(child(call, 0));
            Symbol method = requireSymbol(name, context.scope);
            if (method.kind != Kind.METHOD) {
                throw error("'" + name + "' is not a method.");
            }
            List<SimpleNode> arguments = listItems(child(call, 1));
            if (arguments.size() != method.parameterTypes.size()) {
                throw error("Method '" + name + "' expects " + method.parameterTypes.size()
                        + " argument(s), received " + arguments.size() + ".");
            }
            for (int i = 0; i < arguments.size(); i++) {
                requireSame(method.parameterTypes.get(i), expressionType(arguments.get(i), context),
                        "argument " + (i + 1) + " of method '" + name + "'");
            }
            if (expression && method.type == Type.VOID) {
                throw error("Void method '" + name + "' cannot be used as an expression.");
            }
            return method.type;
        }

        private Symbol requireSymbol(String name, Scope scope) throws MiniJajaSemanticException {
            Symbol symbol = scope.lookup(name);
            if (symbol == null) throw error("Identifier '" + name + "' is not declared.");
            return symbol;
        }

        private static Type valueType(SimpleNode node, String description)
                throws MiniJajaSemanticException {
            Type type = typeOf(node);
            if (type != Type.INT && type != Type.BOOLEAN) {
                throw error("A " + description + " must have type int or boolean.");
            }
            return type;
        }

        private static Type typeOf(SimpleNode node) throws MiniJajaSemanticException {
            if (node instanceof ASTRien) return Type.VOID;
            if (node.jjtGetValue() instanceof Type type) return type;
            throw error("Invalid type AST node.");
        }

        private static String identifier(SimpleNode node) throws MiniJajaSemanticException {
            if (node instanceof ASTIdent && node.jjtGetValue() instanceof String name) return name;
            throw error("Invalid identifier AST node.");
        }

        private static void requireSame(Type expected, Type actual, String context)
                throws MiniJajaSemanticException {
            if (expected != actual) {
                throw error("Type error in " + context + ": expected " + expected
                        + ", found " + actual + ".");
            }
        }

        private static List<SimpleNode> listItems(SimpleNode list) {
            List<SimpleNode> items = new ArrayList<>();
            appendListItems(list, items);
            return items;
        }

        private static void appendListItems(SimpleNode list, List<SimpleNode> items) {
            if (list instanceof ASTVnil || list instanceof ASTEnil
                    || list instanceof ASTInil || list instanceof ASTExnil) return;
            if (list instanceof ASTDecls || list instanceof ASTVars || list instanceof ASTEntetes
                    || list instanceof ASTInstrs || list instanceof ASTListexp) {
                if (list.jjtGetNumChildren() == 0) return;
                items.add(child(list, 0));
                if (list.jjtGetNumChildren() > 1) appendListItems(child(list, 1), items);
                return;
            }
            items.add(list);
        }

        private static MiniJajaSemanticException error(String message) {
            return new MiniJajaSemanticException(message);
        }
    }
}
