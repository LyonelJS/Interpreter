import java.util.ArrayList;
import java.util.List;

/** Prints the abstract syntax tree as indented text (the Parse button). */
public final class AstPrinter {
    private AstPrinter() {}

    public static String print(ASTNode node) {
        StringBuilder sb = new StringBuilder();
        print(node, "", true, true, sb);
        return sb.toString();
    }

    private static void print(ASTNode node, String prefix, boolean last, boolean root, StringBuilder sb) {
        if (node == null) {
            return;
        }
        sb.append(prefix).append(root ? "" : (last ? "└─ " : "├─ ")).append(label(node, root));
        if (node.line > 0 && !(node instanceof BlockNode)) {
            sb.append("   (line ").append(node.line).append(')');
        }
        sb.append('\n');
        List<ASTNode> kids = children(node);
        String childPrefix = root ? "" : prefix + (last ? "   " : "│  ");
        for (int i = 0; i < kids.size(); i++) {
            print(kids.get(i), childPrefix, i == kids.size() - 1, false, sb);
        }
    }

    static String label(ASTNode node, boolean root) {
        return switch (node.kind()) {
            case BLOCK -> root ? "Program" : "Block";
            case NUMBER -> "Number " + ((NumberNode) node).token.value;
            case STRING -> "String \"" + ((StringNode) node).token.value.replace("\n", "\\n") + "\"";
            case BOOLEAN -> "Boolean " + ((BooleanNode) node).token.value;
            case IDENTIFIER -> "Name " + ((IdentifierNode) node).identifier.value;
            case BINARY_OP -> "Binary " + ((BinaryOpNode) node).op.value;
            case UNARY_OP -> "Unary " + ((UnaryOpNode) node).op.value;
            case ASSIGNMENT -> "Assign " + ((AssignmentNode) node).identifier.value;
            case INDEX_ASSIGNMENT -> "Assign [index]";
            case FIELD_ASSIGNMENT -> "Assign ." + ((FieldAssignmentNode) node).fieldName.value;
            case PRINT -> "Print";
            case RETURN -> "Return";
            case IF -> "If";
            case WHILE -> "While";
            case FOR -> "For " + ((ForNode) node).loopVar.value + " = start, end";
            case FOR_EACH -> "For " + ((ForEachNode) node).getLoopVar().value + " in";
            case FUNCTION_DEF -> {
                FunctionDefinitionNode f = (FunctionDefinitionNode) node;
                List<String> ps = new ArrayList<>();
                for (Token p : f.parameters) ps.add(p.value);
                yield "Function " + f.name.value + "(" + String.join(", ", ps) + ")";
            }
            case FUNCTION_CALL -> "Call " + ((FunctionCallNode) node).name.value;
            case CLASS_DEF -> "Class " + ((ClassDefinitionNode) node).name.value;
            case OBJECT_CREATION -> "New " + ((ObjectCreationNode) node).className.value;
            case METHOD_CALL -> "Method call ." + ((MethodCallNode) node).methodName.value;
            case LIST -> "List";
            case INDEX -> "Index";
            case SLICE -> "Slice";
            case FIELD_ACCESS -> "Field ." + ((FieldAccessNode) node).fieldName.value;
        };
    }

    static List<ASTNode> children(ASTNode node) {
        List<ASTNode> out = new ArrayList<>();
        switch (node.kind()) {
            case BLOCK -> out.addAll(((BlockNode) node).statements);
            case BINARY_OP -> { out.add(((BinaryOpNode) node).left); out.add(((BinaryOpNode) node).right); }
            case UNARY_OP -> out.add(((UnaryOpNode) node).operand);
            case ASSIGNMENT -> out.add(((AssignmentNode) node).value);
            case INDEX_ASSIGNMENT -> {
                IndexAssignmentNode a = (IndexAssignmentNode) node;
                out.add(((IndexNode) a.getTarget()).getBase());
                out.add(((IndexNode) a.getTarget()).getIndex());
                out.add(a.getValue());
            }
            case FIELD_ASSIGNMENT -> { out.add(((FieldAssignmentNode) node).target); out.add(((FieldAssignmentNode) node).value); }
            case PRINT -> out.add(((PrintNode) node).expression);
            case RETURN -> out.add(((ReturnNode) node).expression);
            case IF -> {
                IfNode n = (IfNode) node;
                out.add(n.condition);
                out.add(n.thenBranch);
                out.add(n.elseBranch);
            }
            case WHILE -> { out.add(((WhileNode) node).condition); out.add(((WhileNode) node).body); }
            case FOR -> { ForNode f = (ForNode) node; out.add(f.start); out.add(f.end); out.add(f.body); }
            case FOR_EACH -> { ForEachNode f = (ForEachNode) node; out.add(f.getListExpr()); out.add(f.getBody()); }
            case FUNCTION_DEF -> out.addAll(((BlockNode) ((FunctionDefinitionNode) node).body).statements);
            case FUNCTION_CALL -> out.addAll(((FunctionCallNode) node).arguments);
            case CLASS_DEF -> out.addAll(((ClassDefinitionNode) node).members);
            case OBJECT_CREATION -> out.addAll(((ObjectCreationNode) node).arguments);
            case METHOD_CALL -> { out.add(((MethodCallNode) node).target); out.addAll(((MethodCallNode) node).arguments); }
            case LIST -> out.addAll(((ListNode) node).getElements());
            case INDEX -> { out.add(((IndexNode) node).getBase()); out.add(((IndexNode) node).getIndex()); }
            case SLICE -> {
                SliceNode s = (SliceNode) node;
                out.add(s.getTarget());
                out.add(s.getStart());
                out.add(s.getEnd());
                out.add(s.getStep());
            }
            case FIELD_ACCESS -> out.add(((FieldAccessNode) node).target);
            default -> { }
        }
        out.removeIf(n -> n == null);
        return out;
    }
}
