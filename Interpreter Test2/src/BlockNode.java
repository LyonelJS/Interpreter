import java.util.List;

class BlockNode extends ASTNode {
    List<ASTNode> statements;
    public BlockNode(List<ASTNode> statements, int line) {
        this.statements = statements;
        this.line = line;
    }
    public BlockNode(List<ASTNode> statements) {
        this(statements, -1);
    }
    public AstKind kind() { return AstKind.BLOCK; }
}
