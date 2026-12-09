class WhileNode extends ASTNode {
    public ASTNode condition;
    public ASTNode body;
    public WhileNode(ASTNode condition, ASTNode body) {
        this.condition = condition;
        this.body = body;
        if (condition != null) {
            this.line = condition.line;
        }
    }
    public AstKind kind() { return AstKind.WHILE; }
}
