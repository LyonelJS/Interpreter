class UnaryOpNode extends ASTNode {
    Token op;
    ASTNode operand;
    public UnaryOpNode(Token op, ASTNode operand) {
        this.op = op;
        this.operand = operand;
        this.line = op.line;
    }
    public AstKind kind() { return AstKind.UNARY_OP; }
}
