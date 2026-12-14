import java.util.List;

/** A function value at run time in the bytecode VM: compiled code plus the scope it was defined in. */
public class VMFunction implements UserFunction {
    final FunctionProto proto;
    final Environment closure;

    public VMFunction(FunctionProto proto, Environment closure) {
        this.proto = proto;
        this.closure = closure;
    }

    @Override
    public String name() {
        return proto.name;
    }

    @Override
    public List<String> parameterNames() {
        return proto.params;
    }
}
