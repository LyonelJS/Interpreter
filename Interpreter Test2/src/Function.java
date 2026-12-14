import java.util.ArrayList;
import java.util.List;

/** A user-defined function for the tree-walking interpreter: its syntax tree plus the scope it was defined in. */
public class Function implements UserFunction {
    public final FunctionDefinitionNode declaration;
    private final Environment closure;
    private final List<String> parameterNames = new ArrayList<>();

    public Function(FunctionDefinitionNode declaration, Environment closure) {
        this.declaration = declaration;
        this.closure = closure;
        for (Token p : declaration.parameters) {
            parameterNames.add(p.value);
        }
    }

    @Override
    public String name() {
        return declaration.name.value;
    }

    @Override
    public List<String> parameterNames() {
        return parameterNames;
    }

    public Object call(Interpreter interpreter, List<Object> arguments, int line) {
        return call(interpreter, arguments, null, line);
    }

    /** Runs the body in a new scope; {@code instance} is the object for a method call, else null. */
    public Object call(Interpreter interpreter, List<Object> arguments, Instance instance, int line) {
        Environment environment = Ops.bindArguments(this, closure, arguments, instance, line);
        try {
            interpreter.executeBlock(((BlockNode) declaration.body).statements, environment);
        } catch (Return r) {
            return r.value;
        }
        return null;
    }
}
