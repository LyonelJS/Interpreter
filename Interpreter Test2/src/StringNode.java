class StringNode extends ASTNode {
    Token token;
    public StringNode(Token token) {
        this.token = token;
        this.line = token.line;
    }
    public AstKind kind() { return AstKind.STRING; }
}
