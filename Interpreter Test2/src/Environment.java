import java.util.HashMap;
import java.util.Map;

/**
 * One scope: a table of names to values, linked to the scope it is nested in.
 * Looking up a name walks outward through the chain until it is found.
 */
public class Environment {
    /** Returned by {@link #find} when a name is not defined anywhere in the chain. */
    public static final Object MISSING = new Object();

    private final Environment enclosing;
    private final Map<String, Object> values = new HashMap<>();
    /** The object a method is running on (inherited by nested scopes), or null. */
    private Instance self;

    public Environment(Environment enclosing) {
        this.enclosing = enclosing;
        this.self = enclosing != null ? enclosing.self : null;
    }

    public Instance self() {
        return self;
    }

    public void define(String name, Object value) {
        values.put(name, value);
        if (value instanceof Instance instance && name.equals("this")) {
            self = instance;
        }
    }

    /** The value of a name, or {@link #MISSING}; one walk up the chain. */
    public Object find(String name) {
        for (Environment e = this; e != null; e = e.enclosing) {
            Object v = e.values.get(name);
            if (v != null || e.values.containsKey(name)) {
                return v;
            }
        }
        return MISSING;
    }

    public Object get(String name, int line) {
        Object v = find(name);
        if (v == MISSING) {
            throw new RuntimeException("Undefined variable at line " + line + ": " + name);
        }
        return v;
    }

    public Object get(String name) {
        return get(name, -1);
    }

    public boolean exists(String name) {
        return find(name) != MISSING;
    }

    public boolean containsLocally(String name) {
        return values.containsKey(name);
    }

    public void assign(String name, Object value, int line) {
        for (Environment e = this; e != null; e = e.enclosing) {
            if (e.values.containsKey(name)) {
                e.values.put(name, value);
                return;
            }
        }
        throw new RuntimeException("Undefined variable at line " + line + ": " + name);
    }

    public void assign(String name, Object value) {
        assign(name, value, -1);
    }
}
