import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Stack-based virtual machine that runs the bytecode made by {@link BytecodeCompiler}.
 * Each function call runs {@link #execute} with its own operand stack and scope.
 * The fetch-decode-execute loop reads one instruction at a time, works on the operand
 * stack, and follows jumps for if/while/for. Operations are shared with the
 * tree-walking interpreter through {@link Ops}, so both engines print the same output.
 */
public class VM {
    private final Environment globals = Interpreter.createGlobals();
    private long instructionsExecuted = 0;

    /** State of a running "for i = a, b" loop. */
    private static final class RangeState {
        int current;
        final int last;

        RangeState(int current, int last) {
            this.current = current;
            this.last = last;
        }
    }

    /** State of a running "for x in list" loop. */
    private static final class IterState {
        final List<?> list;
        int index = 0;

        IterState(List<?> list) {
            this.list = list;
        }
    }

    /** Compiles and runs a program (the tree returned by the parser). */
    public void run(ASTNode program) {
        run(BytecodeCompiler.compileProgram(program));
    }

    public void run(Chunk main) {
        execute(main, globals);
    }

    /** Number of instructions run so far (shown in the app after a VM run). */
    public long instructionsExecuted() {
        return instructionsExecuted;
    }

    /** Runs one chunk in the given scope and returns its return value. */
    @SuppressWarnings("unchecked")
    private Object execute(Chunk chunk, Environment env) {
        List<Chunk.Instr> code = chunk.code;
        Object[] stack = new Object[16];
        int sp = 0;   // number of values on the stack
        int ip = 0;   // address of the next instruction
        long count = 0;
        try {
            while (true) {
                Chunk.Instr in = code.get(ip++);
                count++;
                if (sp + 2 >= stack.length) {
                    stack = Arrays.copyOf(stack, stack.length * 2);
                }
                switch (in.op) {
                    case CONST -> stack[sp++] = in.arg;
                    case LOAD -> stack[sp++] = Ops.lookup(env, (String) in.arg, in.line);
                    case STORE -> Ops.assign(env, (String) in.arg, stack[--sp]);
                    case POP -> sp--;
                    case PRINT -> System.out.println(Ops.format(stack[--sp]));
                    case BINARY -> {
                        Object right = stack[--sp];
                        Object left = stack[sp - 1];
                        stack[sp - 1] = Ops.binary((String) in.arg, left, right, in.line);
                    }
                    case UNARY -> stack[sp - 1] = Ops.unary((String) in.arg, stack[sp - 1], in.line);
                    case TO_BOOL -> stack[sp - 1] = Ops.isTruthy(stack[sp - 1]);
                    case JUMP -> {
                        if (in.jump < ip) {
                            Ops.checkCancelled(); // a backward jump closes a loop: let Stop work
                        }
                        ip = in.jump;
                    }
                    case JUMP_IF_FALSE -> {
                        if (!Ops.isTruthy(stack[--sp])) ip = in.jump;
                    }
                    case JUMP_IF_TRUE -> {
                        if (Ops.isTruthy(stack[--sp])) ip = in.jump;
                    }
                    case BUILD_LIST -> {
                        int n = (Integer) in.arg;
                        List<Object> list = new ArrayList<>(n);
                        for (int i = sp - n; i < sp; i++) {
                            list.add(stack[i]);
                        }
                        sp -= n;
                        stack = ensure(stack, sp);
                        stack[sp++] = list;
                    }
                    case GET_INDEX -> {
                        Object index = stack[--sp];
                        stack[sp - 1] = Ops.index(stack[sp - 1], index, in.line);
                    }
                    case SET_INDEX -> {
                        Object value = stack[--sp];
                        Object index = stack[--sp];
                        Object list = stack[--sp];
                        Ops.setIndex(list, index, value, in.line);
                    }
                    case SLICE -> {
                        int mask = (Integer) in.arg;
                        Object step = (mask & 4) != 0 ? stack[--sp] : null;
                        Object end = (mask & 2) != 0 ? stack[--sp] : null;
                        Object start = (mask & 1) != 0 ? stack[--sp] : null;
                        stack[sp - 1] = Ops.slice(stack[sp - 1], start, end, step, in.line);
                    }
                    case GET_FIELD -> stack[sp - 1] = Ops.getField(stack[sp - 1], (String) in.arg, in.line);
                    case SET_FIELD -> {
                        Object value = stack[--sp];
                        Object target = stack[--sp];
                        Ops.setField(target, (String) in.arg, value, in.line);
                    }
                    case CALL -> {
                        Object[] a = (Object[]) in.arg;
                        int n = (Integer) a[1];
                        List<Object> args = popArgs(stack, sp, n);
                        sp -= n;
                        stack[sp++] = callNamed(env, (String) a[0], args, in.line);
                    }
                    case CALL_METHOD -> {
                        Object[] a = (Object[]) in.arg;
                        int n = (Integer) a[1];
                        List<Object> args = popArgs(stack, sp, n);
                        sp -= n;
                        Object target = stack[--sp];
                        stack[sp++] = callMethod(target, (String) a[0], args, in.line);
                    }
                    case NEW -> {
                        int n = (Integer) in.arg;
                        List<Object> args = popArgs(stack, sp, n);
                        sp -= n;
                        Object cls = stack[--sp];
                        if (!(cls instanceof ClassValue classValue)) {
                            throw Ops.error(in.line, "Attempted to instantiate non-class.");
                        }
                        stack[sp++] = instantiate(classValue, args, in.line);
                    }
                    case RETURN -> {
                        return stack[--sp];
                    }
                    case RETURN_NONE -> {
                        return null;
                    }
                    case DEF_FUNCTION -> {
                        FunctionProto proto = (FunctionProto) in.arg;
                        env.define(proto.name, new VMFunction(proto, env));
                    }
                    case CLASS_BEGIN -> stack[sp++] = new ClassValue((String) in.arg);
                    case CLASS_FIELD -> {
                        Object value = stack[--sp];
                        ((ClassValue) stack[sp - 1]).defineField((String) in.arg, value);
                    }
                    case CLASS_METHOD -> {
                        FunctionProto proto = (FunctionProto) in.arg;
                        ((ClassValue) stack[sp - 1]).defineMethod(proto.name, new VMFunction(proto, env));
                    }
                    case CLASS_END -> {
                        ClassValue cls = (ClassValue) stack[--sp];
                        env.define(cls.name, cls);
                    }
                    case FOR_RANGE_INIT -> {
                        Object end = stack[--sp];
                        Object start = stack[--sp];
                        if (!(start instanceof Number s) || !(end instanceof Number e)) {
                            throw Ops.error(in.line, "For loop: start and end values must be numbers.");
                        }
                        String name = (String) in.arg;
                        if (!env.containsLocally(name)) {
                            env.define(name, start);
                        }
                        stack[sp++] = new RangeState(s.intValue(), e.intValue());
                    }
                    case FOR_RANGE_NEXT -> {
                        RangeState r = (RangeState) stack[sp - 1];
                        if (r.current <= r.last) {
                            Ops.checkCancelled();
                            env.assign((String) in.arg, (double) r.current);
                            r.current++;
                        } else {
                            sp--;
                            ip = in.jump;
                        }
                    }
                    case GET_ITER -> {
                        Object value = stack[sp - 1];
                        if (!(value instanceof List<?> list)) {
                            throw Ops.error(in.line, "For-each loop expects a list after 'in'.");
                        }
                        stack[sp - 1] = new IterState(list);
                    }
                    case FOR_ITER -> {
                        IterState it = (IterState) stack[sp - 1];
                        if (it.index < it.list.size()) {
                            Ops.checkCancelled();
                            Ops.assignLoopVariable(env, (String) in.arg, it.list.get(it.index++));
                        } else {
                            sp--;
                            ip = in.jump;
                        }
                    }
                }
            }
        } finally {
            instructionsExecuted += count;
        }
    }

    private static Object[] ensure(Object[] stack, int sp) {
        return sp + 2 >= stack.length ? Arrays.copyOf(stack, stack.length * 2) : stack;
    }

    private static List<Object> popArgs(Object[] stack, int sp, int n) {
        List<Object> args = new ArrayList<>(n);
        for (int i = sp - n; i < sp; i++) {
            args.add(stack[i]);
        }
        return args;
    }

    /** A call by name: a function, a built-in, or (inside a method) a method of the same object. */
    private Object callNamed(Environment env, String name, List<Object> args, int line) {
        Ops.checkCancelled();
        Object callee = env.find(name);
        if (callee != Environment.MISSING) {
            return callValue(callee, name, args, null, line);
        }
        Instance self = Ops.currentInstance(env);
        if (self != null && self.getMethod(name) != null) {
            return callValue(self.getMethod(name), name, args, self, line);
        }
        throw Ops.error(line, "'" + name + "' is not defined (its definition has not run yet).");
    }

    private Object callValue(Object callee, String name, List<Object> args, Instance self, int line) {
        if (callee instanceof VMFunction f) {
            return invoke(f, args, self, line);
        }
        if (callee instanceof Callable builtin) {
            return builtin.call(null, args);
        }
        if (callee instanceof ClassValue cls) {
            return instantiate(cls, args, line);
        }
        throw Ops.error(line, "Attempted to call a non-function: " + name);
    }

    private Object invoke(VMFunction f, List<Object> args, Instance self, int line) {
        Environment scope = Ops.bindArguments(f, f.closure, args, self, line);
        return execute(f.proto.chunk, scope);
    }

    private Object callMethod(Object target, String name, List<Object> args, int line) {
        Object listResult = Ops.listMethod(target, name, args, line);
        if (listResult != Ops.NOT_A_LIST_METHOD) {
            return listResult;
        }
        if (!(target instanceof Instance instance)) {
            throw Ops.error(line, "Attempted to call method '" + name + "' on " + Ops.typeName(target) + ".");
        }
        UserFunction method = instance.getMethod(name);
        if (method == null) {
            throw Ops.error(line, "Method '" + name + "' not found.");
        }
        return invoke((VMFunction) method, args, instance, line);
    }

    private Instance instantiate(ClassValue cls, List<Object> args, int line) {
        UserFunction init = Ops.checkConstructor(cls, args, line);
        Instance instance = new Instance(cls);
        if (init != null) {
            invoke((VMFunction) init, args, instance, line);
        }
        return instance;
    }
}
