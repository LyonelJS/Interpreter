class IndexAssignmentNode extends ASTNode {
    private ASTNode target;
    private ASTNode value;
    public IndexAssignmentNode(ASTNode target, ASTNode value) {
        this.target = target;
        this.value = value;
        if (target != null) {
            this.line = target.line;
        }
    }
    public ASTNode getTarget() {
        return target;
    }
    public ASTNode getValue() {
        return value;
    }
    public AstKind kind() { return AstKind.INDEX_ASSIGNMENT; }
    @Override
    public String toString() {
        return "IndexAssignmentNode(" + target + " = " + value + ")";
    }
}
