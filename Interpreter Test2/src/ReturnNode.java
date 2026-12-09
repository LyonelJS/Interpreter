class ReturnNode extends ASTNode {
    public ASTNode expression;
    public ReturnNode(ASTNode expression) {
        this.expression = expression;
        this.line = expression.line;
    }
    public AstKind kind() { return AstKind.RETURN; }
}
