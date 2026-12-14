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

## The parser that reads this file

`src/GrammarDrivenParser.java` does not have the grammar written in Java. Each time a program
is parsed it checks whether this file changed, and if so:

1. `GrammarAnalyzer` converts the EBNF to BNF (`[ x ]`, `{ x }` and `( a | b )` become helper
   rules such as `term_rep1`), computes FIRST and FOLLOW and fills the LL(1) table.
   A grammar with a conflict or left recursion is refused, naming the conflict.
2. Tokens are matched to terminals. Every quoted word in the grammar is a keyword; a word the
   lexer treats as a keyword but the grammar does not use is an ordinary name.
3. The LL(1) driver: a stack starts with `program`. A terminal on top must equal the current
   token. A non-terminal on top is replaced by the production in table cell
   [non-terminal, current token] (its symbols are pushed right to left). An empty cell is a
   syntax error: the parser reports it, skips to the end of the line, pops the stack back to
   the nearest `statement_list` and continues.
4. The result is a parse tree. `src/AstBuilder.java` turns it into the syntax tree, rule by rule
   (the semantic actions), and does the symbol-table checks.

`AstBuilder` finds the parts of a rule by kind (an expression, a block, a name), never by
position, and ignores keywords and punctuation. So these changes need **no Java change**:

| Change in the grammar | Example |
|-----------------------|---------|
| Rename keywords | `variants/indonesian.ebnf`: `jika`, `selama`, `untuk`, `fungsi`, `cetak`, `benar` … |
| Add punctuation | `variants/python-style.ebnf`: `if x > 1 :` and `def f(a) :` |
| Replace a token by keywords | `elif` instead of the `ELSE_IF` token |
| Reorder or wrap rules | a new rule that wraps one other rule passes its value through |

A rule with a **new meaning** (say a `repeat … until` loop) still needs a case in `AstBuilder`
and support in the interpreter, as in any compiler: a grammar defines what programs look like,
not what they do. `variants/not-ll1.ebnf` shows what happens to a grammar that is not LL(1).

Both parsers produce the same syntax tree and the same error messages for every program in
`examples/`; `RunTests` checks this.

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
