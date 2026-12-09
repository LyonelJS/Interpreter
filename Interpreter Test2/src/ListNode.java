import java.util.List;

class ListNode extends ASTNode {
    private final List<ASTNode> elements;
    public ListNode(List<ASTNode> elements) {
        this.elements = elements;
    }
    public List<ASTNode> getElements() {
        return elements;
    }
    public AstKind kind() { return AstKind.LIST; }
    @Override
    public String toString() {
        return "ListNode{" + elements + "}";
    }
}
