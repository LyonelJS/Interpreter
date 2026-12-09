class NumberNode extends ASTNode {
    Token token;
    public NumberNode(Token token) {
        this.token = token;
        this.line = token.line;
    }
    public AstKind kind() { return AstKind.NUMBER; }
}
