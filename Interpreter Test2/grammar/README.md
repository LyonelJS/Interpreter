# DSL grammar template

| Artifact | Role |
|----------|------|
| `DSL.ebnf` | Canonical grammar (report / presentation) |
| `GrammarRule.java` | Rule names aligned with EBNF |
| `GrammarParser.java` | Recursive-descent parser (one method per rule) |
| `Parser.java` | Public entry: `parse()` → `program()` |
| `AstKind` + node classes | AST node types tagged with `kind()` |

## Pipeline

```
Source → Lexer (tokens + INDENT/DEDENT) → GrammarParser → AstNode tree → Interpreter
```

## Parser ↔ grammar mapping

| EBNF rule | Java method |
|-----------|-------------|
| `program` | `program()` |
| `statement` | `statement()` |
| `print_stmt` | `printStmt()` |
| `if_stmt` | `ifStmt()` |
| `else_chain` | `elseChain()` |
| `while_stmt` | `whileStmt()` |
| `for_stmt` | `forStmt()` |
| `func_def` | `funcDef()` |
| `class_def` | `classDef()` |
| `class_member` | `classMember()` |
| `return_stmt` | `returnStmt()` |
| `assign_stmt` | (inside `statement()`) |
| `expression` … `primary` | `expression()` … `primary()` |
| `list_literal` | `listLiteral()` |
| `block_body` | `blockBody()` |
