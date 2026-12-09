class IndexNode extends ASTNode {
    private ASTNode base;
    private ASTNode index;
    public IndexNode(ASTNode base, ASTNode index) {
        this.base = base;
        this.index = index;
        if (base != null) {
            this.line = base.line;
        }
    }
    public ASTNode getBase() {
        return base;
    }
    public ASTNode getIndex() {
        return index;
    }
    public AstKind kind() { return AstKind.INDEX; }
    @Override
    public String toString() {
        return "IndexNode(" + base + ", " + index + ")";
    }
}
