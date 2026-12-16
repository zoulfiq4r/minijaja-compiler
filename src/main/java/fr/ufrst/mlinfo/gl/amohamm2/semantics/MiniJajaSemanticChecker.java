package fr.ufrst.mlinfo.gl.amohamm2.semantics;

import fr.ufrst.mlinfo.gl.amohamm2.ast.AstSupport;
import fr.ufrst.mlinfo.gl.amohamm2.ast.ProjectFields;
import fr.ufrst.mlinfo.gl.amohamm2.memory.Type;
import fr.ufrst.mlinfo.gl.amohamm2.parser.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Semantic-analysis visitor for a complete MiniJaja program. */
public final class MiniJajaSemanticChecker implements MiniJajaParserVisitor {
    private ProjectFields projectFields = new ProjectFields(List.of());

    private enum Kind { VARIABLE, CONSTANT, ARRAY, METHOD }
    private enum Mode { REGISTER_METHODS, CLASS_FIELDS, LOCAL_DECLARATIONS, CHECK_METHODS, CHECK_MAIN }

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

        private Scope(Scope parent) { this.parent = parent; }

        private Symbol lookup(String name) {
            Symbol symbol = symbols.get(name);
            return symbol != null ? symbol : parent == null ? null : parent.lookup(name);
        }
    }

    private static final class Context {
        private final Scope scope;
        private final Type returnType;
        private final Set<Symbol> assignedConstants;
        private final Set<Symbol> initializedVariables;
        private final int loopDepth;
        private final Mode mode;

        private Context(Scope scope, Type returnType, Set<Symbol> assignedConstants,
                        Set<Symbol> initializedVariables, int loopDepth, Mode mode) {
            this.scope = scope;
            this.returnType = returnType;
            this.assignedConstants = assignedConstants;
            this.initializedVariables = initializedVariables;
            this.loopDepth = loopDepth;
            this.mode = mode;
        }

        private Context withMode(Mode nextMode) {
            return new Context(scope, returnType, assignedConstants, initializedVariables, loopDepth, nextMode);
        }

        private Context branch(Set<Symbol> assigned, Set<Symbol> initialized, int nextLoopDepth) {
            return new Context(scope, returnType, assigned, initialized, nextLoopDepth, mode);
        }
    }

    private record TargetContext(Context context, boolean compound) { }
    private record ParameterContext(Scope scope, Set<Symbol> initializedVariables) { }

    private static final class SemanticFailure extends RuntimeException {
        private final MiniJajaSemanticException semanticException;

        private SemanticFailure(String message, SimpleNode node) {
            Token token = node == null ? null : node.jjtGetFirstToken();
            semanticException = new MiniJajaSemanticException(message,
                    token == null ? 0 : token.beginLine,
                    token == null ? 0 : token.beginColumn);
        }
    }

    /** Checks that {@code root} is a complete, valid MiniJaja class program. */
    public static void check(SimpleNode root) throws MiniJajaSemanticException {
        new MiniJajaSemanticChecker().checkRoot(root);
    }

    private void checkRoot(SimpleNode root) throws MiniJajaSemanticException {
        try {
            root.jjtAccept(this, null);
        } catch (SemanticFailure failure) {
            throw failure.semanticException;
        }
    }

    private static Context context(Object data) {
        if (data instanceof Context context) return context;
        throw failure("Invalid semantic-analysis context.");
    }

    private static SemanticFailure failure(String message) {
        return new SemanticFailure(message, null);
    }

    private static SemanticFailure failure(String message, SimpleNode node) {
        return new SemanticFailure(message, node);
    }

    private void declare(Scope scope, Symbol symbol, SimpleNode node) {
        String key = projectFields.name(node);
        if (scope.symbols.containsKey(key) || scope.symbols.containsKey(symbol.name)) {
            throw failure("'" + symbol.name + "' is declared more than once in the same scope.", node);
        }
        scope.symbols.put(key, symbol);
    }

    private Symbol requireSymbol(String name, Scope scope, SimpleNode node) {
        Symbol symbol = scope.lookup(projectFields.name(node));
        if (symbol == null) throw failure("Identifier '" + name + "' is not declared.", node);
        return symbol;
    }

    private static void requireSame(Type expected, Type actual, String use, SimpleNode node) {
        if (expected != actual) {
            throw failure("Type error in " + use + ": expected " + expected + ", found " + actual + ".", node);
        }
    }

    private static Type valueType(SimpleNode node, String description) {
        Type type = AstSupport.typeOf(node);
        if (type != Type.INT && type != Type.BOOLEAN) {
            throw failure("A " + description + " must have type int or boolean.", node);
        }
        return type;
    }

    private Type expressionType(SimpleNode expression, Context context) {
        Object result = expression.jjtAccept(this, context);
        if (result instanceof Type type) return type;
        throw failure("Expected an expression node.");
    }

    private Type targetType(SimpleNode target, Context context, boolean compound) {
        Object result = target.jjtAccept(this, new TargetContext(context, compound));
        if (result instanceof Type type) return type;
        throw failure("Invalid assignment target.");
    }

    private boolean alwaysReturns(SimpleNode instructions, Context context) {
        Object result = instructions.jjtAccept(this, context);
        return result instanceof Boolean value && value;
    }

    private Type checkCall(SimpleNode call, Context context, boolean valueRequired) {
        String name = AstSupport.identifier(AstSupport.child(call, 0));
        SimpleNode methodName = AstSupport.child(call, 0);
        Symbol method = requireSymbol(name, context.scope, methodName);
        if (method.kind != Kind.METHOD) throw failure("'" + name + "' is not a method.", methodName);

        List<SimpleNode> arguments = AstSupport.listItems(AstSupport.child(call, 1));
        if (arguments.size() != method.parameterTypes.size()) {
            throw failure("Method '" + name + "' expects " + method.parameterTypes.size()
                    + " argument(s), received " + arguments.size() + ".", methodName);
        }
        for (int index = 0; index < arguments.size(); index++) {
            requireSame(method.parameterTypes.get(index), expressionType(arguments.get(index), context),
                    "argument " + (index + 1) + " of method '" + name + "'", arguments.get(index));
        }
        if (valueRequired && method.type == Type.VOID) {
            throw failure("Void method '" + name + "' cannot be used as an expression.", methodName);
        }
        return method.type;
    }

    private void registerMethod(SimpleNode method, Scope classScope) {
        List<Type> parameterTypes = new ArrayList<>();
        for (SimpleNode parameter : AstSupport.listItems(AstSupport.child(method, 2))) {
            parameterTypes.add(valueType(AstSupport.child(parameter, 0), "parameter"));
        }
        declare(classScope, new Symbol(AstSupport.identifier(AstSupport.child(method, 1)), Kind.METHOD,
                AstSupport.typeOf(AstSupport.child(method, 0)), List.copyOf(parameterTypes)), AstSupport.child(method, 1));
    }

    private void checkMethod(SimpleNode method, Scope classScope, Set<Symbol> assignedClassConstants,
                             Set<Symbol> initializedClassVariables) {
        Scope methodScope = new Scope(classScope);
        Set<Symbol> initializedVariables = new HashSet<>(initializedClassVariables);
        for (SimpleNode parameter : AstSupport.listItems(AstSupport.child(method, 2))) {
            parameter.jjtAccept(this, new ParameterContext(methodScope, initializedVariables));
        }
        Type returnType = AstSupport.typeOf(AstSupport.child(method, 0));
        Context methodContext = new Context(methodScope, returnType,
                new HashSet<>(assignedClassConstants), initializedVariables, 0, Mode.LOCAL_DECLARATIONS);
        AstSupport.child(method, 3).jjtAccept(this, methodContext);
        boolean returns = alwaysReturns(AstSupport.child(method, 4),
                methodContext.withMode(Mode.CHECK_METHODS));
        if (returnType != Type.VOID && !returns) {
                throw failure("Method '" + AstSupport.identifier(AstSupport.child(method, 1))
                    + "' must return a value on every path.", method);
        }
    }

    @Override public Object visit(SimpleNode node, Object data) {
        throw failure("Unsupported AST node '" + node.getClass().getSimpleName() + "'.");
    }
    @Override public Object visit(ASTparse node, Object data) { throw failure("Expected a complete class program."); }
    @Override public Object visit(ASTparseProgram node, Object data) {
        if (node.jjtGetNumChildren() == 1) return AstSupport.child(node, 0).jjtAccept(this, null);
        List<SimpleNode> classes = new ArrayList<>();
        Set<String> classNames = new HashSet<>();
        for (int index = 0; index < node.jjtGetNumChildren(); index++) {
            SimpleNode classNode = AstSupport.child(node, index);
            String className = AstSupport.identifier(AstSupport.child(classNode, 0));
            if (!classNames.add(className)) throw failure("Class '" + className + "' is declared more than once.", classNode);
            classes.add(classNode);
        }

        projectFields = new ProjectFields(classes);
        Scope projectScope = new Scope(null);
        Context registration = new Context(projectScope, null, new HashSet<>(), new HashSet<>(),
                0, Mode.REGISTER_METHODS);
        for (SimpleNode classNode : classes) {
            for (SimpleNode declaration : AstSupport.listItems(AstSupport.child(classNode, 1))) {
                declaration.jjtAccept(this, registration);
            }
        }
        Context fields = new Context(projectScope, null, new HashSet<>(), new HashSet<>(),
                0, Mode.CLASS_FIELDS);
        for (SimpleNode classNode : classes) {
            for (SimpleNode declaration : AstSupport.listItems(AstSupport.child(classNode, 1))) {
                declaration.jjtAccept(this, fields);
            }
        }
        Context methods = new Context(projectScope, null, new HashSet<>(fields.assignedConstants),
                new HashSet<>(fields.initializedVariables), 0, Mode.CHECK_METHODS);
        for (SimpleNode classNode : classes) {
            for (SimpleNode declaration : AstSupport.listItems(AstSupport.child(classNode, 1))) {
                declaration.jjtAccept(this, methods);
            }
        }
        for (SimpleNode classNode : classes) {
            AstSupport.child(classNode, 2).jjtAccept(this, new Context(new Scope(projectScope), null,
                    new HashSet<>(fields.assignedConstants), new HashSet<>(fields.initializedVariables),
                    0, Mode.CHECK_MAIN));
        }
        return null;
    }
    @Override public Object visit(ASTparseClasse node, Object data) { return AstSupport.child(node, 0).jjtAccept(this, null); }

    @Override
    public Object visit(ASTClasse node, Object data) {
        if (data != null) throw failure("A class cannot appear in this context.");
        Scope classScope = new Scope(null);
        List<SimpleNode> declarations = AstSupport.listItems(AstSupport.child(node, 1));
        Context registration = new Context(classScope, null, new HashSet<>(), new HashSet<>(),
                0, Mode.REGISTER_METHODS);
        for (SimpleNode declaration : declarations) declaration.jjtAccept(this, registration);

        Context fields = new Context(classScope, null, new HashSet<>(), new HashSet<>(), 0, Mode.CLASS_FIELDS);
        // Match the interpreter: fields become visible only after their own initializer.
        for (SimpleNode declaration : declarations) declaration.jjtAccept(this, fields);

        Context methods = new Context(classScope, null, new HashSet<>(fields.assignedConstants),
                new HashSet<>(fields.initializedVariables), 0, Mode.CHECK_METHODS);
        for (SimpleNode declaration : declarations) declaration.jjtAccept(this, methods);

        AstSupport.child(node, 2).jjtAccept(this, new Context(new Scope(classScope), null,
                new HashSet<>(fields.assignedConstants), new HashSet<>(fields.initializedVariables),
                0, Mode.CHECK_MAIN));
        return null;
    }

    @Override public Object visit(ASTDecls node, Object data) {
        for (SimpleNode declaration : AstSupport.listItems(node)) declaration.jjtAccept(this, data);
        return null;
    }
    @Override public Object visit(ASTVnil node, Object data) { return null; }
    @Override public Object visit(ASTEnil node, Object data) { return null; }
    @Override public Object visit(ASTInil node, Object data) { return Boolean.FALSE; }
    @Override public Object visit(ASTExnil node, Object data) { return null; }
    @Override public Object visit(ASTOmega node, Object data) { return null; }

    @Override
    public Object visit(ASTMethode node, Object data) {
        Context context = context(data);
        if (context.mode == Mode.REGISTER_METHODS) registerMethod(node, context.scope);
        else if (context.mode == Mode.CHECK_METHODS) {
            checkMethod(node, context.scope, context.assignedConstants, context.initializedVariables);
        }
        return null;
    }

    @Override
    public Object visit(ASTVar node, Object data) {
        Context context = context(data);
        if (context.mode != Mode.CLASS_FIELDS && context.mode != Mode.LOCAL_DECLARATIONS) return null;
        Type type = valueType(AstSupport.child(node, 0), "variable");
        SimpleNode initializer = AstSupport.child(node, 2);
        if (!(initializer instanceof ASTOmega)) requireSame(type, expressionType(initializer, context), "initializer", initializer);
        Symbol variable = new Symbol(AstSupport.identifier(AstSupport.child(node, 1)),
                Kind.VARIABLE, type, List.of());
        declare(context.scope, variable, AstSupport.child(node, 1));
        if (!(initializer instanceof ASTOmega) || context.mode == Mode.CLASS_FIELDS) {
            // Methods can assign class fields. Their actual initialization is checked on read
            // by Memory, while locals must be definitely assigned within this method.
            context.initializedVariables.add(variable);
        }
        return null;
    }

    @Override
    public Object visit(ASTCst node, Object data) {
        Context context = context(data);
        if (context.mode != Mode.CLASS_FIELDS && context.mode != Mode.LOCAL_DECLARATIONS) return null;
        Type type = valueType(AstSupport.child(node, 0), "constant");
        SimpleNode initializer = AstSupport.child(node, 2);
        if (!(initializer instanceof ASTOmega)) requireSame(type, expressionType(initializer, context), "initializer", initializer);
        Symbol constant = new Symbol(AstSupport.identifier(AstSupport.child(node, 1)), Kind.CONSTANT, type, List.of());
        declare(context.scope, constant, AstSupport.child(node, 1));
        if (!(initializer instanceof ASTOmega)) context.assignedConstants.add(constant);
        return null;
    }

    @Override
    public Object visit(ASTTableau node, Object data) {
        Context context = context(data);
        if (context.mode != Mode.CLASS_FIELDS && context.mode != Mode.LOCAL_DECLARATIONS) return null;
        requireSame(Type.INT, expressionType(AstSupport.child(node, 2), context), "array length", AstSupport.child(node, 2));
        Type elementType = valueType(AstSupport.child(node, 0), "array element");
        SimpleNode initializer = AstSupport.child(node, 3);
        if (initializer instanceof ASTArrayInit) {
            for (SimpleNode value : AstSupport.listItems(AstSupport.child(initializer, 0))) {
                requireSame(elementType, expressionType(value, context), "array initializer", value);
            }
        }
        declare(context.scope, new Symbol(AstSupport.identifier(AstSupport.child(node, 1)), Kind.ARRAY,
                elementType, List.of()), AstSupport.child(node, 1));
        return null;
    }

    @Override
    public Object visit(ASTMain node, Object data) {
        Context context = context(data);
        AstSupport.child(node, 0).jjtAccept(this, context.withMode(Mode.LOCAL_DECLARATIONS));
        return AstSupport.child(node, 1).jjtAccept(this, context.withMode(Mode.CHECK_MAIN));
    }

    @Override public Object visit(ASTVars node, Object data) {
        for (SimpleNode declaration : AstSupport.listItems(node)) declaration.jjtAccept(this, data);
        return null;
    }
    @Override public Object visit(ASTEntetes node, Object data) { return null; }

    @Override
    public Object visit(ASTEntete node, Object data) {
        if (!(data instanceof ParameterContext context)) return null;
        Symbol parameter = new Symbol(AstSupport.identifier(AstSupport.child(node, 1)), Kind.VARIABLE,
                valueType(AstSupport.child(node, 0), "parameter"), List.of());
        declare(context.scope, parameter, AstSupport.child(node, 1));
        context.initializedVariables.add(parameter);
        return null;
    }
    @Override public Object visit(ASTRien node, Object data) { return Type.VOID; }
    @Override public Object visit(ASTEntier node, Object data) { return Type.INT; }
    @Override public Object visit(ASTBooleen node, Object data) { return Type.BOOLEAN; }

    @Override
    public Object visit(ASTInstrs node, Object data) {
        Context context = context(data);
        boolean returns = false;
        for (SimpleNode instruction : AstSupport.listItems(node)) {
            Object result = instruction.jjtAccept(this, context);
            if (!returns && result instanceof Boolean instructionReturns) returns = instructionReturns;
        }
        return returns;
    }

    @Override public Object visit(ASTAffectation node, Object data) {
        Context context = context(data);
        SimpleNode target = AstSupport.child(node, 0);
        SimpleNode value = AstSupport.child(node, 1);
        if (target instanceof ASTIdent) {
            Symbol targetSymbol = requireSymbol(AstSupport.identifier(target), context.scope, target);
            if (targetSymbol.kind == Kind.ARRAY) {
                if (!(value instanceof ASTIdent)) {
                    throw failure("Array '" + targetSymbol.name + "' can only be assigned from another array.");
                }
                Symbol valueSymbol = requireSymbol(AstSupport.identifier(value), context.scope, value);
                if (valueSymbol.kind != Kind.ARRAY) {
                    throw failure("Array '" + targetSymbol.name + "' can only be assigned from another array.");
                }
                requireSame(targetSymbol.type, valueSymbol.type, "array assignment", value);
                return Boolean.FALSE;
            }
        }
        requireSame(targetType(target, context, false), expressionType(value, context), "assignment", value);
        markInitialized(target, context);
        return Boolean.FALSE;
    }
    @Override public Object visit(ASTSomme node, Object data) {
        Context context = context(data);
        SimpleNode target = AstSupport.child(node, 0);
        requireSame(Type.INT, targetType(target, context, true), "'+='", target);
        requireSame(Type.INT, expressionType(AstSupport.child(node, 1), context), "'+='", AstSupport.child(node, 1));
        markInitialized(target, context);
        return Boolean.FALSE;
    }
    @Override public Object visit(ASTIncrement node, Object data) {
        Context context = context(data);
        SimpleNode target = AstSupport.child(node, 0);
        requireSame(Type.INT, targetType(target, context, true), "'++'", target);
        markInitialized(target, context);
        return Boolean.FALSE;
    }
    @Override public Object visit(ASTAppelI node, Object data) { checkCall(node, context(data), false); return Boolean.FALSE; }
    @Override public Object visit(ASTRetour node, Object data) {
        Context context = context(data);
        if (context.returnType == null) throw failure("'return' can only appear inside a method.", node);
        if (context.returnType == Type.VOID) throw failure("Void methods cannot return a value.", node);
        requireSame(context.returnType, expressionType(AstSupport.child(node, 0), context), "return value", AstSupport.child(node, 0));
        return Boolean.TRUE;
    }
    @Override public Object visit(ASTEcrire node, Object data) { checkWrite(node, context(data)); return Boolean.FALSE; }
    @Override public Object visit(ASTEcrireln node, Object data) { checkWrite(node, context(data)); return Boolean.FALSE; }

    private void checkWrite(SimpleNode node, Context context) {
        SimpleNode value = AstSupport.child(node, 0);
        if (!(value instanceof ASTChaine)) expressionType(value, context);
    }

    @Override
    public Object visit(ASTSi node, Object data) {
        Context context = context(data);
        requireSame(Type.BOOLEAN, expressionType(AstSupport.child(node, 0), context), "if condition", AstSupport.child(node, 0));
        Set<Symbol> assignedBefore = new HashSet<>(context.assignedConstants);
        Set<Symbol> initializedBefore = new HashSet<>(context.initializedVariables);
        Context thenContext = context.branch(new HashSet<>(assignedBefore),
                new HashSet<>(initializedBefore), context.loopDepth);
        boolean thenReturns = alwaysReturns(AstSupport.child(node, 1), thenContext);
        if (node.jjtGetNumChildren() == 2) {
            context.assignedConstants.retainAll(thenContext.assignedConstants);
            context.initializedVariables.retainAll(thenContext.initializedVariables);
            return Boolean.FALSE;
        }
        Context elseContext = context.branch(new HashSet<>(assignedBefore),
                new HashSet<>(initializedBefore), context.loopDepth);
        boolean elseReturns = alwaysReturns(AstSupport.child(node, 2), elseContext);
        mergeBranchState(context.assignedConstants, thenContext.assignedConstants,
                elseContext.assignedConstants, thenReturns, elseReturns);
        mergeBranchState(context.initializedVariables, thenContext.initializedVariables,
                elseContext.initializedVariables, thenReturns, elseReturns);
        return thenReturns && elseReturns;
    }

    @Override public Object visit(ASTTantque node, Object data) {
        Context context = context(data);
        requireSame(Type.BOOLEAN, expressionType(AstSupport.child(node, 0), context), "while condition", AstSupport.child(node, 0));
        alwaysReturns(AstSupport.child(node, 1), context.branch(new HashSet<>(context.assignedConstants),
                new HashSet<>(context.initializedVariables), context.loopDepth + 1));
        return Boolean.FALSE;
    }
    @Override public Object visit(ASTListexp node, Object data) { return null; }
    @Override public Object visit(ASTArrayInit node, Object data) { return null; }

    private static void mergeBranchState(Set<Symbol> state, Set<Symbol> thenState, Set<Symbol> elseState,
                                         boolean thenReturns, boolean elseReturns) {
        state.clear();
        if (thenReturns && !elseReturns) state.addAll(elseState);
        else if (!thenReturns && elseReturns) state.addAll(thenState);
        else {
            state.addAll(thenState);
            state.retainAll(elseState);
        }
    }

    private void markInitialized(SimpleNode target, Context context) {
        if (!(target instanceof ASTIdent)) return;
        Symbol symbol = requireSymbol(AstSupport.identifier(target), context.scope, target);
        if (symbol.kind == Kind.VARIABLE) context.initializedVariables.add(symbol);
        else if (symbol.kind == Kind.CONSTANT) context.assignedConstants.add(symbol);
    }

    @Override
    public Object visit(ASTIdent node, Object data) {
        if (data instanceof TargetContext target) return targetIdentifier(node, target);
        Context context = context(data);
        Symbol symbol = requireSymbol(AstSupport.identifier(node), context.scope, node);
        if (symbol.kind == Kind.ARRAY) throw failure("Array '" + symbol.name + "' must be indexed to read an element.", node);
        if (symbol.kind == Kind.METHOD) throw failure("Method '" + symbol.name + "' must be called.", node);
        if (symbol.kind == Kind.VARIABLE && !context.initializedVariables.contains(symbol)) {
            throw failure("Variable '" + symbol.name + "' has not been initialized.", node);
        }
        if (symbol.kind == Kind.CONSTANT && !context.assignedConstants.contains(symbol)) {
            throw failure("Constant '" + symbol.name + "' has not been initialized.", node);
        }
        return symbol.type;
    }

    private Type targetIdentifier(ASTIdent node, TargetContext target) {
        Symbol symbol = requireSymbol(AstSupport.identifier(node), target.context.scope, node);
        if (symbol.kind == Kind.ARRAY) throw failure("Array '" + symbol.name + "' must be indexed when assigned.", node);
        if (symbol.kind == Kind.METHOD) throw failure("Method '" + symbol.name + "' cannot be assigned.", node);
        if (symbol.kind == Kind.VARIABLE && target.compound
                && !target.context.initializedVariables.contains(symbol)) {
            throw failure("Variable '" + symbol.name + "' has not been initialized.", node);
        }
        if (symbol.kind == Kind.CONSTANT) {
            if (target.compound) throw failure("Constant '" + symbol.name + "' cannot be modified with this operator.", node);
            if (target.context.assignedConstants.contains(symbol)) throw failure("Constant '" + symbol.name + "' cannot be reassigned.", node);
            if (target.context.loopDepth > 0) throw failure("An uninitialized constant cannot be assigned inside a loop.", node);
        }
        return symbol.type;
    }

    @Override
    public Object visit(ASTTab node, Object data) {
        Context context = data instanceof TargetContext target ? target.context : context(data);
        SimpleNode identifier = AstSupport.child(node, 0);
        String name = AstSupport.identifier(identifier);
        Symbol symbol = requireSymbol(name, context.scope, identifier);
        if (symbol.kind != Kind.ARRAY) throw failure("'" + name + "' is not an array.", identifier);
        requireSame(Type.INT, expressionType(AstSupport.child(node, 1), context), "array index", AstSupport.child(node, 1));
        return symbol.type;
    }

    @Override public Object visit(ASTLongueur node, Object data) {
        Context context = context(data);
        String name = AstSupport.identifier(AstSupport.child(node, 0));
        SimpleNode identifier = AstSupport.child(node, 0);
        Symbol symbol = requireSymbol(name, context.scope, identifier);
        if (symbol.kind != Kind.ARRAY) throw failure("length(...) requires an array; '" + name + "' is not an array.", identifier);
        return Type.INT;
    }
    @Override public Object visit(ASTAppelE node, Object data) { return checkCall(node, context(data), true); }
    @Override public Object visit(ASTNbre node, Object data) { return Type.INT; }
    @Override public Object visit(ASTVrai node, Object data) { return Type.BOOLEAN; }
    @Override public Object visit(ASTFaux node, Object data) { return Type.BOOLEAN; }
    @Override public Object visit(ASTChaine node, Object data) { return null; }

    @Override public Object visit(ASTPlus node, Object data) { return arithmetic(node, context(data)); }
    @Override public Object visit(ASTMoins node, Object data) { return arithmetic(node, context(data)); }
    @Override public Object visit(ASTMult node, Object data) { return arithmetic(node, context(data)); }
    @Override public Object visit(ASTDiv node, Object data) { return arithmetic(node, context(data)); }
    private Type arithmetic(SimpleNode node, Context context) {
        requireSame(Type.INT, expressionType(AstSupport.child(node, 0), context), "arithmetic operator", AstSupport.child(node, 0));
        requireSame(Type.INT, expressionType(AstSupport.child(node, 1), context), "arithmetic operator", AstSupport.child(node, 1));
        return Type.INT;
    }
    @Override public Object visit(ASTGreaterThan node, Object data) {
        Context context = context(data);
        requireSame(Type.INT, expressionType(AstSupport.child(node, 0), context), "'>'", AstSupport.child(node, 0));
        requireSame(Type.INT, expressionType(AstSupport.child(node, 1), context), "'>'", AstSupport.child(node, 1));
        return Type.BOOLEAN;
    }
    @Override public Object visit(ASTEqual node, Object data) {
        Context context = context(data);
        Type left = expressionType(AstSupport.child(node, 0), context);
        Type right = expressionType(AstSupport.child(node, 1), context);
        if (left != right || (left != Type.INT && left != Type.BOOLEAN)) throw failure("'==' requires two values of the same scalar type.", node);
        return Type.BOOLEAN;
    }
    @Override public Object visit(ASTEt node, Object data) { return logical(node, context(data)); }
    @Override public Object visit(ASTOu node, Object data) { return logical(node, context(data)); }
    private Type logical(SimpleNode node, Context context) {
        requireSame(Type.BOOLEAN, expressionType(AstSupport.child(node, 0), context), "logical operator", AstSupport.child(node, 0));
        requireSame(Type.BOOLEAN, expressionType(AstSupport.child(node, 1), context), "logical operator", AstSupport.child(node, 1));
        return Type.BOOLEAN;
    }
    @Override public Object visit(ASTNon node, Object data) {
        requireSame(Type.BOOLEAN, expressionType(AstSupport.child(node, 0), context(data)), "'!'", AstSupport.child(node, 0));
        return Type.BOOLEAN;
    }
    @Override public Object visit(ASTMoinsUnaire node, Object data) {
        requireSame(Type.INT, expressionType(AstSupport.child(node, 0), context(data)), "unary '-'", AstSupport.child(node, 0));
        return Type.INT;
    }
}
