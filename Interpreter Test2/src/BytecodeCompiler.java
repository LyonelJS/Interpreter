import java.util.ArrayList;
import java.util.List;

/**
 * Compiles the syntax tree into bytecode for the {@link VM}: a flat list of stack
 * instructions with jumps, one {@link Chunk} for the main program and one per function.
 *
 * <p>Expressions leave exactly one value on the stack; statements leave nothing.
 * Control flow becomes jumps whose targets are filled in ("back-patched") once known:
 * <pre>
 *   if c: A else: B      c, JUMP_IF_FALSE L1, A, JUMP L2, L1: B, L2:
 *   while c: A           L0: c, JUMP_IF_FALSE L1, A, JUMP L0, L1:
 *   a and b              a, JUMP_IF_FALSE L1, b, TO_BOOL, JUMP L2, L1: CONST false, L2:
 * </pre>
 */
public class BytecodeCompiler {
    private Chunk chunk;

    /** Compiles a whole program into the main chunk. */
    public static Chunk compileProgram(ASTNode program) {
        BytecodeCompiler c = new BytecodeCompiler();
        c.chunk = new Chunk("main");
        c.statement(program);
        c.chunk.emit(OpCode.RETURN_NONE, null, -1);
        return c.chunk;
    }

    private FunctionProto compileFunction(FunctionDefinitionNode node, String displayName) {
        Chunk outer = chunk;
        chunk = new Chunk("function " + displayName);
        statement(node.body);
        chunk.emit(OpCode.RETURN_NONE, null, -1);
        List<String> params = new ArrayList<>();
        for (Token p : node.parameters) {
            params.add(p.value);
        }
        FunctionProto proto = new FunctionProto(node.name.value, params, chunk);
        chunk = outer;
        chunk.nested.add(proto);
        return proto;
    }

    private int emit(OpCode op, Object arg, ASTNode node) {
        return chunk.emit(op, arg, node.line);
    }

    // ------------------------------------------------------------------ statements

    private void statement(ASTNode node) {
        switch (node.kind()) {
            case BLOCK -> {
                for (ASTNode s : ((BlockNode) node).statements) {
                    statement(s);
                }
            }
            case PRINT -> {
                expression(((PrintNode) node).expression);
                emit(OpCode.PRINT, null, node);
            }
            case ASSIGNMENT -> {
                AssignmentNode a = (AssignmentNode) node;
                expression(a.value);
                emit(OpCode.STORE, a.identifier.value, node);
            }
            case INDEX_ASSIGNMENT -> {
                IndexAssignmentNode a = (IndexAssignmentNode) node;
                IndexNode target = (IndexNode) a.getTarget();
                expression(target.getBase());
                expression(target.getIndex());
                expression(a.getValue());
                emit(OpCode.SET_INDEX, null, node);
            }
            case FIELD_ASSIGNMENT -> {
                FieldAssignmentNode a = (FieldAssignmentNode) node;
                expression(a.target);
                expression(a.value);
                emit(OpCode.SET_FIELD, a.fieldName.value, node);
            }
            case RETURN -> {
                ReturnNode r = (ReturnNode) node;
                if (r.expression == null) {
                    emit(OpCode.RETURN_NONE, null, node);
                } else {
                    expression(r.expression);
                    emit(OpCode.RETURN, null, node);
                }
            }
            case IF -> {
                IfNode n = (IfNode) node;
                expression(n.condition);
                int toElse = emit(OpCode.JUMP_IF_FALSE, null, node);
                statement(n.thenBranch);
                if (n.elseBranch != null) {
                    int toEnd = emit(OpCode.JUMP, null, node);
                    chunk.patch(toElse, chunk.here());
                    statement(n.elseBranch);
                    chunk.patch(toEnd, chunk.here());
                } else {
                    chunk.patch(toElse, chunk.here());
                }
            }
            case WHILE -> {
                WhileNode n = (WhileNode) node;
                int top = chunk.here();
                expression(n.condition);
                int exit = emit(OpCode.JUMP_IF_FALSE, null, node);
                statement(n.body);
                int back = emit(OpCode.JUMP, null, node);
                chunk.patch(back, top);
                chunk.patch(exit, chunk.here());
            }
            case FOR -> {
                ForNode n = (ForNode) node;
                expression(n.start);
                expression(n.end);
                emit(OpCode.FOR_RANGE_INIT, n.loopVar.value, node);
                int top = emit(OpCode.FOR_RANGE_NEXT, n.loopVar.value, node);
                statement(n.body);
                int back = emit(OpCode.JUMP, null, node);
                chunk.patch(back, top);
                chunk.patch(top, chunk.here());
            }
            case FOR_EACH -> {
                ForEachNode n = (ForEachNode) node;
                expression(n.getListExpr());
                emit(OpCode.GET_ITER, null, node);
                int top = emit(OpCode.FOR_ITER, n.getLoopVar().value, node);
                statement(n.getBody());
                int back = emit(OpCode.JUMP, null, node);
                chunk.patch(back, top);
                chunk.patch(top, chunk.here());
            }
            case FUNCTION_DEF -> {
                FunctionDefinitionNode f = (FunctionDefinitionNode) node;
                emit(OpCode.DEF_FUNCTION, compileFunction(f, f.name.value), node);
            }
            case CLASS_DEF -> {
                ClassDefinitionNode c = (ClassDefinitionNode) node;
                emit(OpCode.CLASS_BEGIN, c.name.value, node);
                for (ASTNode member : c.members) {
                    if (member instanceof FunctionDefinitionNode m) {
                        emit(OpCode.CLASS_METHOD, compileFunction(m, c.name.value + "." + m.name.value), member);
                    } else if (member instanceof AssignmentNode field) {
                        expression(field.value);
                        emit(OpCode.CLASS_FIELD, field.identifier.value, member);
                    }
                }
                emit(OpCode.CLASS_END, null, node);
            }
            default -> {
                // An expression used as a statement (for example a call): evaluate, then discard the value.
                expression(node);
                emit(OpCode.POP, null, node);
            }
        }
    }

    // ------------------------------------------------------------------ expressions

    private void expression(ASTNode node) {
        switch (node.kind()) {
            case NUMBER -> emit(OpCode.CONST, Ops.parseNumber(((NumberNode) node).token.value), node);
            case STRING -> emit(OpCode.CONST, ((StringNode) node).token.value, node);
            case BOOLEAN -> emit(OpCode.CONST, Boolean.parseBoolean(((BooleanNode) node).token.value), node);
            case IDENTIFIER -> emit(OpCode.LOAD, ((IdentifierNode) node).identifier.value, node);
            case UNARY_OP -> {
                UnaryOpNode u = (UnaryOpNode) node;
                expression(u.operand);
                emit(OpCode.UNARY, u.op.value, node);
            }
            case BINARY_OP -> binary((BinaryOpNode) node);
            case LIST -> {
                List<ASTNode> elements = ((ListNode) node).getElements();
                for (ASTNode e : elements) {
                    expression(e);
                }
                emit(OpCode.BUILD_LIST, elements.size(), node);
            }
            case INDEX -> {
                IndexNode i = (IndexNode) node;
                expression(i.getBase());
                expression(i.getIndex());
                emit(OpCode.GET_INDEX, null, node);
            }
            case SLICE -> {
                SliceNode s = (SliceNode) node;
                expression(s.getTarget());
                int mask = 0;
                if (s.getStart() != null) { expression(s.getStart()); mask |= 1; }
                if (s.getEnd() != null) { expression(s.getEnd()); mask |= 2; }
                if (s.getStep() != null) { expression(s.getStep()); mask |= 4; }
                emit(OpCode.SLICE, mask, node);
            }
            case FIELD_ACCESS -> {
                FieldAccessNode f = (FieldAccessNode) node;
                expression(f.target);
                emit(OpCode.GET_FIELD, f.fieldName.value, node);
            }
            case FUNCTION_CALL -> {
                FunctionCallNode c = (FunctionCallNode) node;
                for (ASTNode a : c.arguments) {
                    expression(a);
                }
                emit(OpCode.CALL, new Object[]{c.name.value, c.arguments.size()}, node);
            }
            case METHOD_CALL -> {
                MethodCallNode m = (MethodCallNode) node;
                expression(m.target);
                for (ASTNode a : m.arguments) {
                    expression(a);
                }
                emit(OpCode.CALL_METHOD, new Object[]{m.methodName.value, m.arguments.size()}, node);
            }
            case OBJECT_CREATION -> {
                ObjectCreationNode o = (ObjectCreationNode) node;
                emit(OpCode.LOAD, o.className.value, node);
                for (ASTNode a : o.arguments) {
                    expression(a);
                }
                emit(OpCode.NEW, o.arguments.size(), node);
            }
            default -> throw new IllegalStateException("Not an expression: " + node.kind());
        }
    }

    private void binary(BinaryOpNode node) {
        String op = node.op.value;
        if (op.equals("and") || op.equals("or")) {
            // Short-circuit: skip the right side when the left side already decides the result.
            boolean isAnd = op.equals("and");
            expression(node.left);
            int shortCut = emit(isAnd ? OpCode.JUMP_IF_FALSE : OpCode.JUMP_IF_TRUE, null, node);
            expression(node.right);
            emit(OpCode.TO_BOOL, null, node);
            int toEnd = emit(OpCode.JUMP, null, node);
            chunk.patch(shortCut, chunk.here());
            emit(OpCode.CONST, !isAnd, node);
            chunk.patch(toEnd, chunk.here());
            return;
        }
        expression(node.left);
        expression(node.right);
        emit(OpCode.BINARY, op, node);
    }
}
