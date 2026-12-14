# Final presentation: slide outline and speaker notes

The slides themselves are the Claude Slides deck "DSL Interpreter and Bytecode Compiler - Final Presentation".
This file keeps the outline and the speaker notes in the repository.

## 1. A DSL Interpreter and Bytecode Compiler

Good morning. Our project is a complete language implementation for a small, Python-like language that uses indentation for blocks.
We built the full front end of a compiler: a lexer, an LL(1) recursive-descent parser and a semantic analyser. On top of that we built two back ends: a tree-walking interpreter, and a bytecode compiler with its own stack-based virtual machine.
Everything is our own Java code, with no parser generator and no external libraries.
In the next minutes I’ll show the theory behind each phase, how the program applies it, how we tested it, and then a live demo.

## 2. What we built

Here is the whole project on one slide.
Source code goes through the lexer, which turns characters into tokens. The LL(1) parser checks those tokens against our grammar and builds a syntax tree, and at the same time a semantic analyser checks names and scopes using a symbol table.
Then there are two ways to run the tree. The tree-walking interpreter executes it directly. The bytecode compiler turns it into instructions for a stack-based virtual machine that we also wrote. Both engines produce exactly the same output.
Four numbers to remember: the grammar has zero LL(1) conflicts, and the program proves that itself; 53 out of 53 automated tests pass; two engines; and about eight thousand two hundred lines of our own Java.

## 3. The language

This is the language our program runs: the samples come from the course handout.
It reads like Python. There are no braces or semicolons: a block is everything indented under its header line.
It has numbers, text, booleans and lists, the usual control flow, functions with recursion, and classes with fields, a constructor called init, and methods.
Lists support indexing, slicing with start, end and step, and the in operator. And there are four built-in functions, including input for keyboard input.

## 4. Each phase rests on a piece of compiler theory

A compiler is split into phases, and each phase rests on a piece of formal theory from this course. This table is the map for the rest of the talk.
Lexical analysis uses regular languages and finite automata. Syntax analysis uses a context-free grammar, and we chose LL(1) top-down parsing. We don’t just claim the grammar is LL(1): a separate part of our program computes the FIRST and FOLLOW sets and builds the parse table to prove it.
Semantic analysis uses a symbol table and static scoping. Then for execution we have two back ends: syntax-directed interpretation of the tree, and real code generation for a stack machine.
For each row I’ll show the theory first, then how our program applies it.

## 5. Lexer: a finite automaton plus an indentation stack

The first phase is lexical analysis. In theory, every kind of token is a regular language: we can write it as a regular expression, and any regular expression becomes a deterministic finite automaton that reads characters one at a time. That is why lexing takes linear time. Our lexer is a hand-written DFA: the first character decides the state, a letter or underscore starts a name, a digit starts a number, a quote starts a string.
Two standard rules apply: longest match, so plus-equals is one token, and keywords are scanned as names and then looked up in a table, which keeps the automaton small.
The interesting part is indentation. Matching nested indentation needs unbounded memory, so it is not a regular language and a pure DFA can’t do it. So, like Python, the lexer keeps a stack of indentation widths. A deeper line pushes and emits INDENT, a shallower line pops and emits one DEDENT per closed block. These tokens act exactly like braces in Java, so the parser can treat blocks as ordinary grammar.
When the lexer meets an unexpected character it records the error and keeps going, so all errors can be reported together.

## 6. A context-free grammar, written in EBNF

The syntax is described by a context-free grammar, with the four classic parts: non-terminals, terminals, productions and a start symbol. Our terminals are exactly the tokens from the lexer, including INDENT and DEDENT, and the start symbol is program.
We write it in ISO EBNF: braces mean repeat, square brackets mean optional, a bar means choice. The full grammar has 34 rules in grammar slash DSL dot ebnf.
Why context-free and not regular? Because of nesting: blocks inside blocks and brackets inside brackets need a stack, which is a pushdown automaton.
Look at the block rule: thanks to INDENT and DEDENT, a block is just NEWLINE, INDENT, statements, DEDENT. And the expression rules form a ladder: or, then and, then comparison, then plus and minus, then times and divide. The order of the ladder is the operator precedence.

## 7. Making the grammar LL(1)

A grammar has to meet some conditions before a top-down parser can use it, and we transformed ours to meet them.
First, left recursion. The textbook rule E goes to E plus T makes a top-down parser call E forever without reading any input. We replace it with repetition: a factor, then any number of plus-factor.
Second, ambiguity. One plus two times three must have only one parse tree, so each precedence level gets its own rule.
Third, left factoring. An assignment and an expression statement both begin with an identifier, so one token of lookahead can’t tell them apart. We factor out the common part: parse an expression first, then, if an equals sign follows, it’s an assignment, and the parser checks the left side is a valid target.
Fourth, the trailing comma in argument lists, which we solved with a right-recursive rule. And the classic dangling-else problem simply doesn’t exist in our language, because indentation shows exactly which if an else belongs to.

## 8. Proof that the grammar is LL(1): our program checks it

A grammar is LL(1) when, for every rule with alternatives, the alternatives start with different tokens: their FIRST sets don’t overlap. And if an alternative can be empty, its FIRST set must not overlap what can follow the rule.
We don’t just claim this. Our program reads the grammar file, converts the EBNF into plain BNF, computes the FIRST and FOLLOW sets of every non-terminal, and fills the LL(1) parse table. If any cell ever gets two productions, that is a conflict, and the grammar is not LL(1).
The result: 126 productions, a table of 66 rows by 47 columns, and zero conflicts. On the right is the table in our app: every filled cell holds exactly one production number.
To make sure the checker isn’t just saying yes, we gave it two textbook non-LL(1) grammars, one left-recursive and one not left-factored, and it reported the conflict in both. This check also runs as part of our automated tests, so if anyone edits the grammar and breaks LL(1), the tests fail.

## 9. Recursive descent: one method per rule, one token of lookahead

Our parsing algorithm is LL(1) recursive descent. LL(1) means we read Left to right, build a Leftmost derivation, and look at 1 token ahead.
On the left is the derivation of one plus two times three, using the classic expression grammar with E, T and F. At every step we expand the leftmost non-terminal, and the next token tells us which rule to use. For example, after reading 1, the next token is plus, which is in FOLLOW of T-prime, so T-prime becomes empty. After 2, the next token is star, so we take the multiplication rule. That’s why multiplication ends up deeper in the tree and binds tighter: precedence comes from the grammar, not from special code.
On the right is how it looks in our parser. Each grammar rule is one Java method; the repetition in the rule is a while loop. It never backtracks, so it runs in linear time, and the Java call stack plays the role of the parse stack that a table-driven LL(1) parser keeps explicitly.

## 10. What the grammar cannot say: the symbol table

Some rules can’t be written in a context-free grammar at all. “A name must be defined before it’s used” depends on context, so compilers check it in a separate step called semantic analysis, using a symbol table.
Our symbol table is a stack of scopes, one per function or class. Looking up a name goes from the innermost scope outward, which is static, or lexical, scoping.
One design decision: for each block we do two passes. The first pass only collects the names of all functions and classes in that block, then the second pass parses. That’s why two functions like isEven and isOdd can call each other, even though one is defined after the other.
On the right are the errors we catch before the program runs: undefined functions, with a did-you-mean suggestion based on edit distance; wrong argument counts; duplicate definitions; return outside a function; and invalid class members.
The symbol table also settles one case the grammar leaves open: BankAccount followed by brackets looks exactly like a function call, so the parser checks whether the name is a class, and if so it builds an object-creation node.

## 11. Panic-mode recovery: every error in one run

A compiler that stops at the first error is annoying to use: you fix one mistake, run again, find the next. So our parser uses panic-mode error recovery, a standard technique from the course.
When it finds a syntax error, it records it with the line number, then skips tokens until a synchronising token, which for us is the end of the line. If the broken line was the header of an if or a function, it still parses the indented block below, so errors inside it are reported too. Then it continues with the next statement.
The screenshot shows one program with seven different mistakes: a misspelled function with a did-you-mean hint, a missing bracket, an empty assignment, a wrong argument count, return outside a function, a bad character, and an else without an if. All seven are reported in one run, each on the right line.
We report at most one error per line, because the second error on a line is usually just a consequence of the first.

## 12. The abstract syntax tree

The output of the front end is the abstract syntax tree. Our parser doesn’t build a full parse tree first: each grammar method returns the tree node for what it just parsed, which is syntax-directed translation, so parsing and tree building happen in one pass.
The difference between the two: a parse tree records every grammar step, including helper rules and empty productions. An abstract syntax tree keeps only what matters for meaning, the operators and their operands.
The app can draw the tree. This is the recursive Fibonacci function: you can see the def node, the if with its condition, the two recursive calls under the plus, and every node shows its line number. In the demo I’ll open this window live.

## 13. Two ways to run the same tree

After the front end, we have two completely different back ends, and the user picks one in the app with the Run with menu.
The first is a tree-walking interpreter. This is syntax-directed interpretation: the value of a node is computed from the values of its children. To evaluate a plus node, evaluate both sides, then add. It’s simple and close to the grammar.
The second is a real compiler. It translates the tree into bytecode: a flat list of simple instructions for a stack machine, with jumps for if and loops. Then our virtual machine runs those instructions in a fetch, decode, execute loop over an operand stack, with no tree walking at run time. This is what moves the project from an interpreter toward a compiler, which is a higher difficulty level in the project brief.
An important design decision: both engines share one small runtime library for the actual operations, arithmetic, lists, objects and the scope rules. That guarantees they always give the same output, and our tests check this by running every program on both engines.

## 14. What the compiler produces

This is real output of our compiler for the five-line program on the left. It adds up the numbers in the list that are between 4 and 9, so it prints 13.
Read it top to bottom. CONST pushes a value on the operand stack, STORE pops it into a variable. The list is built from three constants. GET_ITER and FOR_ITER run the for loop: FOR_ITER takes the next element, or jumps to 24 when the list is finished.
Look at the and. Instruction 11 jumps over the right side when n greater than 4 is false: that is short-circuit evaluation compiled into jumps. Instruction 23 jumps back to the top of the loop.
The compiler doesn’t know a jump target when it first emits the jump, so it leaves a hole and fills it in later. That is called back-patching. In the app, the Bytecode button shows this listing for any program.

## 15. Run-time environment

The run-time environment decides where variables live and how calls work. It is shared by both engines.
A scope is a table of names with a link to its parent scope, and looking up a name walks outward through that chain. A new scope is created for each function call, but not for if, while or for blocks, the same rule as Python. So if you change a variable inside an if, the change is kept afterwards.
A function remembers the scope where it was defined, so it can read variables from there: that is static scoping, the same idea the symbol table used at compile time.
For objects: a class holds its methods and the default values of its fields, and every object gets its own copy, so two objects never accidentally share one list. Inside a method, a bare name like balance refers to the object’s field, and calling a method by its bare name calls it on the same object.
And-or stop early, so a guard like i less than size and list of i greater than zero is safe, and return leaves any number of nested loops in one step.

## 16. Testing: 53 of 53 automated tests pass

To show the implementation works, we built an automated test suite. Each example program has a file with its expected output, and programs that read input also have a file with scripted keyboard answers.
The test runner runs all 26 programs on both engines and compares the output character by character, so the interpreter and the virtual machine must both be right, and must agree. Then it checks that the grammar file is still LL(1). That’s 53 tests, and all 53 pass.
The programs include all the samples from the course handout, demo programs for every feature, new tests for the tricky parts like scope rules, mutual recursion and short-circuit evaluation, seven classic algorithms such as bubble sort, the sieve of Eratosthenes and binary search, and two programs whose expected output is the error messages, so error reporting is tested too.

## 17. Complexity: the front end is linear

For the analysis, the table on the left gives the complexity of each phase. The lexer is linear in the number of characters, because a finite automaton reads each character once. The parser is linear in the number of tokens, because an LL(1) parser never backtracks: every decision uses one token and each token is consumed once. That is the key advantage over a backtracking parser, which can be exponential. Symbol lookups use hash tables, so they are constant time on average.
We didn’t stop at the theory: we measured it. Our Benchmark program generates valid programs from 1,000 to 100,000 lines and times the lexer and parser. The solid line is the measurement, the dashed line is a perfect straight line. They match closely: 50,000 lines take 47 milliseconds and 100,000 lines take 91, so doubling the input doubles the time. That is linear, O(n), confirmed by experiment.
These numbers are from our test machine; running Benchmark on another computer gives different milliseconds but the same straight line.

## 18. The bytecode VM is up to 3× faster than tree-walking

Here we compare the two engines on four compute-heavy programs, same programs and same output.
The VM is three times faster on recursive calls, because the tree-walker pays a lot per call to walk the tree and unwind with exceptions, while the VM just runs a flat loop over instructions. On list work and a simple counting loop it is about one and a half times faster.
On object method calls there is no gain, and we want to be honest about that: most of the time there goes into looking up names in the scope chain, and that part is shared by both engines. The obvious next step would be to resolve variables to numbered slots at compile time, which is what real virtual machines like the JVM do.
These timings are from our test machine; the ratios are what matter.

## 19. Bugs our tests found, and fixed

Writing new tests for the tricky parts of the language found real bugs, and fixing them is part of the quality of the project.
The most important one: a variable changed inside an if or a for loop lost its new value afterwards, because every block had its own scope. For example, summing a list in a for loop gave zero. Now, like Python, scopes belong to functions.
A counted for loop with a computed end, like n minus 1, crashed with a Java cast error. Functions couldn’t call each other. Only the first error was reported, sometimes one line too late. Underscores in names, reverse slices and very large numbers failed. And-or always evaluated both sides, so a guard like i less than size and list of i didn’t protect anything. Two objects of the same class shared one list. And a comment at the start of a line inside a block broke the block.
Every one of these now has a test, so it can’t come back unnoticed.

## 20. Demo plan, about 4 minutes

Now the live demo. I’ll follow these steps.
One: open the Examples window, which groups all the sample programs: course handout, language features, algorithms and errors. Load demo-recursion and run it with the tree-walking interpreter, then switch Run with to Bytecode VM and run it again: same output, and the status bar shows how many instructions the VM executed.
Two: press Lex to show the token stream, including the INDENT and DEDENT tokens the indentation stack produces.
Three: Syntax tree, the drawn tree of a small fib function.
Four: Bytecode, to show the compiled instructions and the jumps.
Five: the Grammar window: the FIRST and FOLLOW sets and the LL(1) table with zero conflicts.
Six: load error-syntax and run it: all seven errors at once, and the cursor jumps to the first.
Seven: grocery, typing answers into the console: add milk, add bread, show the list, exit.
Eight: a long loop and the Stop button.
If anything goes wrong with the window, the backup is run-tests in the terminal, which shows all 53 tests passing.

## 21. Limitations and next steps

To be honest about the limits. There is no static type checking, so a mistake like adding a list to a number is only found when that line runs. The VM still looks up variables by name in the scope chain, which is why method calls get no speed-up. Function names are known to the parser in advance, but at run time a function must still have been defined, by running its def line, before it is called, the same as in Python. And error recovery works line by line.
Each limitation points to a standard technique from the course as a next step: a type-checking pass over the syntax tree, resolving variables to numbered slots at compile time, simple optimisations like constant folding, and finally generating code for a real target like the JVM.

## 22. From characters to a running program, every phase our own

To sum up: every phase is built on the theory from this course, and every phase is our own code. A lexer built as a finite automaton with an indentation stack. An LL(1) grammar, proven LL(1) by our own analysis, and parsed by recursive descent. Semantic analysis with a scoped symbol table, and error recovery that reports everything at once. And two back ends: a tree-walking interpreter and a real bytecode compiler with a virtual machine. All 39 tests pass, the front end is linear in theory and in measurement, and the VM is up to three times faster.
Thank you, we’re happy to take questions.
Likely questions, short answers:
Why LL(1) and not LR? Our grammar fits LL(1), recursive descent is easy to write and read by hand and gives clear error messages; LR accepts more grammars but needs a table generator like Yacc.
How do you know it is LL(1)? The Grammar window computes FIRST and FOLLOW and the table: zero conflicts, and the test suite checks it.
Why is the language context-free and not regular? Nesting of blocks and brackets needs a stack.
How is indentation handled? The lexer’s stack turns it into INDENT and DEDENT tokens, which work like braces.
Parse tree versus AST? The parse tree has every grammar step; the AST only operators and operands.
Interpreter or compiler? Both: the same front end, then either tree-walking or bytecode for our VM.
Complexity? Lexing O(n), parsing O(t), no backtracking; measured as a straight line.
