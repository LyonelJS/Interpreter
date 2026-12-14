/**
 * The rules of grammar/DSL.ebnf. Each one is a method of {@link GrammarParser}
 * with the same name in camelCase (for example EXPR_OR_ASSIGN is exprOrAssign()).
 */
public enum GrammarRule {
    PROGRAM, STATEMENT_LIST, BLOCK, STATEMENT, SIMPLE_STMT,
    PRINT_STMT, RETURN_STMT, EXPR_OR_ASSIGN,
    IF_STMT, ELSE_PART, WHILE_STMT, FOR_STMT, FUNC_DEF, PARAM_LIST, CLASS_DEF,
    EXPRESSION, OR_EXPR, AND_EXPR, EQUALITY, COMPARISON, TERM, FACTOR, UNARY,
    POSTFIX, SUBSCRIPT, PRIMARY, ARGUMENTS, LIST_LITERAL
}
