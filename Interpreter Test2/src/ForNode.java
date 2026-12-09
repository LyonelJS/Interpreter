class ForNode extends ASTNode {
    public Token loopVar;
    public ASTNode start;
    public ASTNode end;
    public ASTNode body;
    public ForNode(Token loopVar, ASTNode start, ASTNode end, ASTNode body) {
        this.loopVar = loopVar;
        this.start = start;
        this.end = end;
        this.body = body;
        this.line = loopVar.line;
    }
    public AstKind kind() { return AstKind.FOR; }
}
