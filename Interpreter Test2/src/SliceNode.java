class SliceNode extends ASTNode {
    private ASTNode target;
    private ASTNode start;
    private ASTNode end;
    private ASTNode step;
    public SliceNode(ASTNode target, ASTNode start, ASTNode end, ASTNode step) {
        this.target = target;
        this.start = start;
        this.end = end;
        this.step = step;
        if (target != null) {
            this.line = target.line;
        }
    }
    public ASTNode getTarget() { return target; }
    public ASTNode getStart() { return start; }
    public ASTNode getEnd() { return end; }
    public ASTNode getStep() { return step; }
    public AstKind kind() { return AstKind.SLICE; }
    @Override
    public String toString() {
        return "SliceNode(" + target + ", " + start + ", " + end + ", " + step + ")";
    }
}
