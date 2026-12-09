class FieldAccessNode extends ASTNode {
    public ASTNode target;
    public Token fieldName;
    public FieldAccessNode(ASTNode target, Token fieldName) {
        this.target = target;
        this.fieldName = fieldName;
        this.line = fieldName.line;
    }
    public AstKind kind() { return AstKind.FIELD_ACCESS; }
}
