# DSL grammar

`DSL.ebnf` is the grammar of the language in ISO EBNF. It is **LL(1)**: the parser can always pick
the right rule by looking at one token. This is checked by a program, not just claimed:

```bash
java -cp "out/production/Interpreter Test2" GrammarCheck --sets
```

or the **Grammar (LL(1))** button in the app. Both read this file, convert it to BNF
(`[x]` → `A → x | ε`, `{x}` → `A → x A | ε`, `(a|b)` → `A → a | b`), compute FIRST and FOLLOW,
build the LL(1) table and report conflicts. Result: 34 rules → 66 non-terminals, 126 productions,
**0 conflicts**, no left recursion. `RunTests` repeats the check, so a grammar edit that breaks LL(1) fails the tests.

Other programs read this file too: `GrammarModel` uses it for autocomplete and automatic indentation.

## How the grammar was made LL(1)

| Problem | Fix in DSL.ebnf |
|---------|-----------------|
| Left recursion (`expr → expr + term`) loops forever top-down | Repetition instead: `term = factor , { ( "+" \| "-" ) , factor }` |
| Ambiguous precedence (`1 + 2 * 3`) | One rule per precedence level: `or_expr` → `and_expr` → `equality` → `comparison` → `term` → `factor` → `unary` |
| Assignment and expression both start with an expression | Left factoring: `expr_or_assign = expression , [ assign_op , expression ]` |
| Optional trailing comma vs. another argument | Right-recursive list: `arg_list = expression , [ "," , [ arg_list ] ]` |
| A statement could run into the next one (`print 1 print 2`) | Every simple statement ends with `NEWLINE` |
| Dangling else | Not possible: `INDENT` / `DEDENT` mark exactly which `if` an `else` belongs to |

## Parser ↔ grammar

Each rule is one method of `src/GrammarParser.java` with the same name in camelCase:

| EBNF rule | Java method |
|-----------|-------------|
| `program`, `statement_list`, `block` | `program()`, `statementList()`, `block()` |
| `statement`, `simple_stmt` | `statement()`, `simpleStmt()` |
| `print_stmt`, `return_stmt`, `expr_or_assign` | `printStmt()`, `returnStmt()`, `exprOrAssign()` |
| `if_stmt`, `else_part`, `while_stmt`, `for_stmt` | `ifStmt()`, `elsePart()`, `whileStmt()`, `forStmt()` |
| `func_def`, `param_list`, `class_def` | `funcDef()`, `paramList()`, `classDef()` |
| `expression` … `unary` | `expression()`, `orExpr()`, `andExpr()`, `equality()`, `comparison()`, `term()`, `factor()`, `unary()` |
| `postfix`, `suffix`, `subscript` | `postfix()`, `subscript()` |
| `primary`, `arguments`, `list_literal` | `primary()`, `arguments()` / `callOrNew()`, `listLiteral()` |

## What the grammar cannot say: semantic checks

A context-free grammar cannot express "a name must be defined", so the parser also keeps a
**symbol table** (a stack of scopes, one per function or class) and reports:

- calls to functions that are not defined (with a "did you mean" suggestion)
- calls with the wrong number of arguments
- a function or class defined twice in the same block, or a parameter named twice
- `return` outside a function
- anything other than methods and fields in a class body

Function and class names are collected in a first pass over each block, so functions can call
each other in any order (`isEven` ↔ `isOdd`).

## Errors and recovery

On a syntax error the parser records it, skips to the end of the line (**panic-mode recovery**)
and continues, so one run reports every error. At most one error is reported per line, because
later errors on the same line are usually caused by the first.
