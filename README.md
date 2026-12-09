# DSL Interpreter (Compilation Techniques Final Project)

Tree-walking interpreter for a small indentation-based language (see `Interpreter Input.pdf`). Pipeline: **Lexer → GrammarParser (`grammar/DSL.ebnf`) → AST → Interpreter**, with an optional Swing IDE.

## Requirements

- Java JDK 17 or newer
- No external libraries

## Build

From `Interpreter Test2`:

```bash
javac -encoding UTF-8 -d out/production/Interpreter\ Test2 src/*.java
```

On IntelliJ IDEA: open `Interpreter Test2`, mark `src` as sources, run `Main`.

## Run (GUI)

```bash
java -cp out/production/Interpreter\ Test2 Main
```

1. Type or paste program in **Code Editor** (starts with a small sample program)
2. Click **Run** or press **Ctrl+Enter**
3. Output appears in **Console Output**; use the console for `input()` prompts (press Enter to submit)
4. **Open** / **Save** (or **Ctrl+S**) for `.dsl` files; **Load example** dropdown loads files from `examples/`
5. Status bar: file name, **Ln/Col** caret position, run status
6. **Lex** (**Ctrl+Shift+L**) or **Parse** (**Ctrl+Shift+P**) — token stream or AST in the console
7. **Copy output** / **Clear output** for the console
8. Syntax highlighting in the code editor (keywords, strings, comments, numbers)

## Run (CLI, no GUI)

```bash
java -cp out/production/Interpreter\ Test2 HeadlessRun examples/lists.dsl
```

For programs using `input()`, pipe answers on stdin:

```bash
java -cp out/production/Interpreter\ Test2 HeadlessRun examples/grocery.dsl < examples/grocery.stdin
```

## Automated tests

Example programs live in `Interpreter Test2/examples/`. Each `.dsl` file has a matching `.expected` (and optional `.stdin`).

```bash
cd Interpreter\ Test2
java -cp out/production/Interpreter\ Test2 RunTests
```

## Project layout

| Path | Role |
|------|------|
| `grammar/DSL.ebnf` | Canonical grammar template (EBNF) |
| `grammar/README.md` | Maps EBNF rules → Java parser methods |
| `src/Lexer.java` | Tokenization + indentation |
| `src/GrammarParser.java` | Recursive-descent parser (one method per grammar rule) |
| `src/Parser.java` | Public entry: `parse()` → rule `program` |
| `src/AstKind.java`, `src/*Node.java` | Tagged AST nodes (`kind()`) |
| `src/AstPrinter.java` | AST text for GUI **Parse** |
| `src/Interpreter.java` | Tree-walking evaluation (`switch` on `AstKind`) |
| `src/Main.java` | Swing UI |
| `src/HeadlessRun.java` | CLI runner |
| `src/RunTests.java` | Regression tests |
| `examples/` | Sample programs from course handout |
| `PROJECT_REPORT.md` | Short project report (draft) |
| `PRESENTATION.md` | Slide outline + demo script for final presentation |

## Language features (summary)

- Types: numbers, strings, booleans, lists, classes/instances
- Control flow: `if` / `else if` / `else`, `while`, `for i in list`, `for i = start, end`
- Lists: indexing, slicing, `append`, `remove`, `pop`, `size`
- OOP: `class`, `def init(...)`, methods, `this`-style field access
- Operators: arithmetic, comparisons, `and` / `or` / `not`, `in` (membership)
- Built-ins: `input`, `int`, `float`, `range`
- Comments: `//` line comments
- String escapes: `\\`, `\"`, `\n`, `\t`
- **Stop** in GUI interrupts long loops and blocked `input()`

## Acknowledgments

Course specification: `COMPILATION_TECHNIQUES_FINAL_PROJECT_Odd_2026.docx` and `Interpreter Input.pdf`.
