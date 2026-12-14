import java.util.ArrayList;
import java.util.List;

/**
 * Tree-walking interpreter: executes the syntax tree directly.
 * {@link #evaluate} picks the code for each node by its kind and recursively evaluates
 * the node's children (syntax-directed interpretation). Operations shared with the
 * bytecode {@link VM} live in {@link Ops}.
 *
 * <p>Scoping: each function call gets its own scope; if/while/for blocks do not,
 * so a variable assigned inside a block keeps its value after the block.
 */
public class Interpreter {

    final Environment globals;
    Environment environment;

    public Interpreter() {
        globals = createGlobals();
        environment = globals;
    }

    /** The global scope with the built-in functions; used by both engines. */
    public static Environment createGlobals() {
        Environment env = new Environment(null);
        env.define("range", new RangeFunction());
        env.define("input", new InputFunction());
        env.define("int", new IntFunction());
        env.define("float", new FloatFunction());
        return env;
    }

    /** Runs a whole program (the tree returned by the parser). */
    public void run(ASTNode program) {
        evaluate(program);
    }

    public Object evaluate(ASTNode node) {
        Ops.checkCancelled();
        return switch (node.kind()) {
            case NUMBER -> Ops.parseNumber(((NumberNode) node).token.value);
            case STRING -> ((StringNode) node).token.value;
            case BOOLEAN -> Boolean.parseBoolean(((BooleanNode) node).token.value);
            case IDENTIFIER -> Ops.lookup(environment, ((IdentifierNode) node).identifier.value, node.line);
            case BINARY_OP -> evaluateBinaryOp((BinaryOpNode) node);
            case UNARY_OP -> {
                UnaryOpNode u = (UnaryOpNode) node;
                yield Ops.unary(u.op.value, evaluate(u.operand), node.line);
            }
            case ASSIGNMENT -> {
                AssignmentNode a = (AssignmentNode) node;
                Object value = evaluate(a.value);
                Ops.assign(environment, a.identifier.value, value);
                yield value;
            }
            case INDEX_ASSIGNMENT -> {
                IndexAssignmentNode a = (IndexAssignmentNode) node;
                IndexNode target = (IndexNode) a.getTarget();
                Object list = evaluate(target.getBase());
                Object index = evaluate(target.getIndex());
                Object value = evaluate(a.getValue());
                Ops.setIndex(list, index, value, node.line);
                yield value;
            }
            case FIELD_ASSIGNMENT -> {
                FieldAssignmentNode a = (FieldAssignmentNode) node;
                Object target = evaluate(a.target);
                Object value = evaluate(a.value);
                Ops.setField(target, a.fieldName.value, value, node.line);
                yield value;
            }
            case PRINT -> {
                System.out.println(Ops.format(evaluate(((PrintNode) node).expression)));
                yield null;
            }
            case RETURN -> {
                ReturnNode r = (ReturnNode) node;
                throw new Return(r.expression == null ? null : evaluate(r.expression));
            }
            case BLOCK -> evaluateStatements(((BlockNode) node).statements);
            case IF -> evaluateIf((IfNode) node);
            case WHILE -> evaluateWhile((WhileNode) node);
            case FOR_EACH -> evaluateForEach((ForEachNode) node);
            case FOR -> evaluateFor((ForNode) node);
            case FUNCTION_DEF -> {
                FunctionDefinitionNode f = (FunctionDefinitionNode) node;
                Function function = new Function(f, environment);
                environment.define(f.name.value, function);
                yield function;
            }
            case FUNCTION_CALL -> evaluateFunctionCall((FunctionCallNode) node);
            case CLASS_DEF -> evaluateClassDefinition((ClassDefinitionNode) node);
            case OBJECT_CREATION -> evaluateObjectCreation((ObjectCreationNode) node);
            case METHOD_CALL -> evaluateMethodCall((MethodCallNode) node);
            case LIST -> {
                List<Object> list = new ArrayList<>();
                for (ASTNode element : ((ListNode) node).getElements()) {
                    list.add(evaluate(element));
                }
                yield list;
            }
            case INDEX -> {
                IndexNode i = (IndexNode) node;
                Object base = evaluate(i.getBase());
                yield Ops.index(base, evaluate(i.getIndex()), node.line);
            }
            case SLICE -> {
                SliceNode s = (SliceNode) node;
                Object base = evaluate(s.getTarget());
                Object start = s.getStart() == null ? null : evaluate(s.getStart());
                Object end = s.getEnd() == null ? null : evaluate(s.getEnd());
                Object step = s.getStep() == null ? null : evaluate(s.getStep());
                yield Ops.slice(base, start, end, step, node.line);
            }
            case FIELD_ACCESS -> {
                FieldAccessNode f = (FieldAccessNode) node;
                yield Ops.getField(evaluate(f.target), f.fieldName.value, node.line);
            }
        };
    }

    private Object evaluateStatements(List<ASTNode> statements) {
        Object result = null;
        for (ASTNode statement : statements) {
            result = evaluate(statement);
        }
        return result;
    }

    /** Runs statements in the given scope (used for function bodies). */
    public void executeBlock(List<ASTNode> statements, Environment scope) {
        Environment previous = this.environment;
        try {
            this.environment = scope;
            evaluateStatements(statements);
        } finally {
            this.environment = previous;
        }
    }

    private Object evaluateBinaryOp(BinaryOpNode node) {
        String op = node.op.value;
        // Short-circuit: the right side is only evaluated when it can change the result.
        if (op.equals("and")) {
            return Ops.isTruthy(evaluate(node.left)) && Ops.isTruthy(evaluate(node.right));
        }
        if (op.equals("or")) {
            return Ops.isTruthy(evaluate(node.left)) || Ops.isTruthy(evaluate(node.right));
        }
        Object left = evaluate(node.left);
        Object right = evaluate(node.right);
        return Ops.binary(op, left, right, node.line);
    }

    private Object evaluateIf(IfNode node) {
        if (Ops.isTruthy(evaluate(node.condition))) {
            return evaluate(node.thenBranch);
        } else if (node.elseBranch != null) {
            return evaluate(node.elseBranch);
        }
        return null;
    }

    private Object evaluateWhile(WhileNode node) {
        while (Ops.isTruthy(evaluate(node.condition))) {
            evaluate(node.body);
        }
        return null;
    }

    /** for i = start, end — counts from start to end inclusive, one at a time. */
    private Object evaluateFor(ForNode node) {
        Object startObj = evaluate(node.start);
        Object endObj = evaluate(node.end);
        if (!(startObj instanceof Number start) || !(endObj instanceof Number end)) {
            throw Ops.error(node.line, "For loop: start and end values must be numbers.");
        }
        String name = node.loopVar.value;
        if (!environment.containsLocally(name)) {
            environment.define(name, startObj);
        }
        int last = end.intValue();
        for (int i = start.intValue(); i <= last; i++) {
            Ops.checkCancelled();
            environment.assign(name, (double) i);
            evaluate(node.body);
        }
        return null;
    }

    /** for x in list — the loop variable takes each element in turn. */
    private Object evaluateForEach(ForEachNode node) {
        Object iterable = evaluate(node.getListExpr());
        if (!(iterable instanceof List<?> list)) {
            throw Ops.error(node.line, "For-each loop expects a list after 'in'.");
        }
        String name = node.getLoopVar().value;
        for (int i = 0; i < list.size(); i++) {
            Ops.checkCancelled();
            Ops.assignLoopVariable(environment, name, list.get(i));
            evaluate(node.getBody());
        }
        return null;
    }

    private List<Object> evaluateArguments(List<ASTNode> argumentNodes) {
        List<Object> arguments = new ArrayList<>(argumentNodes.size());
        for (ASTNode arg : argumentNodes) {
            arguments.add(evaluate(arg));
        }
        return arguments;
    }

    private Object evaluateFunctionCall(FunctionCallNode node) {
        String name = node.name.value;
        List<Object> arguments = evaluateArguments(node.arguments);
        Object callee = environment.find(name);
        if (callee != Environment.MISSING) {
            return callValue(callee, name, arguments, null, node.line);
        }
        // Inside a method, a bare call like helper() calls a method of the same object.
        Instance self = Ops.currentInstance(environment);
        if (self != null && self.getMethod(name) != null) {
            return callValue(self.getMethod(name), name, arguments, self, node.line);
        }
        throw Ops.error(node.line, "'" + name + "' is not defined (its definition has not run yet).");
    }

    private Object callValue(Object callee, String name, List<Object> arguments, Instance self, int line) {
        if (callee instanceof Function function) {
            return function.call(this, arguments, self, line);
        }
        if (callee instanceof Callable builtin) {
            return builtin.call(this, arguments);
        }
        if (callee instanceof ClassValue cls) {
            return instantiate(cls, arguments, line);
        }
        throw Ops.error(line, "Attempted to call a non-function: " + name);
    }

    private Object evaluateClassDefinition(ClassDefinitionNode node) {
        ClassValue classValue = new ClassValue(node.name.value);
        for (ASTNode member : node.members) {
            if (member instanceof FunctionDefinitionNode method) {
                classValue.defineMethod(method.name.value, new Function(method, environment));
            } else if (member instanceof AssignmentNode field) {
                classValue.defineField(field.identifier.value, evaluate(field.value));
            }
        }
        environment.define(node.name.value, classValue);
        return classValue;
    }

    private Object evaluateObjectCreation(ObjectCreationNode node) {
        Object classObj = Ops.lookup(environment, node.className.value, node.line);
        if (!(classObj instanceof ClassValue cls)) {
            throw Ops.error(node.line, "Attempted to instantiate non-class: " + node.className.value);
        }
        return instantiate(cls, evaluateArguments(node.arguments), node.line);
    }

    private Instance instantiate(ClassValue cls, List<Object> arguments, int line) {
        UserFunction init = Ops.checkConstructor(cls, arguments, line);
        Instance instance = new Instance(cls);
        if (init != null) {
            ((Function) init).call(this, arguments, instance, line);
        }
        return instance;
    }

    private Object evaluateMethodCall(MethodCallNode node) {
        Object target = evaluate(node.target);
        List<Object> arguments = evaluateArguments(node.arguments);
        Object listResult = Ops.listMethod(target, node.methodName.value, arguments, node.line);
        if (listResult != Ops.NOT_A_LIST_METHOD) {
            return listResult;
        }
        if (!(target instanceof Instance instance)) {
            throw Ops.error(node.line, "Attempted to call method '" + node.methodName.value
                    + "' on " + Ops.typeName(target) + ".");
        }
        UserFunction method = instance.getMethod(node.methodName.value);
        if (method == null) {
            throw Ops.error(node.line, "Method '" + node.methodName.value + "' not found.");
        }
        return ((Function) method).call(this, arguments, instance, node.line);
    }
}
