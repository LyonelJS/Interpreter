# Project Report (Draft)

**Course:** Compilation Techniques — Final Project (Odd 2026)  
**Title:** Indentation-Based DSL Interpreter  
**Author:** _(fill student name / NIM)_  
**Date:** 1 December 2026

---

## 1. Introduction

This project implements an interpreter for a small domain-specific language used in the Compilation Techniques course. Programs are written with indentation-sensitive blocks (similar to Python), then lexed, parsed into an abstract syntax tree (AST), and executed by a tree-walking interpreter. A desktop GUI allows editing, running, and interactive `input()`.

## 2. Problem description

Given source text, the system must:

1. Tokenize including `INDENT` / `DEDENT` for block structure
2. Parse into an AST with statements and expressions
3. Execute with correct scoping, functions, classes, and list operations

Sample workloads are provided in `Interpreter Input.pdf` (arithmetic, lists, loops, classes, interactive grocery list).

## 3. Related work

Classic phases follow *Crafting Interpreters* (tree-walking evaluation) and Python-style indentation lexing. Implementation is original Java code without parser generators.

## 4. Design

### 4.1 Lexer

Single-pass scanner over characters; keyword map; `//` comments; indent stack converts leading spaces to `INDENT`/`DEDENT` after newlines.

### 4.2 Grammar & parser

A formal **EBNF** template lives in `Interpreter Test2/grammar/DSL.ebnf` (see `grammar/README.md` for the rule→method map). `GrammarRule` enum lists the same rule names.

`GrammarParser` implements recursive descent: one Java method per grammar rule (e.g. `program()`, `ifStmt()`, `expression()` … `listLiteral()`). `Parser` is a thin façade: `parse()` → `program()`. AST nodes are split into `src/*Node.java`, each tagged with `AstKind.kind()`.

Precedence is encoded in the expression rule chain (`logicOr` → … → `primary` / `postfix`). A scoped symbol table detects duplicate definitions and class vs function calls.

### 4.3 Interpreter

Dispatch on `AstKind` (switch) with `evaluate*` helpers. `Environment` linked scopes for globals, blocks, functions, and methods (`this` instance). Lists are `ArrayList`; classes are `ClassValue` with `init` constructor pattern.

### 4.4 Application

`Main` (Swing) for IDE demo; `HeadlessRun` and `RunTests` for CLI and regression.

## 5. Complexity analysis

Let *n* = source length, *t* = token count, *m* = AST nodes, *s* = statement steps at runtime.

| Phase | Time | Space |
|-------|------|-------|
| Lexer | *O(n)* | *O(d)* indent depth |
| Parser | *O(t)* | *O(t)* AST + scopes |
| Interpret | *O(s)* | *O(s)* call depth / env chains |

Data structures: `ArrayList` for tokens and lists; `HashMap` for symbols and fields—expected *O(1)* average lookups.

## 6. Evaluation

**Test data:** `Interpreter Test2/examples/` — five programs covering PDF scenarios (lists, loops, membership/`in`, Accumulator class, grocery app with stdin).

**Procedure:** `java -cp out/production/Interpreter\ Test2 RunTests` from `Interpreter Test2`.

**Result:** **12/12** automated tests pass (legacy PDF examples + `demo-*.dsl` suite). GUI **Lex** / **Parse** show tokens and AST. Cooperative **Stop** tested via `manual_long_loop.dsl`.

**Limitations:** No bytecode/compiler backend; error recovery is fail-fast; `input()` in GUI requires user typing in console pane.

## 7. Conclusion

The project meets the course requirement of a working lexer, parser, and interpreter application with documented design and repeatable tests. Future work: richer syntax (multi-line strings), static typing pass, or bytecode VM.

## 8. Program manual

See `README.md` for build, GUI run, CLI run, and test commands. _(Add screenshots of GUI here for final submission.)_

## 9. Repository and demo

- **Git:** _(add public repository URL)_
- **Demo video:** _(add link, max 5 minutes)_

## 10. References

- Course handout: `COMPILATION_TECHNIQUES_FINAL_PROJECT_Odd_2026.docx`
- Language samples: `Interpreter Input.pdf`

## 11. Generative AI declaration

_(If applicable: describe tools used for brainstorming, documentation, or testing.)_
