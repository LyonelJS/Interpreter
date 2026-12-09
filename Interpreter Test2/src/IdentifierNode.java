class IdentifierNode extends ASTNode {
    Token identifier;
    public IdentifierNode(Token identifier) {
        this.identifier = identifier;
        this.line = identifier.line;
    }
    public AstKind kind() { return AstKind.IDENTIFIER; }
}
