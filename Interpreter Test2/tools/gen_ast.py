# Generator for split AST files (default package).
from pathlib import Path

SRC = Path(__file__).resolve().parents[1] / "src"

KIND = """public enum AstKind {
    BLOCK, NUMBER, STRING, BOOLEAN, IDENTIFIER, BINARY_OP, UNARY_OP,
    ASSIGNMENT, INDEX_ASSIGNMENT, FIELD_ASSIGNMENT, PRINT, RETURN, IF, WHILE,
    FOR, FOR_EACH, FUNCTION_DEF, FUNCTION_CALL, CLASS_DEF, OBJECT_CREATION,
    METHOD_CALL, FIELD_ACCESS, LIST, INDEX, SLICE
}
"""

BASE = """public abstract class AstNode {
    public int line = -1;
    public abstract AstKind kind();
}
"""

FILES = {
    "AstKind.java": KIND,
    "AstNode.java": BASE,
    "GrammarRule.java": """/** Parser methods map 1:1 to grammar/DSL.ebnf. */
public enum GrammarRule {
    PROGRAM, STATEMENT, PRINT_STMT, IF_STMT, ELSE_CHAIN, WHILE_STMT, FOR_STMT,
    FUNC_DEF, CLASS_DEF, CLASS_MEMBER, RETURN_STMT, ASSIGN_STMT, EXPR_STMT,
    EXPRESSION, LOGIC_OR, LOGIC_AND, EQUALITY, COMPARISON, TERM, FACTOR,
    UNARY, PRIMARY, POSTFIX, LIST_LITERAL, BLOCK_BODY
}
""",
    "NumberNode.java": "public class NumberNode extends AstNode {\n    public final Token token;\n    public NumberNode(Token token) { this.token = token; this.line = token.line; }\n    public AstKind kind() { return AstKind.NUMBER; }\n}\n",
}

# ... shortened - I'll use a different approach: write files individually with Write
