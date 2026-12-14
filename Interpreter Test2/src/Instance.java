import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** An object: its class and its own copy of the fields. */
public class Instance {
    private final ClassValue klass;
    private final Map<String, Object> fields = new HashMap<>();

    public Instance(ClassValue klass) {
        this.klass = klass;
        for (Map.Entry<String, Object> e : klass.fields.entrySet()) {
            fields.put(e.getKey(), copyDefault(e.getValue()));
        }
    }

    /** Each object gets its own copy of a list default, so objects never share one list. */
    @SuppressWarnings("unchecked")
    private static Object copyDefault(Object value) {
        if (value instanceof List<?> list) {
            return new ArrayList<>((List<Object>) list);
        }
        return value;
    }

    public String className() {
        return klass.name;
    }

    public Object get(String name) {
        if (fields.containsKey(name)) {
            return fields.get(name);
        }
        UserFunction method = klass.findMethod(name);
        if (method != null) {
            return method;
        }
        throw new RuntimeException("Undefined property '" + name + "'.");
    }

    public void set(String name, Object value) {
        fields.put(name, value);
    }

    public boolean hasField(String name) {
        return fields.containsKey(name);
    }

    public UserFunction getMethod(String name) {
        return klass.findMethod(name);
    }
}
