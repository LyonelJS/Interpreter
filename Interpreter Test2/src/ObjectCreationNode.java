import java.util.List;

class ObjectCreationNode extends ASTNode {
    public Token className;
    public List<ASTNode> arguments;
    public ObjectCreationNode(Token className, List<ASTNode> arguments) {
        this.className = className;
        this.arguments = arguments;
        this.line = className.line;
    }
    public AstKind kind() { return AstKind.OBJECT_CREATION; }
}
