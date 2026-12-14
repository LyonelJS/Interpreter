# DSL Interpreter and Bytecode Compiler (Compilation Techniques Final Project)

An interpreter **and** a bytecode compiler for a small, indentation-based language
(see `Interpreter Test2/Interpreter Input.pdf`). Everything is written in plain Java,
with no parser generator and no external libraries.

```
                          ┌─► hand-written LL(1) parser ─┐
source ─► Lexer ─► tokens ┤   (recursive descent)        ├─► syntax tree ─┬─► tree-walking interpreter
          (DFA +          └─► table-driven LL(1) parser ─┘   (AST)        │
           indent stack)      reads grammar/DSL.ebnf                      └─► bytecode compiler ─► stack VM
                              at run time
```

There are **two parsers** for the same grammar, and they build identical syntax trees:

- **Hand-written**: recursive descent, one Java method per grammar rule (`GrammarParser`).
- **From grammar**: the grammar is *not* written in Java. `GrammarDrivenParser` reads
  `grammar/DSL.ebnf` (again whenever the file changes), builds the LL(1) parse table with
  `GrammarAnalyzer` and parses with an explicit stack. `AstBuilder` holds the meaning of each rule.
  Edit the `.ebnf` and the language changes: `grammar/variants/` has the same language with
  Indonesian keywords and in Python style (`:` after headers, `elif`), with no Java changed.

## Requirements

- **Java JDK 21 or newer** (check with `javac -version`). The folder `oracleJdk-27` holds a JDK that works.
- No external libraries.

## Build and run

From the `Interpreter Test2` folder:

| What | Windows | macOS / Linux |
|------|---------|---------------|
| Build | `build.bat` | `./build.sh` |
| Open the app | `run-gui.bat` (builds first) | `java -cp "out/production/Interpreter Test2" Main` |
| Run all tests | `run-tests.bat` | `./run-tests.sh` |

In IntelliJ IDEA open `Interpreter Test2`, mark `src` as the sources root and run `Main`.
In VS Code open `Interpreter Test2` (the `.project` / `.classpath` files set up the Java project) and run `Main`.

## The app

A dark editor with an examples sidebar, an Output / Problems panel and a status bar.

| Control | What it does |
|--------|--------------|
| **Parser** | *Hand-written* or *From grammar* (reads the grammar file shown next to it; click the file name to pick another `.ebnf`, for example one in `grammar/variants/`) |
| **Run with** | *Interpreter* (tree-walking) or *Bytecode VM*; both give the same output |
| **Run** (Ctrl+Enter) / **Stop** | Runs the program / cancels it, also while it waits for `input()` |
| **Examples** sidebar | Every sample program, grouped; one click opens it |
| **Examples** (Ctrl+E) | The same programs with a preview, then **Load** or **Load and Run** |
| **Tokens** (Ctrl+Shift+L) | Token stream, including `INDENT` / `DEDENT` |
| **Parse** (Ctrl+Shift+P) | The syntax tree as text; with *From grammar*, also the full LL(1) parse tree |
| **Syntax tree** (Ctrl+Shift+T) | The syntax tree drawn as a picture; zoom, save as PNG |
| **Bytecode** (Ctrl+Shift+B) | The compiled stack-machine instructions |
| **Grammar LL(1)** | FIRST / FOLLOW sets and the LL(1) table of the grammar file, with any conflicts |

Errors: the parser keeps going after a mistake, so **all** errors are listed at once in
**Problems** (click one to jump to its line), and each bad line is marked red in the editor.

## Command line

```bash
cd "Interpreter Test2"
java -cp "out/production/Interpreter Test2" HeadlessRun examples/lists.dsl              # interpreter
java -cp "out/production/Interpreter Test2" HeadlessRun --vm examples/lists.dsl         # bytecode VM
java -cp "out/production/Interpreter Test2" HeadlessRun --bytecode examples/lists.dsl   # show bytecode
java -cp "out/production/Interpreter Test2" HeadlessRun examples/grocery.dsl < examples/grocery.stdin
java -cp "out/production/Interpreter Test2" HeadlessRun --grammar examples/lists.dsl    # parser reads DSL.ebnf
java -cp "out/production/Interpreter Test2" HeadlessRun --grammar=grammar/variants/indonesian.ebnf grammar/variants/indonesian.dsl
java -cp "out/production/Interpreter Test2" GrammarCheck --sets                         # LL(1) check
java -cp "out/production/Interpreter Test2" Benchmark                                   # speed test
java -cp "out/production/Interpreter Test2" RunTests                                    # all tests
```

## Tests

`RunTests` runs every program in `examples/` three ways (hand-written parser + interpreter,
hand-written parser + VM, grammar-driven parser + interpreter) and compares the output with the
matching `.expected` file (input comes from `.stdin` when there is one). It also runs each
`grammar/variants/x.dsl` with its own grammar `x.ebnf` on both engines, checks that a grammar
that is not LL(1) is refused, and checks that `DSL.ebnf` is LL(1).
Result: **85/85 tests pass** (26 programs × 3 + 3 variant programs × 2 + the grammar check).
`error-*.dsl` programs check the error messages themselves; both parsers give the same messages.

## Project layout

| Path | Role |
|------|------|
| `grammar/DSL.ebnf` | The grammar in ISO EBNF (LL(1)) |
| `grammar/variants/` | Other grammars for the grammar-driven parser (Indonesian keywords, Python style, a deliberately non-LL(1) one), each with a program |
| `src/Lexer.java` | Scanner: tokens, `INDENT`/`DEDENT` from an indentation stack, lexical errors |
| `src/GrammarParser.java`, `Parser.java` | LL(1) recursive-descent parser, symbol table, error recovery |
| `src/GrammarDrivenParser.java` | Table-driven LL(1) parser: reads the grammar file, parses with a stack, panic-mode recovery |
| `src/AstBuilder.java` | Semantic actions for the grammar-driven parser: parse tree → syntax tree, symbol-table checks |
| `src/*Node.java`, `AstKind.java` | Syntax tree nodes |
| `src/Interpreter.java` | Tree-walking interpreter |
| `src/BytecodeCompiler.java`, `Chunk.java`, `OpCode.java` | Compiler from syntax tree to bytecode |
| `src/VM.java` | Stack-based virtual machine |
| `src/Ops.java` | Operations shared by both engines (so they always agree) |
| `src/Environment.java`, `Function.java`, `ClassValue.java`, `Instance.java` | Run-time scopes, functions and objects |
| `src/GrammarAnalyzer.java`, `GrammarCheck.java`, `GrammarWindow.java` | FIRST/FOLLOW, LL(1) table, conflict check |
| `src/SyntaxTreeView.java`, `AstPrinter.java` | Syntax tree as a picture / as text |
| `src/Main.java`, `Theme.java`, `CodeEditorPane.java`, `LineGutter.java`, `ExplorerPanel.java`, `ExampleCatalog.java`, `ExamplesDialog.java`, `Autocomplete.java`, `GrammarModel.java`, `SyntaxHighlighter.java`, `SmartIndent.java` | The editor app |
| `src/HeadlessRun.java`, `RunTests.java`, `Benchmark.java` | Command-line runner, tests, speed test |
| `examples/` | Sample programs with expected output: the course handout, `demo-*` (features), `algo-*` (algorithms), `error-*` (error messages) |

## Language summary

- Values: numbers, strings, booleans, lists, classes and objects
- `if` / `else if` / `else`, `while`, `for x in list`, `for i = start, end`
- Functions (`def` or `function`), recursion, functions may call each other in any order
- Classes with default fields, `init` constructor, methods; `obj.field`, `obj.method()`
- Lists: `xs[i]`, slices `xs[a:b:c]` (negative values count from the end), `append`, `remove`, `pop`, `size`
- Operators: `+ - * / %`, comparisons, `and` / `or` (short-circuit), `not`, `in` (lists and text)
- Built-ins: `input`, `int`, `float`, `range`; `//` comments; string escapes `\\ \" \n \t`
- Scope: variables belong to the function (or program) where they are assigned; blocks do not create scopes

## Acknowledgments

Course specification: `COMPILATION_TECHNIQUES_FINAL_PROJECT_Odd_2026.docx` and `Interpreter Input.pdf`.
