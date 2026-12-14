# DSL Interpreter and Bytecode Compiler (Compilation Techniques Final Project)

An interpreter **and** a bytecode compiler for a small, indentation-based language
(see `Interpreter Test2/Interpreter Input.pdf`). Everything is written in plain Java,
with no parser generator and no external libraries.

```
source ─► Lexer ─► tokens ─► LL(1) parser ─► syntax tree ─┬─► tree-walking interpreter
          (DFA +           (recursive descent,             │
           indent stack)    symbol table,                  └─► bytecode compiler ─► stack VM
                            error recovery)
```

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

| Button | What it does |
|--------|--------------|
| **Run** (Ctrl+Enter) | Runs the program with the engine chosen in **Run with** |
| **Run with** | *Tree-walking interpreter* or *Bytecode VM* — both give the same output |
| **Stop** | Cancels a running program, also while it waits for `input()` |
| **Lex** (Ctrl+Shift+L) | Token stream, including `INDENT` / `DEDENT` |
| **Parse** (Ctrl+Shift+P) | The abstract syntax tree as text |
| **Syntax tree** (Ctrl+Shift+T) | The syntax tree drawn as a picture; zoom, save as PNG |
| **Bytecode** (Ctrl+Shift+B) | The compiled stack-machine instructions |
| **Grammar (LL(1))** | FIRST / FOLLOW sets and the LL(1) table computed from `grammar/DSL.ebnf` |
| **Examples…** (Ctrl+E) | Browse the sample programs, grouped: course handout, language features, algorithms, errors. Preview, then **Load** or **Load and Run** |
| **Load example** | Quick list of the same programs |

Errors: the parser keeps going after a mistake, so **all** errors are listed at once,
each with its line number, and the cursor jumps to the first one.

## Command line

```bash
cd "Interpreter Test2"
java -cp "out/production/Interpreter Test2" HeadlessRun examples/lists.dsl              # interpreter
java -cp "out/production/Interpreter Test2" HeadlessRun --vm examples/lists.dsl         # bytecode VM
java -cp "out/production/Interpreter Test2" HeadlessRun --bytecode examples/lists.dsl   # show bytecode
java -cp "out/production/Interpreter Test2" HeadlessRun examples/grocery.dsl < examples/grocery.stdin
java -cp "out/production/Interpreter Test2" GrammarCheck --sets                         # LL(1) check
java -cp "out/production/Interpreter Test2" Benchmark                                   # speed test
java -cp "out/production/Interpreter Test2" RunTests                                    # all tests
```

## Tests

`RunTests` runs every program in `examples/` on **both** engines and compares the output with
the matching `.expected` file (input comes from `.stdin` when there is one). It also checks
that the grammar is LL(1). Result: **53/53 tests pass** (26 programs × 2 engines + the grammar check).
`error-*.dsl` programs check the error messages themselves.

## Project layout

| Path | Role |
|------|------|
| `grammar/DSL.ebnf` | The grammar in ISO EBNF (LL(1)) |
| `src/Lexer.java` | Scanner: tokens, `INDENT`/`DEDENT` from an indentation stack, lexical errors |
| `src/GrammarParser.java`, `Parser.java` | LL(1) recursive-descent parser, symbol table, error recovery |
| `src/*Node.java`, `AstKind.java` | Syntax tree nodes |
| `src/Interpreter.java` | Tree-walking interpreter |
| `src/BytecodeCompiler.java`, `Chunk.java`, `OpCode.java` | Compiler from syntax tree to bytecode |
| `src/VM.java` | Stack-based virtual machine |
| `src/Ops.java` | Operations shared by both engines (so they always agree) |
| `src/Environment.java`, `Function.java`, `ClassValue.java`, `Instance.java` | Run-time scopes, functions and objects |
| `src/GrammarAnalyzer.java`, `GrammarCheck.java`, `GrammarWindow.java` | FIRST/FOLLOW, LL(1) table, conflict check |
| `src/SyntaxTreeView.java`, `AstPrinter.java` | Syntax tree as a picture / as text |
| `src/Main.java`, `ExamplesDialog.java`, `Autocomplete.java`, `GrammarModel.java`, `SyntaxHighlighter.java`, `SmartIndent.java` | The editor app |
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
