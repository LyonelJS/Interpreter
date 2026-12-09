/** Serializes AST nodes (use from GUI or CLI for demos). */
public final class AstPrinter {
    private AstPrinter() {}

    public static String print(ASTNode node) {
        return print(node, 0);
    }

    private static String print(ASTNode node, int depth) {
        if (node == null) {
            return "";
        }
        String indent = "  ".repeat(depth);
        return switch (node.kind()) {
            case BLOCK -> {
                StringBuilder sb = new StringBuilder(indent).append("Block\n");
                for (ASTNode stmt : ((BlockNode) node).statements) {
                    sb.append(print(stmt, depth + 1));
                }
                yield sb.toString();
            }
            case PRINT -> indent + "Print " + print(((PrintNode) node).expression, 0) + "\n";
            case NUMBER -> indent + "Number(" + ((NumberNode) node).token.value + ")\n";
            case STRING -> indent + "String(" + ((StringNode) node).token.value + ")\n";
            case BOOLEAN -> indent + "Bool(" + ((BooleanNode) node).token.value + ")\n";
            case IDENTIFIER -> indent + "Id(" + ((IdentifierNode) node).identifier.value + ")\n";
            case BINARY_OP -> {
                BinaryOpNode b = (BinaryOpNode) node;
                yield indent + "Binary(" + b.op.value + ")\n"
                        + print(b.left, depth + 1) + print(b.right, depth + 1);
            }
            case IF -> {
                IfNode n = (IfNode) node;
                yield indent + "If\n" + print(n.condition, depth + 1)
                        + print(n.thenBranch, depth + 1)
                        + print(n.elseBranch, depth + 1);
            }
            default -> indent + node.kind() + "\n";
        };
    }
}
