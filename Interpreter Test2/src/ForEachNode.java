class ForEachNode extends ASTNode {
    private Token loopVar;
    private ASTNode listExpr;
    private ASTNode body;
    public ForEachNode(Token loopVar, ASTNode listExpr, ASTNode body) {
        this.loopVar = loopVar;
        this.listExpr = listExpr;
        this.body = body;
        this.line = loopVar.line;
    }
    public Token getLoopVar() {
        return loopVar;
    }
    public ASTNode getListExpr() {
        return listExpr;
    }
    public ASTNode getBody() {
        return body;
    }
    public AstKind kind() { return AstKind.FOR_EACH; }
}
