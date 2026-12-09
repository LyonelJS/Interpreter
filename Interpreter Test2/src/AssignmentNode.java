class AssignmentNode extends ASTNode {
    Token identifier;
    ASTNode value;
    public AssignmentNode(ASTNode value, Token identifier) {
        this.value = value;
        this.identifier = identifier;
        this.line = identifier.line;
    }
    public AstKind kind() { return AstKind.ASSIGNMENT; }
}
