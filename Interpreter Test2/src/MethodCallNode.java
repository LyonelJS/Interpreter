import java.util.List;

class MethodCallNode extends ASTNode {
    public ASTNode target;
    public Token methodName;
    public List<ASTNode> arguments;
    public MethodCallNode(ASTNode target, Token methodName, List<ASTNode> arguments) {
        this.target = target;
        this.methodName = methodName;
        this.arguments = arguments;
        this.line = methodName.line;
    }
    public AstKind kind() { return AstKind.METHOD_CALL; }

    @Override
    public String toString() {
        return "MethodCall(" + target + "." + methodName.value + ", args=" + arguments + ")";
    }
}
