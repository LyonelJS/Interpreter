import java.util.List;

class ClassDefinitionNode extends ASTNode {
    public Token name;
    public List<ASTNode> members;
    public ClassDefinitionNode(Token name, List<ASTNode> members) {
        this.name = name;
        this.members = members;
        this.line = name.line;
    }
    public AstKind kind() { return AstKind.CLASS_DEF; }
}
