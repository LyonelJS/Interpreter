import java.util.List;

class FunctionDefinitionNode extends ASTNode {
    Token name;
    List<Token> parameters;
    ASTNode body;
    public FunctionDefinitionNode(Token name, List<Token> parameters, ASTNode body) {
        this.name = name;
        this.parameters = parameters;
        this.body = body;
        this.line = name.line;
    }
    public AstKind kind() { return AstKind.FUNCTION_DEF; }
}
