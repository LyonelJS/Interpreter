import java.util.LinkedHashMap;
import java.util.Map;

/** A class: its methods and the default values of its fields. */
public class ClassValue {
    public final String name;
    private final Map<String, UserFunction> methods = new LinkedHashMap<>();
    public final Map<String, Object> fields = new LinkedHashMap<>();

    public ClassValue(String name) {
        this.name = name;
    }

    public void defineMethod(String name, UserFunction method) {
        methods.put(name, method);
    }

    public void defineField(String name, Object value) {
        fields.put(name, value);
    }

    public UserFunction findMethod(String name) {
        return methods.get(name);
    }
}
