import java.util.List;

class FunctionCallNode extends ASTNode {
    Token name;
    List<ASTNode> arguments;
    public FunctionCallNode(Token name, List<ASTNode> arguments) {
        this.name = name;
        this.arguments = arguments;
        this.line = name.line;
    }
    public AstKind kind() { return AstKind.FUNCTION_CALL; }
}
