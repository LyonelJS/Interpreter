import java.util.List;

/** A function written in the DSL: {@link Function} (tree-walking) or {@link VMFunction} (bytecode). */
public interface UserFunction {
    String name();
    List<String> parameterNames();

    default int paramCount() {
        return parameterNames().size();
    }
}
