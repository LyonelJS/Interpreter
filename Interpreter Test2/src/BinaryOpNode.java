class BinaryOpNode extends ASTNode {
    Token op;
    ASTNode left;
    ASTNode right;
    public BinaryOpNode(ASTNode left, Token token, ASTNode right) {
        this.op = token;
        this.left = left;
        this.right = right;
        this.line = token.line;
    }
    public AstKind kind() { return AstKind.BINARY_OP; }
}
