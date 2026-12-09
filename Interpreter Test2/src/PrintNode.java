class PrintNode extends ASTNode {
    public ASTNode expression;
    public PrintNode(ASTNode expression) {
        this.expression = expression;
        this.line = expression.line;
    }
    public AstKind kind() { return AstKind.PRINT; }
}
