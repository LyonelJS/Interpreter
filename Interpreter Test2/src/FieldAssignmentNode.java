class FieldAssignmentNode extends ASTNode {
    public ASTNode target;
    public Token fieldName;
    public ASTNode value;
    public FieldAssignmentNode(ASTNode target, Token fieldName, ASTNode value) {
        this.target = target;
        this.fieldName = fieldName;
        this.value = value;
        this.line = fieldName.line;
    }
    public AstKind kind() { return AstKind.FIELD_ASSIGNMENT; }
}
