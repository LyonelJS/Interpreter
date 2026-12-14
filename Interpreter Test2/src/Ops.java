import java.util.ArrayList;
import java.util.List;

/**
 * Runtime operations shared by both execution engines: the tree-walking
 * {@link Interpreter} and the bytecode {@link VM}. Keeping them in one place
 * guarantees that both engines give exactly the same results and error messages.
 */
public final class Ops {
    private Ops() {}

    /** Marker returned by {@link #listMethod} when the name is not a list method. */
    public static final Object NOT_A_LIST_METHOD = new Object();

    public static RuntimeException error(int line, String message) {
        return new RuntimeException("Runtime error at line " + line + ": " + message);
    }

    // ------------------------------------------------------------------ values

    /** Number literal: whole numbers that fit become Integer, everything else Double. */
    public static Object parseNumber(String text) {
        double value = Double.parseDouble(text);
        if (value == Math.rint(value) && Math.abs(value) <= Integer.MAX_VALUE) {
            return (int) value;
        }
        return value;
    }

    /** How {@code print} and string {@code +} show a value. */
    public static String format(Object value) {
        if (value instanceof Double d) {
            if (d == Math.rint(d) && Math.abs(d) < 1e15) {
                return Long.toString((long) (double) d);
            }
            return Double.toString(d);
        }
        if (value instanceof List<?> list) {
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                sb.append(format(list.get(i)));
            }
            return sb.append(']').toString();
        }
        if (value instanceof Instance instance) {
            return "<" + instance.className() + " object>";
        }
        if (value instanceof ClassValue cls) {
            return "<class " + cls.name + ">";
        }
        if (value instanceof UserFunction fn) {
            return "<function " + fn.name() + ">";
        }
        return String.valueOf(value);
    }

    public static boolean isTruthy(Object value) {
        if (value == null) return false;
        if (value instanceof Boolean b) return b;
        return true;
    }

    public static boolean isEqual(Object a, Object b) {
        if (a == null && b == null) return true;
        if (a == null || b == null) return false;
        if (a instanceof Number x && b instanceof Number y) {
            return x.doubleValue() == y.doubleValue();
        }
        return a.equals(b);
    }

    // ------------------------------------------------------------------ operators

    /** Every binary operator except the short-circuit ones ({@code and}, {@code or}), which the engines handle. */
    public static Object binary(String op, Object left, Object right, int line) {
        switch (op) {
            case "==": return isEqual(left, right);
            case "!=": return !isEqual(left, right);
            case "in": return contains(right, left, line);
            default: break;
        }
        if (left instanceof String || right instanceof String) {
            if (op.equals("+")) {
                return format(left) + format(right);
            }
            throw error(line, "Unsupported operation for strings: " + op);
        }
        if (left instanceof Number a && right instanceof Number b) {
            double l = a.doubleValue();
            double r = b.doubleValue();
            switch (op) {
                case "+": return l + r;
                case "-": return l - r;
                case "*": return l * r;
                case "/":
                    if (r == 0) throw error(line, "Division by 0");
                    return l / r;
                case "%":
                    if (r == 0) throw error(line, "Modulo by 0");
                    return l % r;
                case ">": return l > r;
                case ">=": return l >= r;
                case "<": return l < r;
                case "<=": return l <= r;
                default: throw error(line, "Unknown binary operator: " + op);
            }
        }
        throw error(line, "Unsupported operands for operator '" + op + "': "
                + typeName(left) + " and " + typeName(right));
    }

    private static boolean contains(Object container, Object item, int line) {
        if (container instanceof List<?> list) {
            for (Object element : list) {
                if (isEqual(element, item)) {
                    return true;
                }
            }
            return false;
        }
        if (container instanceof String s && item instanceof String part) {
            return s.contains(part);
        }
        throw error(line, "Operator 'in' expects a list (or text) on the right.");
    }

    public static Object unary(String op, Object operand, int line) {
        if (op.equals("not") || op.equals("!")) {
            return !isTruthy(operand);
        }
        if (!(operand instanceof Number n)) {
            throw error(line, "Unary operator '" + op + "' requires a number.");
        }
        double v = n.doubleValue();
        return switch (op) {
            case "+" -> +v;
            case "-" -> -v;
            default -> throw error(line, "Unknown unary operator: " + op);
        };
    }

    public static String typeName(Object value) {
        if (value == null) return "nothing";
        if (value instanceof Number) return "number";
        if (value instanceof String) return "text";
        if (value instanceof Boolean) return "boolean";
        if (value instanceof List) return "list";
        if (value instanceof Instance i) return i.className() + " object";
        return value.getClass().getSimpleName();
    }

    // ------------------------------------------------------------------ lists

    private static int toIndex(Object value, String what, int line) {
        if (!(value instanceof Number n)) {
            throw error(line, what + " must be a number.");
        }
        return n.intValue();
    }

    @SuppressWarnings("unchecked")
    public static Object index(Object base, Object index, int line) {
        if (!(base instanceof List)) {
            throw error(line, "Indexing operator can only be applied to lists.");
        }
        List<Object> list = (List<Object>) base;
        int i = toIndex(index, "List index", line);
        if (i < 0 || i >= list.size()) {
            throw error(line, "List index out of bounds: " + i);
        }
        return list.get(i);
    }

    @SuppressWarnings("unchecked")
    public static void setIndex(Object base, Object index, Object value, int line) {
        if (!(base instanceof List)) {
            throw error(line, "Index assignment target must be a list.");
        }
        List<Object> list = (List<Object>) base;
        int i = toIndex(index, "List index", line);
        if (i < 0 || i >= list.size()) {
            throw error(line, "List index out of bounds: " + i);
        }
        list.set(i, value);
    }

    /** {@code list[start:end:step]}; null means "not given". Negative start/end count from the end. */
    @SuppressWarnings("unchecked")
    public static Object slice(Object base, Object startValue, Object endValue, Object stepValue, int line) {
        if (!(base instanceof List)) {
            throw error(line, "Slice operator can only be applied to lists.");
        }
        List<Object> list = (List<Object>) base;
        int size = list.size();
        int step = stepValue == null ? 1 : toIndex(stepValue, "Slice step", line);
        if (step == 0) {
            throw error(line, "Slice step cannot be zero.");
        }
        int start = startValue == null ? (step > 0 ? 0 : size - 1) : toIndex(startValue, "Slice start", line);
        int end = endValue == null ? (step > 0 ? size : -size - 1) : toIndex(endValue, "Slice end", line);
        if (start < 0) start += size;
        if (end < 0) end += size;
        List<Object> result = new ArrayList<>();
        if (step > 0) {
            start = Math.max(start, 0);
            end = Math.min(end, size);
            for (int i = start; i < end; i += step) {
                result.add(list.get(i));
            }
        } else {
            start = Math.min(start, size - 1);
            end = Math.max(end, -1);
            for (int i = start; i > end; i += step) {
                result.add(list.get(i));
            }
        }
        return result;
    }

    /** Built-in list methods: append, pop, remove, size. Returns {@link #NOT_A_LIST_METHOD} for other names. */
    @SuppressWarnings("unchecked")
    public static Object listMethod(Object target, String name, List<Object> args, int line) {
        if (!(target instanceof List)) {
            return NOT_A_LIST_METHOD;
        }
        List<Object> list = (List<Object>) target;
        switch (name) {
            case "append":
                expectArgs(name, args, 1, line);
                list.add(args.get(0));
                return null;
            case "pop":
                expectArgs(name, args, 0, line);
                if (list.isEmpty()) throw error(line, "pop() called on an empty list.");
                return list.remove(list.size() - 1);
            case "remove":
                expectArgs(name, args, 1, line);
                for (int i = 0; i < list.size(); i++) {
                    if (isEqual(list.get(i), args.get(0))) {
                        list.remove(i);
                        return null;
                    }
                }
                throw error(line, "remove() did not find the element to remove: " + format(args.get(0)));
            case "size":
                expectArgs(name, args, 0, line);
                return (double) list.size();
            default:
                throw error(line, "Lists have no method '" + name + "' (use append, pop, remove or size).");
        }
    }

    private static void expectArgs(String name, List<Object> args, int count, int line) {
        if (args.size() != count) {
            throw error(line, name + "() expects " + (count == 0 ? "no arguments" : count + " argument") + ".");
        }
    }

    // ------------------------------------------------------------------ names, fields, objects

    /** The object a method is running on, or null outside methods. */
    public static Instance currentInstance(Environment env) {
        return env.self();
    }

    /** Reads a bare name: inside a method, the object's field wins; otherwise the nearest variable. */
    public static Object lookup(Environment env, String name, int line) {
        Instance self = currentInstance(env);
        if (self != null && self.hasField(name)) {
            return self.get(name);
        }
        Object value = env.find(name);
        if (value == Environment.MISSING) {
            throw error(line, "'" + name + "' is not defined (it has no value yet).");
        }
        return value;
    }

    /**
     * Assigns a bare name. Variables belong to the function they are assigned in (or to the
     * program), not to the if/while/for block, so a change inside a block is kept afterwards.
     * Inside a method, a name that is not a local variable refers to the object's field.
     */
    public static void assign(Environment env, String name, Object value) {
        if (env.containsLocally(name)) {
            env.assign(name, value);
            return;
        }
        Instance self = currentInstance(env);
        if (self != null) {
            self.set(name, value);
        } else {
            env.define(name, value);
        }
    }

    /** Loop variables always live in the current function, never on the object. */
    public static void assignLoopVariable(Environment env, String name, Object value) {
        if (env.containsLocally(name)) {
            env.assign(name, value);
        } else {
            env.define(name, value);
        }
    }

    public static Object getField(Object target, String name, int line) {
        if (!(target instanceof Instance instance)) {
            throw error(line, "Field access target is not an object.");
        }
        if (!instance.hasField(name) && instance.getMethod(name) == null) {
            throw error(line, instance.className() + " has no field '" + name + "'.");
        }
        return instance.get(name);
    }

    public static void setField(Object target, String name, Object value, int line) {
        if (!(target instanceof Instance instance)) {
            throw error(line, "Field assignment target is not an object.");
        }
        instance.set(name, value);
    }

    /** Checks the argument count for a user function and builds its parameter scope. */
    public static Environment bindArguments(UserFunction fn, Environment closure, List<Object> args,
                                            Instance self, int line) {
        if (args.size() != fn.paramCount()) {
            throw error(line, "Function " + fn.name() + " expects " + fn.paramCount()
                    + " argument" + (fn.paramCount() == 1 ? "" : "s") + ", but got " + args.size());
        }
        Environment env = new Environment(closure);
        if (self != null) {
            env.define("this", self);
        }
        List<String> params = fn.parameterNames();
        for (int i = 0; i < params.size(); i++) {
            env.define(params.get(i), args.get(i));
        }
        return env;
    }

    /** Checks constructor arguments against the class's init method. */
    public static UserFunction checkConstructor(ClassValue cls, List<Object> args, int line) {
        UserFunction init = cls.findMethod("init");
        if (init == null && !args.isEmpty()) {
            throw error(line, "Constructor arguments provided, but no initializer ('init') defined for class: " + cls.name);
        }
        if (init != null && args.size() != init.paramCount()) {
            throw error(line, "Initializer 'init' for class " + cls.name + " expects " + init.paramCount()
                    + " argument(s), but received " + args.size());
        }
        return init;
    }

    /** Pauses support for the Stop button: throws if the running thread was interrupted. */
    public static void checkCancelled() {
        if (Thread.currentThread().isInterrupted()) {
            throw new ExecutionCancelled();
        }
    }
}
