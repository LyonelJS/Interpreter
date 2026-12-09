class BooleanNode extends ASTNode {
    public Token token;
    public BooleanNode(Token token) {
        this.token = token;
        this.line = token.line;
    }
    public AstKind kind() { return AstKind.BOOLEAN; }
}
