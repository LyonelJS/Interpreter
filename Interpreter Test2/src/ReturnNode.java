public class ReturnNode extends ASTNode {
    /** The returned value, or null for a bare {@code return}. */
    public ASTNode expression;

    public ReturnNode(ASTNode expression, int line) {
        this.expression = expression;
        this.line = line;
    }

    public ReturnNode(ASTNode expression) {
        this(expression, expression != null ? expression.line : -1);
    }

    public AstKind kind() { return AstKind.RETURN; }
}
