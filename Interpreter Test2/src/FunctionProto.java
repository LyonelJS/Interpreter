import java.util.List;

/** A compiled function: its name, parameter names and bytecode. */
public class FunctionProto {
    public final String name;
    public final List<String> params;
    public final Chunk chunk;

    public FunctionProto(String name, List<String> params, Chunk chunk) {
        this.name = name;
        this.params = params;
        this.chunk = chunk;
    }
}
